package net.mandomc.gameplay.trophies;

import java.util.*;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.vehicles.VehicleService;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import static net.mandomc.gameplay.trophies.TrophyJournal.*;

public final class FuelStations implements Listener, AutoCloseable {
    static final String DRILL = "rhydonium_drill", PIPE = "rhydonium_pipe", PUMP = "rhydonium_pump";
    private static final String BARREL = RhydoniumBarrel.ITEM;
    static final List<BlockFace> FACES = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN);
    private static final NamespacedKey LEVEL = key("drill_level"), TRANSFER = key("fuel_delivery");
    private static NamespacedKey key(String name) { return new NamespacedKey("mandomc", name); }
    private final MandoPlugin plugin;
    private final RancorTrophies trophies;
    private final VehicleService vehicles;
    private final ConfigurationSection settings;
    private final int drillRate, pumpRate, upgradeCost, maxLevel, price;
    private final double reach;
    private final Map<UUID, FuelHose> hoses = new HashMap<>();
    private final Map<UUID, Interaction> pipeTargets = new HashMap<>();
    private static final NamespacedKey PIPE_TARGET = key("fuel_pipe_target");
    private final Map<UUID, String> types = new HashMap<>();
    private final Map<String, Port> ports = new LinkedHashMap<>();
    private final BukkitTask task;
    private int ticks;
    private record Port(String name, Location pump, Interaction target, ItemDisplay model) {}
    private record Store(Entry entry, int units, int distance) {}
    private static final Comparator<Store> DISTANCE = Comparator.comparingInt(Store::distance)
            .thenComparingInt(s -> s.entry.cell().x()).thenComparingInt(s -> s.entry.cell().y()).thenComparingInt(s -> s.entry.cell().z());

    public FuelStations(MandoPlugin plugin, ConfigurationSection settings) {
        this.plugin = plugin;
        this.settings = settings;
        trophies = Objects.requireNonNull(Bukkit.getServicesManager().load(RancorTrophies.class));
        vehicles = plugin.vehicles();
        drillRate = positive("drill-units-per-minute");
        pumpRate = positive("pump-units-per-second");
        upgradeCost = positive("upgrade-ingots");
        maxLevel = positive("maximum-level");
        price = positive("mandalore-barrel-credits");
        reach = positive("hose-reach");
        trophies.stations(this);
        for (var e : trophies.journal().entries().values()) {
            if (e.phase() != Phase.PLACED || !BARREL.equals(type(e))) continue;
            var item = trophies.decode(e);
            if (pending(item)) settle(item, next -> trophies.updateItem(trophies.journal().entries().get(e.id()), next));
        }
        Bukkit.getOnlinePlayers().forEach(this::recover);
        vehicles.nozzle(this::attach);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 2);
    }
    private int positive(String key) {
        int n = settings.getInt(key);
        if (n < 1 || n > 100000) throw new IllegalArgumentException("Invalid fueling." + key);
        return n;
    }
    private ClanService clans() { return Bukkit.getServicesManager().load(ClanService.class); }
    private String type(Entry e) {
        return e == null ? "" : types.computeIfAbsent(e.id(), id -> plugin.items().identify(trophies.decode(e)));
    }
    boolean isPipe(Entry e) { return PIPE.equals(type(e)); }
    private int level(ItemStack item) { return item.getPersistentDataContainer().getOrDefault(LEVEL, PersistentDataType.INTEGER, 1); }
    private boolean claimed(UUID owner, Block b) {
        var c = clans();
        if (c == null || !c.available()) return false;
        var land = c.owner(b.getLocation());
        return land != null && land.members.contains(owner);
    }
    private boolean ground(Block b) {
        return switch (b.getRelative(BlockFace.DOWN).getType()) {
            case STONE, DEEPSLATE, DIRT, GRASS_BLOCK, SAND, RED_SAND, SANDSTONE, RED_SANDSTONE,
                    TERRACOTTA, GRAVEL, COARSE_DIRT, ANDESITE, GRANITE, DIORITE, TUFF, SNOW_BLOCK -> true;
            default -> false;
        };
    }
    boolean mayPlace(Player player, Block site, ItemStack item) {
        if (!DRILL.equals(plugin.items().identify(item))) return true;
        if (!claimed(player.getUniqueId(), site)) { say(player, "Place the drill inside your clan’s claim."); return false; }
        if (!ground(site) || !clans().land().originalGround(site.getRelative(BlockFace.DOWN))) {
            say(player, "Place the drill on the original natural ground."); return false;
        }
        return true;
    }
    boolean mayRecover(Player player, Entry e) {
        if (!BARREL.equals(type(e))) return true;
        return allowed(player, trophies.loaded(e.cell())) && !pending(trophies.decode(e));
    }
    private boolean allowed(Player player, Block block) {
        return block != null && trophies.editableAt(player, block) && clans() != null && clans().canContainer(player, block.getLocation(), true);
    }
    private boolean drillAccess(UUID owner, Block b) {
        var c = clans();
        if (c == null || !c.available()) return false;
        var land = c.owner(b.getLocation());
        return land == null || land.members.contains(owner);
    }
    private Entry neighbor(Block b, BlockFace face) {
        int x = b.getX() + face.getModX(), y = b.getY() + face.getModY(), z = b.getZ() + face.getModZ();
        if (y < b.getWorld().getMinHeight() || y >= b.getWorld().getMaxHeight() || !b.getWorld().isChunkLoaded(x >> 4, z >> 4)) return null;
        var cell = new Cell(b.getWorld().getKey().toString(), x, y, z);
        var e = trophies.journal().at(cell);
        if (e == null || !e.cell().equals(cell) || !trophies.ready(e)) return null;
        if (BARREL.equals(type(e)) && face.getModY() != 0) return null;
        return e;
    }
    ItemStack pipeVisual(Block b) {
        var visual = PlacementPreviews.visual(key("fuel/pipe_run"));
        var flags = FACES.stream().map(f -> {
            var e = neighbor(b, f);
            return e != null && Set.of(DRILL, PUMP, PIPE, BARREL).contains(type(e));
        }).toList();
        visual.editMeta(m -> { var data = m.getCustomModelDataComponent(); data.setFlags(flags); m.setCustomModelDataComponent(data); });
        return visual;
    }
    private List<Store> storage(Entry device, Player operator) {
        var queue = new ArrayDeque<Entry>();
        var distances = new HashMap<UUID, Integer>();
        var stores = new ArrayList<Store>();
        queue.add(device); distances.put(device.id(), 0);
        while (!queue.isEmpty()) {
            var current = queue.remove();
            int d = distances.get(current.id()) + 1;
            var block = trophies.loaded(current.cell());
            for (BlockFace face : FACES) {
                var n = neighbor(block, face);
                if (n == null || distances.putIfAbsent(n.id(), d) != null) continue;
                var b = trophies.loaded(n.cell());
                if (operator == null ? !drillAccess(device.owner(), b) : !allowed(operator, b)) continue;
                if (PIPE.equals(type(n))) queue.add(n);
                if (BARREL.equals(type(n))) {
                    var item = trophies.decode(n);
                    if (!pending(item)) stores.add(new Store(n, RhydoniumBarrel.units(item), d));
                }
            }
        }
        return stores;
    }
    private String drillStatus(Entry drill, List<Store> stores) {
        var b = trophies.loaded(drill.cell());
        if (!claimed(drill.owner(), b)) return "Paused • claim required";
        if (!ground(b)) return "Paused • ground removed";
        if (stores.isEmpty()) return "Paused • connect a barrel";
        return stores.stream().anyMatch(s -> s.units < 500) ? "Extracting" : "Paused • storage full";
    }
    private void produce(Entry drill, long amount) {
        var stores = storage(drill, null);
        if (!drillStatus(drill, stores).equals("Extracting")) return;
        stores.sort(Comparator.comparingInt(Store::units).reversed().thenComparing(DISTANCE));
        for (var store : stores) {
            int add = (int)Math.min(amount, 500 - store.units);
            if (add == 0) continue;
            var item = trophies.decode(store.entry);
            RhydoniumBarrel.fill(item, store.units + add);
            trophies.updateItem(store.entry, item);
            amount -= add;
            if (amount == 0) break;
        }
    }
    private static boolean pending(ItemStack item) { return item.getPersistentDataContainer().has(TRANSFER); }
    private void settle(ItemStack item, Consumer<ItemStack> persist) {
        var raw = item.getPersistentDataContainer().get(TRANSFER, PersistentDataType.STRING);
        if (raw == null) return;
        String[] parts = raw.split("/");
        UUID tx = UUID.fromString(parts[0]);
        vehicles.creditFuel(tx, UUID.fromString(parts[1]), Integer.parseInt(parts[2]));
        var ack = item.clone();
        ack.editMeta(m -> m.getPersistentDataContainer().remove(TRANSFER));
        persist.accept(ack);
        vehicles.retireFuelReceipt(tx);
    }
    private int transfer(ItemStack item, UUID vehicle, int limit, Consumer<ItemStack> persist) {
        int before = RhydoniumBarrel.units(item);
        int amount = Math.min(limit, before);
        if (amount <= 0) return 0;
        var next = item.clone();
        RhydoniumBarrel.fill(next, before - amount);
        String delivery = UUID.randomUUID() + "/" + vehicle + "/" + amount;
        next.editMeta(m -> m.getPersistentDataContainer().set(TRANSFER, PersistentDataType.STRING, delivery));
        persist.accept(next);
        settle(next, persist);
        return amount;
    }
    private void carried(Player p, int slot, ItemStack item) { p.getInventory().setItem(slot, item); p.saveData(); }
    private int dispense(Player player, FuelHose hose, int limit) {
        int left = limit;
        if (hose.port) {
            for (int i = 0; i < 36 && left > 0; i++) {
                final int slot = i;
                var item = player.getInventory().getItem(i);
                if (BARREL.equals(plugin.items().identify(item)) && item.getAmount() == 1 && !pending(item))
                    left -= transfer(item, hose.vehicle, left, next -> carried(player, slot, next));
            }
        } else {
            var pump = trophies.journal().at(RancorTrophies.cell(hose.anchor.getBlock()));
            var stores = storage(pump, player);
            stores.sort(Comparator.comparingInt(Store::units).thenComparing(DISTANCE));
            for (var store : stores) {
                if (left == 0) break;
                left -= transfer(trophies.decode(store.entry), hose.vehicle, left,
                        next -> trophies.updateItem(trophies.journal().entries().get(store.entry.id()), next));
            }
        }
        return limit - left;
    }
    private void recover(Player player) {
        for (int i = 0; i < 36; i++) {
            final int slot = i;
            var item = player.getInventory().getItem(i);
            if (item != null && pending(item)) settle(item, next -> carried(player, slot, next));
        }
    }
    @EventHandler(priority=EventPriority.LOWEST) public void join(PlayerJoinEvent e) { recover(e.getPlayer()); }
    private void tick() {
        ticks += 2;
        boolean second = ticks % 20 == 2;
        if (second) {
            refreshPorts();
            var all = trophies.journal().entries();
            types.keySet().retainAll(all.keySet());
            pipeTargets.entrySet().removeIf(pair -> {
                if (all.containsKey(pair.getKey()) && pair.getValue().isValid() && trophies.ready(all.get(pair.getKey()))) return false;
                pair.getValue().remove(); return true;
            });
            for (var e : all.values()) {
                if (!trophies.ready(e)) continue;
                if (PIPE.equals(type(e)) && !pipeTargets.containsKey(e.id())) {
                    var at = trophies.loaded(e.cell()).getLocation().add(.5,.05,.5);
                    var hit = at.getWorld().spawn(at, Interaction.class, i -> {
                        i.setPersistent(false); i.setInteractionWidth(.72f); i.setInteractionHeight(.4f);
                        i.getPersistentDataContainer().set(PIPE_TARGET, PersistentDataType.STRING, e.id().toString());
                    });
                    pipeTargets.put(e.id(),hit);
                }
                if (BARREL.equals(type(e))) {
                    var item = trophies.decode(e);
                    if (pending(item)) settle(item, next -> trophies.updateItem(trophies.journal().entries().get(e.id()), next));
                }
                if (DRILL.equals(type(e))) {
                    long rate = (long)drillRate * level(trophies.decode(e));
                    long phase = (ticks / 20) % 60;
                    long units = (phase + 1) * rate / 60 - phase * rate / 60;
                    if (units > 0) produce(e, units);
                }
            }
            for (var p : Bukkit.getOnlinePlayers()) {
                if (p.getOpenInventory().getTopInventory().getHolder() instanceof DrillMenu menu) refreshMenu(p, menu);
            }
        }
        for (var id : List.copyOf(hoses.keySet())) {
            var p = Bukkit.getPlayer(id);
            if (p != null) updateHose(p, hoses.get(id), second);
        }
    }
    private void refreshPorts() {
        for (String id : List.of("tatooine", "mandalore")) {
            var pad = vehicles.navigation().port(id);
            if (pad == null) continue;
            var at = pad.clone().add(4, 0, 0);
            var old = ports.get(id);
            if (old != null && old.target.isValid() && old.model.isValid()) continue;
            if (old != null) { old.target.remove(); old.model.remove(); ports.remove(id); }
            if (!at.getWorld().isChunkLoaded(at.getBlockX() >> 4, at.getBlockZ() >> 4)) continue;
            at.setYaw(0);
            var model = at.getWorld().spawn(at.clone().add(0,.5,0), ItemDisplay.class, d -> {
                d.setPersistent(false); d.setItemStack(PlacementPreviews.visual(key("fuel/pump")));
            });
            var target = at.getWorld().spawn(at, Interaction.class, i -> {
                i.setPersistent(false); i.setInteractionWidth(.95f); i.setInteractionHeight(1);
                i.customName(Component.text(id.equals("mandalore") ? "Fuel • sneak-use to buy • " + price + " credits" : "Fuel • bring a barrel", NamedTextColor.AQUA));
                i.setCustomNameVisible(true);
            });
            ports.put(id, new Port(id, at.clone().add(0,.45,0), target, model));
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void removePipe(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        var id = e.getEntity().getPersistentDataContainer().get(PIPE_TARGET, PersistentDataType.STRING);
        if (id == null) return;
        e.setCancelled(true);
        var entry = trophies.journal().entries().get(UUID.fromString(id));
        if (e.getDamager() instanceof Player p && trophies.ready(entry)) trophies.breakTrophy(p, entry);
    }
    @EventHandler public void port(PlayerInteractEntityEvent e) { interactPort(e); }
    @EventHandler public void portAt(PlayerInteractAtEntityEvent e) { interactPort(e); }
    private final Map<UUID, Integer> portClicks = new HashMap<>();
    private void interactPort(PlayerInteractEntityEvent e) {
        for (var port : ports.values()) if (port.target.equals(e.getRightClicked())) {
            e.setCancelled(true);
            if (e.getHand() != EquipmentSlot.HAND) return;
            var p = e.getPlayer();
            if (Objects.equals(portClicks.put(p.getUniqueId(), Bukkit.getCurrentTick()), Bukkit.getCurrentTick())) return;
            if (!near(p.getLocation(), port.pump)) return;
            if (port.name.equals("mandalore") && p.isSneaking()) {
                var full = plugin.items().create(BARREL); RhydoniumBarrel.fill(full, 500);
                plugin.credits().auctions().supply(p, full, price * 100L, true, () -> say(p, "Bought 500 units for " + price + " credits."));
            } else {
                start(p, port.pump, true);
                say(p, port.name.equals("mandalore") ? "Supply a single barrel or sneak-use to buy one for " + price + " credits." : "Supply a filled, unstacked barrel from your inventory.");
            }
        }
    }
    @EventHandler(priority=EventPriority.LOWEST)
    public void nozzleInput(PlayerInteractEvent e) {
        var hose = hoses.get(e.getPlayer().getUniqueId());
        if (hose == null || hose.vehicle != null) return;
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().equals(hose.anchor.getBlock())) {
            stop(e.getPlayer(), "Nozzle returned.");
        }
        e.setCancelled(true);
    }
    @EventHandler(priority=EventPriority.HIGH)
    public void use(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        var p = event.getPlayer(); var block = event.getClickedBlock();
        var e = trophies.journal().at(RancorTrophies.cell(block));
        if (!trophies.ready(e) || !Set.of(BARREL, DRILL, PUMP).contains(type(e))) return;
        if (trophies.decoration(event.getItem())) return;
        if (event.useInteractedBlock() == Event.Result.DENY || !allowed(p, block)) return;
        event.setCancelled(true);
        switch (type(e)) {
            case BARREL -> say(p, "Rhydonium • " + RhydoniumBarrel.units(trophies.decode(e)) + "/500 ⛽");
            case DRILL -> { var menu = new DrillMenu(e.id()); refreshMenu(p, menu); p.openInventory(menu.inventory); }
            case PUMP -> start(p, block.getLocation().add(.5,.45,.5), false);
        }
    }
    private static void say(Player p, String msg) { p.sendMessage(Component.text(msg, NamedTextColor.AQUA)); }
    private boolean near(Location a, Location b) { return a.getWorld() == b.getWorld() && a.distanceSquared(b) <= reach * reach; }
    private void start(Player p, Location anchor, boolean port) {
        if (hoses.containsKey(p.getUniqueId())) { stop(p, "Nozzle returned."); return; }
        if (hoses.values().stream().anyMatch(h -> h.anchor.equals(anchor))) { say(p, "This pump is in use."); return; }
        if (!near(p.getLocation(), anchor)) return;
        hoses.put(p.getUniqueId(), new FuelHose(p, anchor, port));
        say(p, "Right-click your parked vehicle to attach the nozzle.");
    }
    private boolean attach(Player p, UUID vehicle) {
        var h = hoses.get(p.getUniqueId());
        if (h == null) return false;
        if (h.vehicle != null) return true;
        var entity = vehicles.entity(vehicle);
        if (entity == null || vehicles.tank(p, vehicle) == null || !near(entity.getLocation(), h.anchor)
                || !near(p.getLocation(), entity.getLocation()) || !near(p.getLocation(), h.anchor)) {
            say(p, "Park your own empty vehicle within hose reach."); return true;
        }
        if (hoses.values().stream().anyMatch(other -> vehicle.equals(other.vehicle))) { say(p, "The vehicle already has a nozzle."); return true; }
        h.attach(p, vehicle, entity.getLocation());
        return true;
    }
    private void updateHose(Player p, FuelHose h, boolean second) {
        if (!near(p.getLocation(), h.anchor) || p.isDead() || h.slot != p.getInventory().getHeldItemSlot()) { stop(p, "Nozzle returned."); return; }
        if (!h.port) {
            var block = h.anchor.getBlock(); var e = trophies.journal().at(RancorTrophies.cell(block));
            if (!trophies.ready(e) || !PUMP.equals(type(e)) || !allowed(p, block)) { stop(p, "Pump disconnected."); return; }
        }
        if (h.vehicle == null) { h.draw(p, null); return; }
        var entity = vehicles.entity(h.vehicle); var tank = vehicles.tank(p, h.vehicle);
        if (tank == null || entity == null || !near(entity.getLocation(), h.anchor) || entity.getLocation().distanceSquared(h.parked) > 1) {
            stop(p, "Vehicle disconnected."); return;
        }
        var tip = entity.getLocation().add(0,.64,0);
        var towardPump = h.anchor.toVector().subtract(tip.toVector()).setY(0);
        if (towardPump.lengthSquared() > .01)
            tip.add(towardPump.normalize().multiply(tank.capacity() <= 250 ? .55 : 1.25));
        h.draw(p, tip);
        if (!second) return;
        int request = Math.min(pumpRate, tank.capacity() - tank.units());
        if (request == 0) { stop(p, "Tank full • " + tank.capacity() + "/" + tank.capacity() + " ⛽"); return; }
        int supplied = dispense(p, h, request);
        if (supplied == 0) { stop(p, "Station empty or fuel line disconnected."); return; }
        tip.getWorld().spawnParticle(Particle.CLOUD, tip, 5, .1,.06,.1,.012);
        int after = tank.units() + supplied;
        p.sendActionBar(Component.text(after + "/" + tank.capacity() + " ⛽", NamedTextColor.BLUE));
        if (after == tank.capacity()) stop(p, "Tank full • " + after + "/" + tank.capacity() + " ⛽");
    }
    private void stop(Player p, String reason) {
        var h = hoses.remove(p.getUniqueId());
        if (h != null) { h.close(p); if (reason != null) say(p, reason); }
    }
    @EventHandler public void quit(PlayerQuitEvent e) { stop(e.getPlayer(), null); portClicks.remove(e.getPlayer().getUniqueId()); }
    @EventHandler public void death(org.bukkit.event.entity.PlayerDeathEvent e) { stop(e.getEntity(), null); }
    @EventHandler public void world(PlayerChangedWorldEvent e) { stop(e.getPlayer(), null); }
    @EventHandler public void slot(PlayerItemHeldEvent e) { stop(e.getPlayer(), null); }
    @EventHandler public void open(InventoryOpenEvent e) { if (e.getPlayer() instanceof Player p) stop(p, null); }
    @EventHandler public void drop(PlayerDropItemEvent e) { if (hoses.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler public void swap(PlayerSwapHandItemsEvent e) { if (hoses.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    private static final class DrillMenu implements InventoryHolder {
        final UUID drill;
        final Inventory inventory = Bukkit.createInventory(this, 9, Component.text("Rhydonium drill"));
        DrillMenu(UUID drill) { this.drill = drill; }
        public Inventory getInventory() { return inventory; }
    }
    private ItemStack label(Material material, String text) {
        var stack = ItemStack.of(material); stack.editMeta(m -> m.displayName(Component.text(text, NamedTextColor.AQUA))); return stack;
    }
    private boolean validMenu(Player p, Entry e) {
        if (!trophies.ready(e)) return false;
        var block = trophies.loaded(e.cell());
        return near(p.getLocation(), block.getLocation()) && allowed(p, block);
    }
    private void refreshMenu(Player p, DrillMenu menu) {
        var e = trophies.journal().entries().get(menu.drill);
        if (!validMenu(p, e)) { p.closeInventory(); return; }
        int lv = level(trophies.decode(e));
        menu.inventory.setItem(2, label(Material.AMETHYST_SHARD, drillStatus(e, storage(e, null))));
        menu.inventory.setItem(4, label(Material.CLOCK, "Level " + lv + " • " + ((long)drillRate * lv) + " units/min"));
        menu.inventory.setItem(6, label(Material.ANVIL, lv >= maxLevel ? "Fully upgraded" : "Upgrade • " + upgradeCost + " neuranium"));
    }
    @EventHandler public void menu(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof DrillMenu menu)) return;
        event.setCancelled(true);
        if (event.getRawSlot() != 6 || !(event.getWhoClicked() instanceof Player p)) return;
        var e = trophies.journal().entries().get(menu.drill);
        if (!validMenu(p, e)) return;
        var item = trophies.decode(e); int lv = level(item);
        if (lv >= maxLevel) return;
        var cost = plugin.items().create("neuranium");
        if (!p.getInventory().containsAtLeast(cost, upgradeCost)) { say(p, "Requires " + upgradeCost + " neuranium ingots."); return; }
        cost.setAmount(upgradeCost);
        p.getInventory().removeItem(cost);
        try {
            item.editMeta(m -> m.getPersistentDataContainer().set(LEVEL, PersistentDataType.INTEGER, lv + 1));
            trophies.updateItem(e, item);
        } catch (RuntimeException error) { p.getInventory().addItem(cost); throw error; }
        refreshMenu(p, menu);
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof DrillMenu) e.setCancelled(true); }
    @Override public void close() {
        task.cancel();
        Bukkit.getOnlinePlayers().forEach(p -> stop(p, null));
        ports.values().forEach(port -> { port.target.remove(); port.model.remove(); });
        pipeTargets.values().forEach(Entity::remove);
        vehicles.nozzle((p,v) -> false); trophies.stations(null); HandlerList.unregisterAll(this);
    }
}
