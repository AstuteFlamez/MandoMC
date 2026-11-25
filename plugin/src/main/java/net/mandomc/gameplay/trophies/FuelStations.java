package net.mandomc.gameplay.trophies;

import java.util.*;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.credits.CreditLedger;
import net.mandomc.gameplay.vehicles.VehicleService;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.data.type.Gate;
import org.bukkit.block.data.type.GlassPane;
import org.bukkit.block.data.type.Wall;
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
    private static final NamespacedKey SERIAL = key("drill_serial"), MENU_CONTROL = key("menu_control");
    private final Set<UUID> upgrading = new HashSet<>();
    private static final NamespacedKey LEVEL = key("drill_level"), TRANSFER = key("fuel_delivery");
    private static NamespacedKey key(String name) { return new NamespacedKey("mandomc", name); }
    private final MandoPlugin plugin;
    private final RancorTrophies trophies;
    private final VehicleService vehicles;
    private final ConfigurationSection settings;
    private final int drillRate, pumpRate, upgradeCost, maxLevel, price;
    private final double reach;
    private final Map<UUID, FuelHose> hoses = new HashMap<>();
    private final List<FuelHose> rewinding = new ArrayList<>();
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
        upgradeCost = settings.isSet("upgrade-base-credits") ? positive("upgrade-base-credits") : 2500;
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
    private int legacyLevel(ItemStack item) { return item.getPersistentDataContainer().getOrDefault(LEVEL, PersistentDataType.INTEGER, 1); }
    private UUID serial(ItemStack item) {
        var id = item.getPersistentDataContainer().get(SERIAL, PersistentDataType.STRING);
        return id == null ? null : UUID.fromString(id);
    }
    private int level(ItemStack item) { return plugin.credits().ledger().drillLevel(serial(item), legacyLevel(item)); }
    private long upgradePrice(int level) { return (long) upgradeCost * level; }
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
        if (upgrading.contains(e.id())) return false;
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
    // A crafted line uses the wall's actual collision, selection box and multipart blockstate.
    void shapePipe(Block block) {
        if (!(block.getBlockData() instanceof Wall wall)) return;
        Wall shaped = (Wall) wall.clone();
        boolean vertical = false;
        for (BlockFace face : FACES) {
            int x = block.getX() + face.getModX(), z = block.getZ() + face.getModZ();
            if (!block.getWorld().isChunkLoaded(x >> 4, z >> 4)) continue;
            int y = block.getY() + face.getModY();
            if (y < block.getWorld().getMinHeight() || y >= block.getWorld().getMaxHeight()) continue;
            Block adjacent = block.getRelative(face);
            Cell cell = RancorTrophies.cell(adjacent);
            Entry entry = trophies.journal().at(cell);
            boolean port = entry != null && entry.phase() == Phase.PLACED && entry.cell().equals(cell)
                    && (isPipe(entry) || DRILL.equals(type(entry)) || PUMP.equals(type(entry))
                    || face.getModY() == 0 && BARREL.equals(type(entry)));
            if (face.getModY() != 0) {
                vertical |= port;
            } else {
                boolean connected = entry == null ? wallConnects(adjacent, face) : port;
                shaped.setHeight(face, connected ? Wall.Height.LOW : Wall.Height.NONE);
            }
        }
        // The vanilla post closes the exposed center faces on ends, elbows and T-junctions.
        boolean north = shaped.getHeight(BlockFace.NORTH) != Wall.Height.NONE;
        boolean south = shaped.getHeight(BlockFace.SOUTH) != Wall.Height.NONE;
        boolean east = shaped.getHeight(BlockFace.EAST) != Wall.Height.NONE;
        boolean west = shaped.getHeight(BlockFace.WEST) != Wall.Height.NONE;
        shaped.setUp(vertical || north != south || east != west || !(north || east || south || west));
        if (!wall.equals(shaped)) block.setBlockData(shaped, false);
    }

    private boolean wallConnects(Block block, BlockFace toward) {
        var data = block.getBlockData();
        Material material = block.getType();
        if (data instanceof Wall || data instanceof GlassPane || material == Material.GLASS_PANE || Tag.BARS.isTagged(material)) return true;
        if (data instanceof Gate gate) return gate.getFacing() != toward && gate.getFacing() != toward.getOppositeFace();
        if (Tag.LEAVES.isTagged(material) || Tag.SHULKER_BOXES.isTagged(material)) return false;
        return switch (material) {
            case BARRIER, CARVED_PUMPKIN, JACK_O_LANTERN, MELON, PUMPKIN -> false;
            default -> data.isFaceSturdy(toward.getOppositeFace(), BlockSupport.FULL);
        };
    }

    void refreshAdjacentPipes(Block changed) {
        for (BlockFace face : FACES) {
            var pipe = neighbor(changed, face);
            if (isPipe(pipe)) shapePipe(trophies.loaded(pipe.cell()));
        }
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
    private final Set<Cell> changedWalls = new HashSet<>();

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void wallPhysics(org.bukkit.event.block.BlockPhysicsEvent event) {
        var b = event.getBlock();
        if (b.getType() != Material.POLISHED_BLACKSTONE_WALL) return;
        var cell = RancorTrophies.cell(b);
        if (isPipe(trophies.journal().at(cell))) changedWalls.add(cell);
    }

    private void tick() {
        if (!changedWalls.isEmpty()) {
            var changes = List.copyOf(changedWalls);
            changedWalls.clear();
            for (Cell cell : changes) {
                var entry = trophies.journal().at(cell);
                if (trophies.ready(entry) && isPipe(entry)) shapePipe(trophies.loaded(cell));
            }
        }
        rewinding.removeIf(hose -> {
            if (!hose.rewind()) return false;
            hose.remove();
            return true;
        });
        ticks += 2;
        boolean second = ticks % 20 == 2;
        if (second) {
            refreshPorts();
            var all = trophies.journal().entries();
            types.keySet().retainAll(all.keySet());
            for (var e : all.values()) {
                if (!trophies.ready(e)) continue;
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
            if (p != null) updateHose(p, hoses.get(id));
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
            if (hoses.containsKey(p.getUniqueId())) {
                stop(p, "Nozzle returned.");
            } else if (port.name.equals("mandalore") && p.isSneaking()) {
                var full = plugin.items().create(BARREL); RhydoniumBarrel.fill(full, 500);
                plugin.credits().auctions().supply(p, full, price * 100L, true, () -> say(p, "Bought 500 units for " + price + " credits."));
            } else {
                start(p, port.pump, true);

            }
        }
    }
    @EventHandler(priority=EventPriority.LOWEST)
    public void nozzleInput(PlayerInteractEvent e) {
        var hose = hoses.get(e.getPlayer().getUniqueId());
        if (hose == null) return;
        if (e.getHand() == EquipmentSlot.HAND && e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().equals(hose.anchor.getBlock())) {
            e.setCancelled(true);
            stop(e.getPlayer(), "Nozzle returned.");
        } else if (hose.vehicle == null && (e.getAction() == Action.RIGHT_CLICK_AIR
                || e.getAction() == Action.RIGHT_CLICK_BLOCK || e.getAction() == Action.LEFT_CLICK_BLOCK)) {
            e.setCancelled(true);
        }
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
    private boolean hasSupply(Player p, Location anchor, boolean port) {
        if (port) {
            for (var stack : p.getInventory().getStorageContents())
                if (stack != null && stack.getAmount() == 1 && BARREL.equals(plugin.items().identify(stack))
                        && !pending(stack) && RhydoniumBarrel.units(stack) > 0) return true;
            return false;
        }
        var pump = trophies.journal().at(RancorTrophies.cell(anchor.getBlock()));
        return trophies.ready(pump) && storage(pump, p).stream().anyMatch(store -> store.units > 0);
    }

    private void start(Player p, Location anchor, boolean port) {
        if (hoses.containsKey(p.getUniqueId())) { stop(p, "Nozzle returned."); return; }
        if (hoses.values().stream().anyMatch(h -> h.anchor.equals(anchor))) { say(p, "This pump is in use."); return; }
        if (!near(p.getLocation(), anchor)) return;
        if (!hasSupply(p, anchor, port)) {
            say(p, port ? "Bring a single barrel containing fuel." : "Connect a barrel containing fuel to this pump.");
            return;
        }
        rewinding.removeIf(h -> {
            if (!h.anchor.equals(anchor)) return false;
            h.remove();
            return true;
        });
        hoses.put(p.getUniqueId(), new FuelHose(p, anchor, port, reach));
        p.playSound(anchor, Sound.BLOCK_CHAIN_PLACE, .5f, 1.4f);
        carryPrompt(p);
    }
    private void carryPrompt(Player p) {
        p.sendActionBar(Component.text("Nozzle ready  •  Right-click your parked vehicle", NamedTextColor.AQUA));
    }
    private static Component reading(int units, int capacity) {
        return Component.text(units + "/" + capacity + " ⛽", NamedTextColor.BLUE);
    }
    private boolean attach(Player p, UUID vehicle) {
        var h = hoses.get(p.getUniqueId());
        if (h == null) return false;
        if (h.vehicle != null) {
            if (h.vehicle.equals(vehicle) && p.isSneaking()) stop(p, "Nozzle disconnected.");
            else p.sendActionBar(Component.text("Sneak and right-click the connected vehicle to disconnect.", NamedTextColor.AQUA));
            return true;
        }
        var entity = vehicles.entity(vehicle);
        var tank = vehicles.tank(p, vehicle);
        if (entity == null || tank == null) { say(p, "Choose a parked, unoccupied vehicle you own."); return true; }
        if (!near(p.getLocation(), h.anchor) || !near(entity.getLocation(), h.anchor) || !near(p.getLocation(), entity.getLocation())) {
            say(p, "Park the vehicle within " + (int) reach + " blocks of the pump."); return true;
        }
        if (tank.units() >= tank.capacity()) { stop(p, "Tank already full."); p.sendActionBar(reading(tank.units(), tank.capacity())); return true; }
        if (hoses.values().stream().anyMatch(other -> vehicle.equals(other.vehicle))) { say(p, "The vehicle already has a nozzle."); return true; }
        h.attach(p, vehicle, entity.getLocation());
        h.drawAttached(entity.getLocation(), tank.capacity());
        p.playSound(entity.getLocation(), Sound.BLOCK_TRIPWIRE_CLICK_ON, .65f, .75f);
        p.sendActionBar(reading(tank.units(), tank.capacity()).append(Component.text("  •  Sneak-use to disconnect", NamedTextColor.GRAY)));
        return true;
    }
    private void updateHose(Player p, FuelHose h) {
        if (!near(p.getLocation(), h.anchor)) { stop(p, "Hose reach exceeded. Nozzle returned."); return; }
        if (p.isDead() || h.slot != p.getInventory().getHeldItemSlot()) { stop(p, null); return; }
        if (!h.port) {
            var block = h.anchor.getBlock(); var e = trophies.journal().at(RancorTrophies.cell(block));
            if (!trophies.ready(e) || !PUMP.equals(type(e)) || !allowed(p, block)) { stop(p, "Pump disconnected."); return; }
        }
        if (h.vehicle == null) {
            h.drawHand(p, ticks % 10 == 0);
            if (ticks % 40 == 0) carryPrompt(p);
            return;
        }
        var entity = vehicles.entity(h.vehicle); var tank = vehicles.tank(p, h.vehicle);
        if (tank == null || entity == null || !near(entity.getLocation(), h.anchor) || entity.getLocation().distanceSquared(h.parked) > 1) {
            stop(p, "Vehicle disconnected."); return;
        }
        var inlet = h.drawAttached(entity.getLocation(), tank.capacity());
        if (!h.flowDue()) return;
        int request = Math.min(pumpRate, tank.capacity() - tank.units());
        int supplied = request == 0 ? 0 : dispense(p, h, request);
        int after = tank.units() + supplied;
        if (supplied > 0) {
            h.delivered += supplied;
            inlet.getWorld().spawnParticle(Particle.CLOUD, inlet, 3, .045,.045,.045,.003);
            p.playSound(inlet, Sound.BLOCK_BUBBLE_COLUMN_BUBBLE_POP, .17f, .65f);
        }
        if (after == tank.capacity()) {
            stop(p, "Tank full. Delivered " + h.delivered + " units.");
            p.playSound(inlet, Sound.BLOCK_NOTE_BLOCK_PLING, .45f, 1.3f);
        } else if (supplied < request) {
            stop(p, (h.port ? "Carried fuel exhausted." : "Fuel supply empty or disconnected.") + " Delivered " + h.delivered + " units.");
        }
        p.sendActionBar(reading(after, tank.capacity()));
    }
    private void stop(Player p, String reason) {
        var h = hoses.remove(p.getUniqueId());
        if (h == null) return;
        if (h.vehicle == null) h.restoreHand(p);
        if (reason != null && h.anchor.getWorld() == p.getWorld() && h.anchor.getWorld().isChunkLoaded(h.anchor.getBlockX() >> 4, h.anchor.getBlockZ() >> 4)) {
            h.beginRewind();
            rewinding.add(h);
            p.playSound(h.anchor, Sound.BLOCK_CHAIN_HIT, .4f, 1.2f);
            say(p, reason);
        } else h.remove();
        p.sendActionBar(Component.empty());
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
    private ItemStack label(Material material, String title, String... detail) {
        var stack = ItemStack.of(material);
        stack.editMeta(meta -> {
            meta.itemName(Component.text(title, NamedTextColor.AQUA));
            meta.lore(Arrays.stream(detail).map(line -> (Component) Component.text(line, NamedTextColor.GRAY)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false)).toList());
            meta.getPersistentDataContainer().set(MENU_CONTROL, PersistentDataType.STRING, "drill");
        });
        return stack;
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
        menu.inventory.setItem(4, label(Material.CLOCK, "Level " + lv, ((long) drillRate * lv) + " units per minute"));
        menu.inventory.setItem(6, lv >= maxLevel ? label(Material.ANVIL, "Fully upgraded")
                : label(Material.ANVIL, "Upgrade to level " + (lv + 1),
                        "Production: " + ((long) drillRate * (lv + 1)) + " units/min",
                        "Cost: " + upgradePrice(lv) + " credits",
                        "Balance: " + CreditLedger.format(plugin.credits().ledger().balance(p.getUniqueId())) + " credits"));
    }
    @EventHandler public void menu(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof DrillMenu menu)) return;
        event.setCancelled(true);
        if (event.getRawSlot() != 6 || !event.isLeftClick() || !(event.getWhoClicked() instanceof Player p)) return;
        var e = trophies.journal().entries().get(menu.drill);
        if (!validMenu(p, e) || upgrading.contains(e.id())) return;
        var item = trophies.decode(e);
        int lv = level(item);
        if (lv >= maxLevel) return;
        long cents = upgradePrice(lv) * 100;
        var ledger = plugin.credits().ledger();
        UUID payer = p.getUniqueId();
        if (ledger.balance(payer) < cents) { say(p, "Requires " + upgradePrice(lv) + " credits."); return; }
        UUID serial = serial(item);
        if (serial == null) {
            serial = e.id();
            item.editMeta(meta -> meta.getPersistentDataContainer().set(SERIAL, PersistentDataType.STRING, e.id().toString()));
            trophies.updateItem(e, item);
        }
        UUID drill = serial;
        int carriedLevel = legacyLevel(item);
        upgrading.add(e.id());
        plugin.credits().auctionTask(() -> ledger.buyDrillUpgrade(payer, drill, carriedLevel, lv, cents), (bought, error) -> {
            upgrading.remove(e.id());
            if (error != null && !"insufficient".equals(error.getMessage()))
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Drill upgrade payment failed", error);
            if (!p.isOnline()) return;
            if (error != null) say(p, "insufficient".equals(error.getMessage()) ? "Insufficient credits." : "Could not save the upgrade.");
            else if (Boolean.TRUE.equals(bought)) say(p, "Drill upgraded to level " + (lv + 1) + " for " + upgradePrice(lv) + " credits.");
            if (p.getOpenInventory().getTopInventory().getHolder() == menu) refreshMenu(p, menu);
        });
    }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getView().getTopInventory().getHolder() instanceof DrillMenu) e.setCancelled(true); }
    @Override public void close() {
        task.cancel();
        Bukkit.getOnlinePlayers().forEach(p -> stop(p, null));
        rewinding.forEach(FuelHose::remove);
        rewinding.clear();
        ports.values().forEach(port -> { port.target.remove(); port.model.remove(); });
        vehicles.nozzle((p,v) -> false); trophies.stations(null); HandlerList.unregisterAll(this);
    }
}
