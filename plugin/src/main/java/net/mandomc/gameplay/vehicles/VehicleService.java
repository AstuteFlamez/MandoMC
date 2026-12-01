package net.mandomc.gameplay.vehicles;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.messaging.ChatMessages;
import net.mandomc.config.AtomicData;
import net.mandomc.gameplay.combat.CombatService;
import net.mandomc.gameplay.items.ItemCatalog;
import net.mandomc.gameplay.ui.MenuItems;
import net.mandomc.integrations.regions.VehicleProtection;
import net.mandomc.integrations.paper.VehicleHudPackets;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Owns vehicle identity, health persistence and seats. Native living damage owns hit application.
 */
public final class VehicleService implements Listener, AutoCloseable {
    public static final NamespacedKey ID = new NamespacedKey("mandomc", "vehicle_id");
    private static final NamespacedKey TOKEN = new NamespacedKey("mandomc", "vehicle_token");
    private static final String SELECTED_SKIN_LORE = "mandomc:vehicle-selected-skin";
    private static final String PACKED_HEALTH_LORE = "mandomc:vehicle-packed-health";
    private static final PlainTextComponentSerializer PLAIN_TEXT = PlainTextComponentSerializer.plainText();
    private static final String SKINS_PERMISSION = "mandomc.vehicles.skins";
    private static final double MENU_RANGE_SQUARED = 400;

    private enum State {
        PACKED,
        DEPLOYED,
        DESTROYED
    }

    static final class Record {
        boolean tutorial;
        UUID id, owner, token;
        String type;
        State state;
        VehicleSkin skin = VehicleSkin.FACTORY;
        double health, speed, sampledDistance;
        Location lastSample;
        VehicleFuel fuel;
        Location location;
        long hitUntil;
    }

    record Live(Record record, LivingEntity entity, VehicleModels.Handle model) {}

    private final JavaPlugin plugin;
    private final ItemCatalog items;
    private final CombatService combat;
    private final VehicleModels models;
    private final VehicleProtection protection;
    private final net.mandomc.gameplay.explosions.TemporaryExplosions explosions;
    private final ConfigurationSection messages;
    private final Map<String, VehicleDefinition> definitions = new LinkedHashMap<>();
    private final Map<UUID, Record> records = new LinkedHashMap<>();
    private final Map<UUID, Live> active = new LinkedHashMap<>();
    private final Map<UUID, UUID> entities = new HashMap<>();
    private final Map<UUID, Entity> attackers = new HashMap<>();
    private final Map<UUID, Integer> interactions = new HashMap<>();

    private record Ticket(World world, int x, int z) {}

    private final Set<Ticket> tickets = new HashSet<>();
    private final Path journal;
    private final BukkitTask task, restoreTask, menuTask;
    private final Map<String, ItemStack> emptySeatHeads = new HashMap<>();
    private final Map<String, String> emptySeatTitles = new HashMap<>();
    private boolean closed;
    private VehicleRepairs repairs;
    private final Hyperspace navigation;
    private final int speederCapacity, shipCapacity;
    private final double blocksPerUnit;
    private int sampleTicks;
    private final VehicleHud riderHud = new VehicleHud();
    private final VehicleHudPackets hudPackets;

    void weaponNotice(Player rider, net.kyori.adventure.text.Component message) {
        riderHud.notice(rider.getUniqueId(), System.nanoTime());
        rider.sendActionBar(message);
    }

    private final Set<UUID> fuelReceipts = new HashSet<>();
    private java.util.function.BiPredicate<Player, UUID> nozzle = (player, id) -> false;
    public void nozzle(java.util.function.BiPredicate<Player, UUID> nozzle) { this.nozzle = nozzle; }
    public record Tank(int units, int capacity) {}
    public Tank tank(Player player, UUID vehicle) {
        var live = active.get(vehicle);
        if (live == null || live.record.tutorial || !live.entity.isValid() || live.entity.isDead()
                || !live.record.owner.equals(player.getUniqueId()) || navigation.busy(vehicle)
                || combat.tagged(player) || combatLocked(live) || !live.model.riders().isEmpty()) return null;
        return new Tank(live.record.fuel.units(), capacity(live.record));
    }
    /** The debited barrel retains this transaction until the vehicle journal acknowledges it. */
    public void creditFuel(UUID transaction, UUID vehicle, int amount) {
        if (fuelReceipts.contains(transaction)) return;
        var r = Objects.requireNonNull(records.get(vehicle), "Missing fuel recipient");
        int before = r.fuel.units();
        if (amount <= 0 || amount > capacity(r) - before) throw new IllegalStateException("Invalid fuel transfer");
        r.fuel.set(before + amount);
        fuelReceipts.add(transaction);
        try { save(); }
        catch (RuntimeException error) { fuelReceipts.remove(transaction); r.fuel.set(before); throw error; }
    }
    public void retireFuelReceipt(UUID transaction) { fuelReceipts.remove(transaction); }
    public Hyperspace navigation() { return navigation; }
    int capacity(Record r) { return capacity(r.type); }
    private int capacity(String type) { return definitions.get(type).aerial() ? shipCapacity : speederCapacity; }
    Live active(UUID id) { return active.get(id); }
    Live piloted(Player p) {
        for (Live live : active.values()) if (p.equals(live.model.driver())) return live;
        return null;
    }
    boolean combatLocked(Live live) {
        return live.record.hitUntil > System.currentTimeMillis() || live.model.riders().stream().anyMatch(combat::tagged);
    }

    boolean occupiedPad(Location pad, UUID self) {
        return active.values().stream().anyMatch(v -> !v.record.id.equals(self)
                && v.entity.getWorld().equals(pad.getWorld()) && v.entity.getLocation().distanceSquared(pad) < 53 * 53);
    }

    void moveScene(Record r, Location target) {
        var live = active.get(r.id);
        if (live != null && live.entity.getWorld().equals(target.getWorld())) {
            if (!live.entity.teleport(target)) throw new IllegalStateException("Ship movement cancelled");
            return;
        }
        if (live != null) remove(live);
        var checkpoint = r.location;
        try { r.location = target.clone(); spawn(r); }
        finally { r.location = checkpoint; }
    }

    void checkpoint(Record r, Location at, int cost) {
        var previous = r.location;
        VehicleFuel previousFuel = r.fuel;
        r.location = at.clone();
        r.fuel = new VehicleFuel(previousFuel.units(), previousFuel.distance());
        r.fuel.set(previousFuel.units() - cost);
        try { save(); }
        catch (RuntimeException error) { r.location = previous; r.fuel = previousFuel; throw error; }
        r.lastSample = null;
        r.sampledDistance = r.speed = 0;
    }

    private void fuelCommand(org.bukkit.command.CommandSender sender, String[] args) {
        if (!sender.hasPermission("mandomc.admin.vehiclefuel")) { sender.sendMessage("Permission denied."); return; }
        if (args.length < 2) { sender.sendMessage("Use /vehiclefuel <owner> <fill|add|set> [units]"); return; }
        var owner = Bukkit.getPlayerExact(args[0]);
        var r = owner == null ? null : records.values().stream().filter(v -> !v.tutorial && v.state == State.DEPLOYED
                && owner.getUniqueId().equals(v.owner)).findFirst().orElse(null);
        if (r == null) { sender.sendMessage("That online player has no deployed vehicle."); return; }
        if (navigation.busy(r.id)) { sender.sendMessage("That ship is making a hyperdrive jump."); return; }
        int before = r.fuel.units(), maximum = capacity(r), after;
        try {
            if (args[1].equalsIgnoreCase("fill") && args.length == 2) after = maximum;
            else {
                if (args.length != 3) throw new IllegalArgumentException();
                int units = Integer.parseInt(args[2]);
                if (units < 0) throw new IllegalArgumentException();
                after = switch (args[1].toLowerCase(Locale.ROOT)) {
                    case "add" -> (int)Math.min(maximum, (long)before + units);
                    case "set" -> Math.min(maximum, units);
                    default -> throw new IllegalArgumentException();
                };
            }
        } catch (IllegalArgumentException error) {
            sender.sendMessage("Use fill, add <nonnegative units>, or set <nonnegative units>."); return;
        }
        VehicleFuel previous = r.fuel;
        r.fuel = new VehicleFuel(after, args[1].equalsIgnoreCase("add") && after < maximum ? previous.distance() : 0);
        try { save(); } catch (RuntimeException error) { r.fuel = previous; throw error; }
        sender.sendMessage(owner.getName() + " • " + definitions.get(r.type).name() + " • " + before + " → " + after + "/" + maximum + " ⛽");
    }

    public void repairs(VehicleRepairs repairs) { this.repairs = repairs; }
    private final int maxActive, combatSeconds;
    private final double packSpeedSquared;

    public VehicleService(
            JavaPlugin plugin,
            ItemCatalog items,
            CombatService combat,
            VehicleModels models,
            VehicleProtection protection,
            net.mandomc.gameplay.explosions.TemporaryExplosions explosions,
            ConfigurationSection messages)
            throws Exception {
        this.plugin = plugin;
        this.items = items;
        this.combat = combat;
        this.models = models;
        this.protection = protection;
        this.explosions = explosions;
        this.messages = Objects.requireNonNull(messages);
        for (String id : List.of("speederbike", "xwing", "tiefighter", "uwing")) {
            String path = "vehicles/" + id + ".yml";
            if (!new java.io.File(plugin.getDataFolder(), path).exists())
                plugin.saveResource(path, false);
            var data = new YamlConfiguration();
            data.load(new java.io.File(plugin.getDataFolder(), path));
            if (id.equals("speederbike") && data.getDouble("health") == 400) {
                data.set("health", 50);
                data.save(new java.io.File(plugin.getDataFolder(), path));
            }
            if (id.equals("uwing") && data.getInt("passenger-seat-layout") < 1) {
                var seats = new ArrayList<>(data.getStringList("passenger-seats"));
                if (!data.contains("gunner-seats") && seats.remove("seatone")) {
                    data.set("gunner-seats", List.of("seatone"));
                }
                if (seats.isEmpty()) try (var reader = new java.io.InputStreamReader(
                        Objects.requireNonNull(plugin.getResource(path)), java.nio.charset.StandardCharsets.UTF_8)) {
                    seats.addAll(YamlConfiguration.loadConfiguration(reader).getStringList("passenger-seats"));
                }
                data.set("passenger-seats", seats);
                data.set("passenger-seat-layout", 1);
                data.save(new java.io.File(plugin.getDataFolder(), path));
            }
            definitions.put(id, VehicleDefinition.read(id, data));
        }
        String settingsPath = "vehicles/settings.yml";
        if (!new java.io.File(plugin.getDataFolder(), settingsPath).exists())
            plugin.saveResource(settingsPath, false);
        var settings = new YamlConfiguration();
        settings.load(new java.io.File(plugin.getDataFolder(), settingsPath));
        maxActive = settings.getInt("max-deployed");
        combatSeconds = settings.getInt("combat-seconds");
        double packSpeed = settings.getDouble("packing-max-horizontal-speed");
        packSpeedSquared = packSpeed * packSpeed;
        if (settings.getInt("schema-version") != 1
                || maxActive < 1
                || maxActive > 128
                || combatSeconds < 1
                || combatSeconds > 300
                || !Double.isFinite(packSpeed)
                || packSpeed < 0
                || packSpeed > .2)
            throw new IllegalArgumentException("vehicles/settings.yml: invalid limits");
        String menuPath = "vehicles/menu.yml";
        if (!new java.io.File(plugin.getDataFolder(), menuPath).exists()) plugin.saveResource(menuPath, false);
        var menu = YamlConfiguration.loadConfiguration(new java.io.File(plugin.getDataFolder(), menuPath));
        if (menu.getInt("schema-version") != 1) throw new IllegalArgumentException("vehicles/menu.yml: expected schema 1");
        for (String key : List.of("rebel-pilot", "tie-pilot", "speeder-pilot", "rebel-gunner")) {
            String texture = menu.getString("heads." + key + ".texture", "");
            String title = menu.getString("heads." + key + ".title", "");
            if (!texture.matches("[0-9a-f]{32,64}") || title.isBlank())
                throw new IllegalArgumentException("vehicles/menu.yml: invalid head " + key);
            var head = new ItemStack(Material.PLAYER_HEAD);
            var meta = (org.bukkit.inventory.meta.SkullMeta) head.getItemMeta();
            var profile = Bukkit.createProfile(UUID.nameUUIDFromBytes(texture.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"https://textures.minecraft.net/texture/" + texture + "\"}}}";
            profile.setProperty(new com.destroystokyo.paper.profile.ProfileProperty("textures",
                    Base64.getEncoder().encodeToString(json.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
            meta.setPlayerProfile(profile);
            head.setItemMeta(meta);
            emptySeatHeads.put(key, head);
            emptySeatTitles.put(key, title);
        }
        String navPath = "vehicles/navigation.yml";
        var navFile = new java.io.File(plugin.getDataFolder(), navPath);
        if (!navFile.exists()) plugin.saveResource(navPath, false);
        var nav = new YamlConfiguration();
        nav.load(navFile);
        speederCapacity = nav.getInt("speeder-capacity");
        shipCapacity = nav.getInt("ship-capacity");
        blocksPerUnit = nav.getDouble("blocks-per-unit");
        if (nav.getInt("schema-version") != 1 || speederCapacity <= 0 || shipCapacity <= 0
                || !Double.isFinite(blocksPerUnit) || blocksPerUnit <= 0) throw new IllegalArgumentException(navPath);
        navigation = new Hyperspace(plugin, this, nav);
        items.categoryPresentation("vehicles", this::refreshStats);
        var fuelCommand = Objects.requireNonNull(plugin.getCommand("vehiclefuel"));
        fuelCommand.setExecutor((sender, command, label, args) -> { fuelCommand(sender, args); return true; });
        fuelCommand.setTabCompleter((sender, command, label, args) -> args.length == 1 ? null :
                args.length == 2 ? List.of("fill","add","set") : List.of());
        journal = plugin.getDataFolder().toPath().resolve("data/vehicles.yml");
        load();
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (String name : List.of("vehicle", "recallvehicle")) {
            Objects.requireNonNull(plugin.getCommand(name)).setExecutor((sender, command, label, args) -> {
                if (!(sender instanceof Player player)) return true;
                if (args.length == 0 || args.length == 1 && args[0].equalsIgnoreCase("recall")) recall(player);
                else if (args.length == 1 && args[0].equalsIgnoreCase("menu")) {
                    Live live = piloted(player);
                    if (live == null) player.sendMessage("Board the pilot seat to open vehicle controls.");
                    else player.openInventory(new Seats(live.record.id, player).getInventory());
                } else message(player, "recall-usage");
                return true;
            });
        }
        plugin.getCommand("vehicle").setTabCompleter((sender, command, label, args) ->
                args.length == 1 ? List.of("recall","menu") : List.of());
        restoreTask = Bukkit.getScheduler().runTaskLater(plugin, this::restore, 20);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        menuTask = Bukkit.getScheduler().runTaskTimer(plugin, this::refreshSeatMenus, 2, 2);
        hudPackets = Bukkit.getPluginManager().isPluginEnabled("packetevents") ? new VehicleHudPackets(riderHud) : null;
    }

    public Set<String> types() {
        return Collections.unmodifiableSet(definitions.keySet());
    }

    public boolean managed(Entity entity) {
        return entity != null && entities.containsKey(entity.getUniqueId());
    }

    public int activeCount() {
        return active.size();
    }

    public LivingEntity entity(UUID id) {
        var live = active.get(id);
        return live == null ? null : live.entity;
    }

    public UUID identity(Entity e) {
        return entities.get(e.getUniqueId());
    }

    public boolean mayDamage(Entity victim, Entity attacker) {
        var live = live(victim);
        if (live == null) return true;
        return protection.damage(victim.getLocation())
                && (attacker == null || protection.damage(attacker.getLocation()))
                && (attacker == null || !live.model.riders().contains(attacker));
    }

    /** Snapshot the launch platform; dismounting must not turn an in-flight shot into ordinary PvP. */
    public Entity combatVehicle(Entity source) {
        if (source == null) return null;
        String launch = source.getPersistentDataContainer().get(
                new NamespacedKey("mandomc", "vehicle_source"), org.bukkit.persistence.PersistentDataType.STRING);
        if (launch != null) {
            var live = active.get(UUID.fromString(launch));
            // Retain a denied source even after packing/destruction; never fall back to ordinary PvP.
            return live == null ? source : live.entity;
        }
        if (managed(source)) return source;
        if (source instanceof org.bukkit.entity.Projectile projectile
                && projectile.getShooter() instanceof Entity shooter) return combatVehicle(shooter);
        if (source instanceof org.bukkit.entity.TNTPrimed tnt && tnt.getSource() != source)
            return combatVehicle(tnt.getSource());
        if (source instanceof Player player)
            for (Live live : active.values()) if (live.model.riders().contains(player)) return live.entity;
        return null;
    }

    public boolean mayUse(Entity vehicle, Entity shooter, Location target) {
        return vehicle == null || (managed(vehicle) && vehicle.isValid() && !vehicle.isDead()
                && protection.use(vehicle.getLocation())
                && (shooter == null || protection.use(shooter.getLocation()))
                && protection.use(target));
    }

    private Live live(Entity entity) {
        return entity == null ? null : active.get(entities.get(entity.getUniqueId()));
    }

    void navigationNotice(Player player, String key, TagResolver... arguments) {
        String path = "hyperspace." + key;
        var template = Objects.requireNonNull(messages.getString(path), "vehicles." + path);
        var body = MiniMessage.miniMessage().deserialize(template, arguments);
        ChatMessages.send(player, "language/messages.yml", "vehicles." + path, body);
    }

    private void message(Player player, String key) {
        var message = MiniMessage.miniMessage().deserialize(Objects.requireNonNull(messages.getString(key), "vehicles." + key));
        if (net.mandomc.gameplay.tutorial.TutorialInventory.active(player)
                && plugin instanceof net.mandomc.bootstrap.MandoPlugin mando && mando.tutorial() != null)
            mando.tutorial().vehicleMessage(player, key);
        else player.sendMessage(message);
    }

    private void save() {
        var data = new YamlConfiguration();
        data.set("schema-version", 1);
        data.set("fuel-receipts", fuelReceipts.stream().map(UUID::toString).toList());
        for (Record r : records.values()) {
            if (r.tutorial) continue;
            String p = "vehicles." + r.id + ".";
            data.set(p + "owner", r.owner.toString());
            data.set(p + "token", r.token.toString());
            data.set(p + "type", r.type);
            data.set(p + "state", r.state.name());
            if (r.skin != VehicleSkin.FACTORY) data.set(p + "skin", r.skin.id());
            data.set(p + "health", r.health);
            data.set(p + "fuel", r.fuel.units());
            data.set(p + "fuel-distance", r.fuel.distance());
            data.set(p + "hit-until", r.hitUntil);
            if (r.location != null) {
                data.set(p + "world", r.location.getWorld().getUID().toString());
                data.set(p + "x", r.location.getX());
                data.set(p + "y", r.location.getY());
                data.set(p + "z", r.location.getZ());
                data.set(p + "yaw", r.location.getYaw());
            }
        }
        try {
            AtomicData.write(journal, data.saveToString());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot save vehicle lifecycle journal", e);
        }
    }

    private void load() throws Exception {
        if (!Files.exists(journal)) return;
        var data = new YamlConfiguration();
        data.load(journal.toFile());
        if (data.getInt("schema-version") != 1)
            throw new IllegalArgumentException("Invalid vehicle journal schema");
        for (var receipt : data.getStringList("fuel-receipts")) fuelReceipts.add(UUID.fromString(receipt));
        var section = data.getConfigurationSection("vehicles");
        if (section == null) return;
        boolean cappedHealth = false;
        for (String id : section.getKeys(false)) {
            var c = section.getConfigurationSection(id);
            var r = new Record();
            r.id = UUID.fromString(id);
            r.owner = UUID.fromString(c.getString("owner"));
            r.token = UUID.fromString(c.getString("token"));
            r.type = c.getString("type");
            r.state = State.valueOf(c.getString("state"));
            r.skin = VehicleSkin.restore(r.type, c.getString("skin"));
            r.health = c.getDouble("health");
            r.fuel = new VehicleFuel(Math.min(capacity(r), c.getInt("fuel", capacity(r))), c.getDouble("fuel-distance", 0));
            r.hitUntil = c.getLong("hit-until");
            var d = definitions.get(r.type);
            if (d != null && r.type.equals("speederbike") && Double.isFinite(r.health)
                    && r.health > d.health() && r.health <= 400) {
                r.health = d.health();
                cappedHealth = true;
            }
            if (d == null || !Double.isFinite(r.health) || r.health < 0 || r.health > d.health())
                throw new IllegalArgumentException("Invalid vehicle record: " + id);
            if (c.contains("world")) {
                World world = Bukkit.getWorld(UUID.fromString(c.getString("world")));
                if (world == null)
                    throw new IllegalStateException("Vehicle world not loaded for " + id);
                r.location =
                        new Location(
                                world,
                                c.getDouble("x"),
                                c.getDouble("y"),
                                c.getDouble("z"),
                                (float) c.getDouble("yaw"),
                                0);
                r.location.checkFinite();
            }
            if (r.state == State.DEPLOYED && (r.location == null || r.health <= 0))
                throw new IllegalArgumentException("Invalid deployed vehicle " + id);
            records.put(r.id, r);
        }
        // Packed-only fleets do not run the active-vehicle checkpoint tick.
        if (cappedHealth) save();
    }

    private void restore() {
        try {
            for (Record r : records.values()) if (r.state == State.DEPLOYED) spawn(r);
        } catch (RuntimeException error) {
            plugin.getLogger()
                    .log(
                            java.util.logging.Level.SEVERE,
                            "Vehicle restoration failed; repair models and restart",
                            error);
        }
    }

    private void spawn(Record r) {
        var d = definitions.get(r.type);
        holdChunks(r.location);
        var territories = Objects.requireNonNull(Bukkit.getServicesManager().load(
                net.mandomc.gameplay.territory.TerritoryService.class));
        var pig = territories.spawnVehicle(r.location, () -> r.location
                        .getWorld()
                        .spawn(
                                r.location,
                                Pig.class,
                                p -> {
                                    p.setAdult();
                                    p.setAgeLock(true);
                                    p.setAI(true);
                                    Bukkit.getMobGoals().removeAllGoals(p);
                                    p.setSilent(true);
                                    p.setPersistent(false);
                                    p.setRemoveWhenFarAway(false);
                                    p.setCollidable(false);
                                    p.getAttribute(Attribute.MAX_HEALTH).setBaseValue(d.health());
                                    p.setHealth(r.health);
                                    p.getAttribute(Attribute.MOVEMENT_SPEED)
                                            .setBaseValue(d.speed());
                                    p.setMaximumNoDamageTicks(0);
                                    p.getPersistentDataContainer()
                                            .set(ID, PersistentDataType.STRING, r.id.toString());
                                }));
        try {
            if (!pig.isValid() || pig.isDead()) throw new IllegalStateException("Vehicle base spawn was cancelled");
            var handle =
                    models.attach(
                            pig,
                            d,
                            r.skin,
                            new VehicleModels.Access() {
                                @Override
                                public boolean mayPilot(Player player) {
                                    return !closed
                                            && r.state == State.DEPLOYED
                                            && r.owner.equals(player.getUniqueId());
                                }

                                @Override
                                public boolean powered() { return r.tutorial || r.fuel.units() > 0; }
                                @Override
                                public boolean mayMove(Location from, Location to) {
                                    return movement(r.id, from, to);
                                }

                                @Override
                                public void interact(Player p) {
                                    interactWith(p, pig);
                                }
                            });
            if (!pig.isValid() || pig.isDead()) {
                handle.remove();
                throw new IllegalStateException("Vehicle base disappeared during model setup");
            }
            r.lastSample = null;
            active.put(r.id, new Live(r, pig, handle));
            entities.put(pig.getUniqueId(), r.id);
        } catch (RuntimeException | LinkageError error) {
            pig.remove();
            throw error;
        }
    }

    private boolean movement(UUID id, Location from, Location to) {
        var live = active.get(id);
        if (live == null || !from.getWorld().equals(to.getWorld())) return false;
        boolean tagged = live.model.riders().stream().anyMatch(combat::tagged);
        int samples = Math.max(1, (int) Math.ceil(from.distance(to) * 4));
        for (int i = 1; i <= samples; i++) {
            var point =
                    from.clone()
                            .add(
                                    to.toVector()
                                            .subtract(from.toVector())
                                            .multiply((double) i / samples));
            if (!point.getWorld().isChunkLoaded(point.getBlockX() >> 4, point.getBlockZ() >> 4)
                    || !point.getWorld().getWorldBorder().isInside(point)
                    || point.getY() < point.getWorld().getMinHeight()
                    || point.getY() >= point.getWorld().getMaxHeight() - 2
                    || (tagged && !protection.damage(point))) return false;
            if (tagged)
                for (Player rider : live.model.riders()) {
                    var riderPoint =
                            rider.getLocation().add(point.toVector().subtract(from.toVector()));
                    if (!protection.damage(riderPoint)) return false;
                }
        }
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void place(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND
                || e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = e.getItem();
        String type = items.identify(item);
        if (!definitions.containsKey(type)) return;
        // A denied block interaction must never be used to place a vehicle through protection.
        if (e.useInteractedBlock() == Event.Result.DENY) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        var location =
                e.getClickedBlock().getRelative(e.getBlockFace()).getLocation().add(.5, 0, .5);
        location.setYaw(p.getLocation().getYaw());
        if (net.mandomc.gameplay.tutorial.TutorialInventory.active(p)
                && plugin instanceof net.mandomc.bootstrap.MandoPlugin mando && mando.tutorial() != null)
            mando.tutorial().placeVehicle(p, item, location);
        else deploy(p, item, location);
    }

    public UUID deployTutorial(Player player, String type, Location location) {
        if (!net.mandomc.gameplay.tutorial.TutorialInventory.active(player)
                || !net.mandomc.gameplay.tutorial.TutorialInventory.world(location.getWorld())
                || !definitions.containsKey(type)) return null;
        var record = new Record(); record.tutorial = true;
        record.id = UUID.randomUUID(); record.owner = player.getUniqueId(); record.token = UUID.randomUUID();
        record.type = type; record.state = State.DEPLOYED; record.health = definitions.get(type).health();
        record.fuel = new VehicleFuel(capacity(record), 0);
        record.location = location.clone(); records.put(record.id, record);
        try { spawn(record); return record.id; }
        catch (RuntimeException error) { records.remove(record.id); throw error; }
    }
    public void removeTutorial(UUID id) {
        var record = records.get(id);
        if (record == null || !record.tutorial) return;
        var live = active.get(id); if (live != null) remove(live);
        records.remove(id); refreshTickets();
    }
    public UUID deploy(Player p, ItemStack item, Location location) {
        if (net.mandomc.gameplay.tutorial.TutorialInventory.active(p)) return null;
        String type = items.identify(item);
        if (!definitions.containsKey(type)) return null;
        if (p.isInsideVehicle()
                || combat.tagged(p)
                || !protection.blocks(location)
                || !protection.damage(location)
                || !location.getBlock().isPassable()
                || !location.clone().add(0, 1, 0).getBlock().isPassable()) {
            message(p, "placement-denied");
            return null;
        }
        if (active.size() >= maxActive
                || records.values().stream()
                        .anyMatch(
                                r ->
                                        r.state == State.DEPLOYED
                                                && r.owner.equals(p.getUniqueId()))) {
            message(p, "already-deployed");
            return null;
        }
        Record r;
        boolean created = false;
        var tags = item.getItemMeta().getPersistentDataContainer();
        String raw = tags.get(ID, PersistentDataType.STRING);
        if (raw != null) {
            try {
                r = records.get(UUID.fromString(raw));
            } catch (IllegalArgumentException ex) {
                message(p, "invalid");
                return null;
            }
            if (r == null
                    || r.state != State.PACKED
                    || !r.type.equals(type)
                    || !r.token.toString().equals(tags.get(TOKEN, PersistentDataType.STRING))) {
                message(p, "invalid");
                return null;
            }
        } else {
            r = new Record();
            r.id = UUID.randomUUID();
            r.owner = p.getUniqueId();
            r.token = UUID.randomUUID();
            r.type = type;
            r.state = State.PACKED;
            r.health = definitions.get(type).health();
            r.fuel = new VehicleFuel(capacity(r), 0);
            records.put(r.id, r);
            created = true;
        }
        UUID previousOwner = r.owner;
        Location previousLocation = r.location;
        r.owner = p.getUniqueId();
        r.location = location.clone();
        try {
            spawn(r);
            r.state = State.DEPLOYED;
            save();
        } catch (RuntimeException | LinkageError error) {
            var spawned = active.remove(r.id);
            if (spawned != null) {
                entities.remove(spawned.entity.getUniqueId());
                spawned.model.remove();
                spawned.entity.remove();
            }
            r.state = State.PACKED;
            r.owner = previousOwner;
            r.location = previousLocation;
            if (created) records.remove(r.id);
            refreshTickets();
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Cannot deploy " + type, error);
            message(p, "unavailable");
            return null;
        }
        item.subtract(1);
        p.saveData();
        message(p, "deployed");
        return r.id;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent e) {
        if (!managed(e.getRightClicked())) return;
        e.setCancelled(true);
        if (e.getHand() == EquipmentSlot.HAND) interactWith(e.getPlayer(), e.getRightClicked());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interactAt(PlayerInteractAtEntityEvent e) {
        if (!managed(e.getRightClicked())) return;
        e.setCancelled(true);
        if (e.getHand() == EquipmentSlot.HAND) interactWith(e.getPlayer(), e.getRightClicked());
    }

    public void interactWith(Player p, Entity entity) {
        var live = live(entity);
        if (live == null
                || p.getWorld() != entity.getWorld()
                || p.getLocation().distanceSquared(entity.getLocation()) > MENU_RANGE_SQUARED) return;
        if (interactions.getOrDefault(p.getUniqueId(), -1) == Bukkit.getCurrentTick()) return;
        interactions.put(p.getUniqueId(), Bukkit.getCurrentTick());
        if (nozzle.test(p, live.record.id)) return;
        if (navigation.busy(live.record.id)) return;
        if (live.record.tutorial) {
            if (plugin instanceof net.mandomc.bootstrap.MandoPlugin mando && mando.tutorial() != null)
                mando.tutorial().board(p, live.record.id);
            return;
        }
        if (p.isSneaking() && repairs != null && repairs.isWrench(p.getInventory().getItemInMainHand())) {
            repairs.start(p, live.record.id);
            return;
        }
        if (p.isSneaking()) {
            pack(p, live.record.id);
            return;
        }
        p.openInventory(new Seats(live.record.id, p).getInventory());
    }

    public boolean mount(Player p, UUID id, boolean driver) {
        return mount(p, id, driver ? VehicleModels.Seat.PILOT : VehicleModels.Seat.PASSENGER);
    }

    public record FiringPlatform(UUID id, String type, LivingEntity entity, List<Location> muzzles,
            org.bukkit.util.Vector direction, Set<UUID> excluded) {}

    public String mountedType(Player player) {
        for (Live live : active.values()) if (live.model.riders().contains(player)) return live.record.type;
        return null;
    }

    public FiringPlatform firingPlatform(Player player, List<String> bones) {
        for (Live live : active.values()) {
            if (!live.entity.isValid() || live.entity.isDead() || !live.model.riders().contains(player)) continue;
            if (!player.equals(live.model.driver()) && !live.model.mayShoot(player)) return null;
            var excluded = new HashSet<UUID>();
            live.model.riders().forEach(p -> excluded.add(p.getUniqueId()));
            excluded.add(live.entity.getUniqueId());
            excluded.add(live.record.owner);
            var muzzles = new ArrayList<Location>();
            for (String bone : bones) {
                var location = live.model.muzzle(bone);
                if (location == null) return null; // Missing cannon bones fail closed.
                muzzles.add(location);
            }
            return new FiringPlatform(live.record.id, live.record.type, live.entity,
                    List.copyOf(muzzles), live.model.aim(), Set.copyOf(excluded));
        }
        return null;
    }

    public List<Player> cannonOperators(UUID id) {
        var live = active.get(id);
        if (live == null) return List.of();
        return live.model.riders().stream().filter(p -> p.equals(live.model.driver()) || live.model.mayShoot(p)).toList();
    }

    public boolean occupant(UUID id, UUID player) {
        var live = active.get(id);
        return live != null && live.model.riders().stream().anyMatch(p -> p.getUniqueId().equals(player));
    }

    public boolean repairable(Player player, UUID id, double reach) {
        var live = active.get(id);
        if (live == null || !live.entity.isValid() || live.entity.isDead() || player.isDead() || player.isInsideVehicle()
                || mountedType(player) != null || combat.tagged(player)
                || live.record.hitUntil > System.currentTimeMillis()
                || player.getWorld() != live.entity.getWorld() || !live.model.riders().isEmpty()
                || !VehicleModels.grounded(live.entity)
                || live.entity.getVelocity().clone().setY(0).lengthSquared() > packSpeedSquared) return false;
        var box = live.entity.getBoundingBox();
        var point = player.getLocation().toVector();
        double dx = Math.max(0, Math.max(box.getMinX() - point.getX(), point.getX() - box.getMaxX()));
        double dy = Math.max(0, Math.max(box.getMinY() - point.getY(), point.getY() - box.getMaxY()));
        double dz = Math.max(0, Math.max(box.getMinZ() - point.getZ(), point.getZ() - box.getMaxZ()));
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    public double repair(UUID id, double amount) {
        var live = active.get(id);
        if (live == null || !live.entity.isValid() || live.entity.isDead() || !Double.isFinite(amount) || amount <= 0) return 0;
        double before = live.entity.getHealth();
        double after = Math.min(definitions.get(live.record.type).health(), before + amount);
        if (after == before) return 0;
        live.entity.setHealth(after);
        live.record.health = after;
        return after - before;
    }

    public double maxHealth(UUID id) {
        var live = active.get(id);
        return live == null ? 0 : definitions.get(live.record.type).health();
    }

    public UUID id(Entity entity) {
        var live = live(entity);
        return live == null ? null : live.record.id;
    }

    /** Handheld weapons can fire again as soon as the player leaves their vehicle seat. */
    public boolean mayShoot(Player player) {
        return mountedType(player) == null;
    }

    public static boolean blocksHandheldWeapon(JavaPlugin plugin, Player player) {
        return plugin instanceof net.mandomc.bootstrap.MandoPlugin mando
                && mando.vehicles() != null && !mando.vehicles().mayShoot(player);
    }

    public boolean mount(Player p, UUID id, VehicleModels.Seat seat) {
        return mount(p, id, seat, null);
    }

    private boolean mount(Player p, UUID id, VehicleModels.Seat seat, String seatId) {
        boolean driver = seat == VehicleModels.Seat.PILOT;
        var live = active.get(id);
        // ModelEngine seats are virtual: Bukkit's isInsideVehicle alone cannot detect them.
        if (active.values().stream().anyMatch(v -> v != live && v.model.riders().contains(p))) {
            message(p, "occupied");
            return false;
        }
        if (live == null
                || p.isDead()
                || (p.isInsideVehicle() && !live.model.riders().contains(p))
                || p.getWorld() != live.entity.getWorld()
                || p.getLocation().distanceSquared(live.entity.getLocation()) > 400) return false;
        if (navigation.busy(id)) return false;
        if (driver && !live.record.owner.equals(p.getUniqueId())) {
            message(p, "owner-only");
            return false;
        }
        if (driver && live.model.driver() != null) {
            message(p, "occupied");
            return false;
        }
        if (combat.tagged(p) && !protection.damage(live.entity.getLocation())) {
            message(p, "combat");
            return false;
        }
        boolean mounted = live.model.mount(p, seat, seatId);
        message(
                p,
                mounted
                        ? (seat == VehicleModels.Seat.GUNNER
                                ? "gunner-controls"
                                : seat == VehicleModels.Seat.PASSENGER
                                        ? "passenger-controls"
                                        : definitions.get(live.record.type).aerial()
                                                ? "flight-controls"
                                                : "ground-controls")
                        : "occupied");
        if (mounted && seat != VehicleModels.Seat.PASSENGER) message(p, "cannon-controls");
        return mounted;
    }

    public boolean pack(Player p, UUID id) {
        var live = active.get(id);
        if (live == null || navigation.busy(id)) return false;
        if (!live.record.owner.equals(p.getUniqueId())) {
            message(p, "owner-only");
            return false;
        }
        if (!live.model.riders().isEmpty()
                || live.entity.getVelocity().setY(0).lengthSquared() > packSpeedSquared
                || !VehicleModels.grounded(live.entity)) {
            message(p, "pack-stationary");
            return false;
        }
        if (combat.tagged(p) || live.record.hitUntil > System.currentTimeMillis()) {
            message(p, "combat");
            return false;
        }
        if (p.getInventory().firstEmpty() < 0) {
            message(p, "inventory-full");
            return false;
        }
        return returnPacked(p, live.record, live);
    }

    /** Recover the owner's deployed identity, including an invalid/missing base, without minting another vehicle. */
    public boolean recall(Player player) {
        if (net.mandomc.gameplay.tutorial.TutorialInventory.active(player)
                || net.mandomc.gameplay.admin.StaffMode.active(player)) {
            message(player, "recall-temporary");
            return false;
        }
        var record = records.values().stream().filter(r -> !r.tutorial && r.state == State.DEPLOYED
                && r.owner.equals(player.getUniqueId())).findFirst().orElse(null);
        if (record == null || navigation.busy(record.id)) { message(player, "recall-none"); return false; }
        var live = active.get(record.id);
        if (live != null && live.entity.isValid() && !live.entity.isDead()) return pack(player, record.id);
        if (player.isDead() || player.isInsideVehicle() || combat.tagged(player)
                || record.hitUntil > System.currentTimeMillis()) { message(player, "combat"); return false; }
        if (record.health <= 0) { message(player, "recall-none"); return false; }
        if (player.getInventory().firstEmpty() < 0) { message(player, "inventory-full"); return false; }
        return returnPacked(player, record, live);
    }

    private boolean returnPacked(Player player, Record record, Live live) {
        UUID oldToken = record.token;
        double oldHealth = record.health;
        Location oldLocation = record.location;
        if (live != null && live.entity.isValid() && !live.entity.isDead()) {
            record.health = live.entity.getHealth();
            record.location = live.entity.getLocation();
        }
        record.token = UUID.randomUUID();
        record.state = State.PACKED;
        try {
            save();
        } catch (RuntimeException error) {
            record.state = State.DEPLOYED;
            record.token = oldToken;
            record.health = oldHealth;
            record.location = oldLocation;
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Cannot recall vehicle", error);
            message(player, "unavailable");
            return false;
        }
        if (live != null) remove(live);
        refreshTickets();
        player.getInventory().addItem(packed(record));
        player.saveData();
        message(player, "packed");
        return true;
    }

    public Map<String, Integer> seatCounts() {
        var seats = new HashMap<String, Integer>();
        definitions.forEach((id, vehicle) -> seats.put(id, 1 + vehicle.gunners().size() + vehicle.passengers().size()));
        return Map.copyOf(seats);
    }

    List<String> stats(String type) {
        var definition = definitions.get(type);
        return List.of("Hyperdrive: " + (navigation.supports(type) ? "Yes" : "No"),
                "Max Health: " + (int)definition.health(), "Max Fuel: " + capacity(type),
                String.format(Locale.ROOT, "Max BPS: %.1f", definition.maxBps()));
    }

    private boolean refreshStats(String type, ItemStack item) {
        var definition = definitions.get(type);
        if (definition == null) return false;
        var meta = item.getItemMeta();
        var old = meta.lore();
        var lore = new ArrayList<>(Objects.requireNonNullElse(old, List.<Component>of()));
        // Keep the catalog badges, description, controls and packed vehicle readouts around this block.
        lore.removeIf(line -> PLAIN_TEXT.serialize(line).matches("^(Hyperdrive|Hyperspace|Max Health|Max Fuel|Max BPS): .*"));
        int index = Math.min(3, lore.size());
        for (String stat : stats(type)) lore.add(index++, net.kyori.adventure.text.Component.text(stat,
                net.kyori.adventure.text.format.NamedTextColor.GRAY)
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        if (!meta.getPersistentDataContainer().has(ID, PersistentDataType.STRING)) {
            lore.removeIf(line -> SELECTED_SKIN_LORE.equals(line.insertion()));
            lore.add(selectedSkin(VehicleSkin.FACTORY));
        }
        if (lore.equals(old)) return false;
        meta.lore(lore); item.setItemMeta(meta);
        return true;
    }

    public boolean refreshPackedHealth(ItemStack item) {
        String type = items.identify(item);
        if (!definitions.containsKey(type)) return false;
        var meta = item.getItemMeta();
        var tags = meta.getPersistentDataContainer();
        String raw = tags.get(ID, PersistentDataType.STRING);
        if (raw == null) return false;
        Record record;
        try { record = records.get(UUID.fromString(raw)); }
        catch (IllegalArgumentException ignored) { return false; }
        if (record == null || record.state != State.PACKED || !type.equals(record.type)
                || !record.token.toString().equals(tags.get(TOKEN, PersistentDataType.STRING))) return false;
        if (!presentPacked(meta, record)) return false;
        return item.setItemMeta(meta);
    }

    private Component selectedSkin(VehicleSkin skin) {
        return menuText("packed-skin", Placeholder.component("skin", skinText(skin.id())))
                .insertion(SELECTED_SKIN_LORE);
    }

    private boolean presentPacked(ItemMeta meta, Record record) {
        var before = meta.lore();
        var lore = new ArrayList<>(Objects.requireNonNullElse(before, List.<Component>of()));
        // The old packed format ended with fuel and health, including server-specific health labels.
        if (lore.size() >= 2 && PLAIN_TEXT.serialize(lore.get(lore.size() - 2)).endsWith(" ⛽")) {
            lore.removeLast();
            lore.removeLast();
        }
        lore.removeIf(line -> {
            var text = PLAIN_TEXT.serialize(line);
            return SELECTED_SKIN_LORE.equals(line.insertion()) || PACKED_HEALTH_LORE.equals(line.insertion())
                    || text.startsWith("Health: ") || text.endsWith(" ⛽");
        });
        lore.add(selectedSkin(record.skin));
        lore.add(navigation.fuelLine(record.fuel.units(), capacity(record)));
        lore.add(menuText("packed-health",
                Placeholder.unparsed("health", Integer.toString((int) Math.ceil(record.health))),
                Placeholder.unparsed("max", Integer.toString((int) definitions.get(record.type).health())))
                .insertion(PACKED_HEALTH_LORE));
        NamespacedKey model = record.skin == VehicleSkin.FACTORY
                ? items.create(record.type).getItemMeta().getItemModel() : previewModel(record.type, record.skin);
        if (lore.equals(before) && Objects.equals(model, meta.getItemModel())) return false;
        meta.lore(lore);
        meta.setItemModel(model);
        return true;
    }

    private boolean refreshVehicleItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        String type = item.getItemMeta().getPersistentDataContainer().get(ItemCatalog.ITEM_ID, PersistentDataType.STRING);
        if (type == null || !definitions.containsKey(type)) return false;
        boolean changed = refreshStats(type, item);
        return refreshPackedHealth(item) || changed;
    }

    private void refreshPackedInventory(org.bukkit.inventory.Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            var item = inventory.getItem(slot);
            if (refreshVehicleItem(item)) inventory.setItem(slot, item);
        }
    }

    @EventHandler public void joinPackedInventory(PlayerJoinEvent event) {
        refreshPackedInventory(event.getPlayer().getInventory());
    }

    @EventHandler public void openPackedInventory(InventoryOpenEvent event) {
        refreshPackedInventory(event.getInventory());
        refreshPackedInventory(event.getPlayer().getInventory());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void pickupPackedVehicle(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        var stack = event.getItem().getItemStack();
        if (refreshVehicleItem(stack)) event.getItem().setItemStack(stack);
    }

    private ItemStack packed(Record r) {
        var item = Objects.requireNonNull(items.create(r.type));
        var meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(ID, PersistentDataType.STRING, r.id.toString());
        meta.getPersistentDataContainer().set(TOKEN, PersistentDataType.STRING, r.token.toString());
        presentPacked(meta, r);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void shootBow(EntityShootBowEvent event) {
        if (event.getEntity() instanceof Player player && !mayShoot(player)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void launch(org.bukkit.event.entity.ProjectileLaunchEvent event) {
        var projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Entity shooter)) return;
        Entity vehicle = combatVehicle(shooter);
        if (vehicle == null) return;
        if (shooter instanceof Player && projectile instanceof AbstractArrow) {
            event.setCancelled(true);
            return;
        }
        if (!mayUse(vehicle, shooter, projectile.getLocation())) { event.setCancelled(true); return; }
        projectile.getPersistentDataContainer().set(new NamespacedKey("mandomc", "vehicle_source"),
                org.bukkit.persistence.PersistentDataType.STRING, identity(vehicle).toString());
    }

    private boolean vehicleBlast(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(
                new NamespacedKey("mandomc", "vehicle_blast"), org.bukkit.persistence.PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void explosion(org.bukkit.event.entity.EntityExplodeEvent event) {
        Entity vehicle = combatVehicle(event.getEntity());
        if (!mayUse(vehicle, event.getEntity(), event.getLocation())
                || (vehicleBlast(event.getEntity()) && !protection.use(event.getLocation()))) {
            event.setCancelled(true); return;
        }
        if (vehicle != null || vehicleBlast(event.getEntity()))
            event.blockList().removeIf(block -> !protection.use(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void damage(EntityDamageEvent e) {
        Entity attacker = e.getDamageSource().getCausingEntity();
        Entity direct = e.getDamageSource().getDirectEntity();
        Entity vehicle = combatVehicle(direct);
        if (vehicle == null) vehicle = combatVehicle(attacker);
        if (!mayUse(vehicle, attacker, e.getEntity().getLocation())
                || (vehicleBlast(direct) && (!protection.use(direct.getLocation())
                    || !protection.use(e.getEntity().getLocation())))) e.setCancelled(true);
        if (!managed(e.getEntity())) return;
        if (navigation.busy(identity(e.getEntity()))) { e.setCancelled(true); return; }
        var cause = e.getCause();
        if (!(e instanceof EntityDamageByEntityEvent)
                && cause != EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                && cause != EntityDamageEvent.DamageCause.ENTITY_EXPLOSION
                && cause != EntityDamageEvent.DamageCause.VOID) e.setCancelled(true);
        else if (!mayDamage(e.getEntity(), attacker)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void hit(EntityDamageEvent e) {
        var live = live(e.getEntity());
        if (live == null || e.getFinalDamage() <= 0) return;
        Entity attacker = e.getDamageSource().getCausingEntity();
        if (attacker == null) attackers.remove(live.record.id);
        else attackers.put(live.record.id, attacker);
        live.record.hitUntil = System.currentTimeMillis() + combatSeconds * 1000L;
        live.record.health = Math.max(0, live.entity.getHealth() - e.getFinalDamage());
        for (Player rider : live.model.riders()) combat.tag(rider);
        if (attacker instanceof Player player) combat.tag(player);
        // Lethal hits are journaled by death() in this same native damage call.
        if (live.record.health > 0) save();
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void death(EntityDeathEvent e) {
        var live = live(e.getEntity());
        if (live == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        Entity attacker = e.getDamageSource().getCausingEntity();
        if (attacker == null) attacker = attackers.get(live.record.id);
        var location = live.entity.getLocation();
        live.record.health = 0;
        live.record.state = State.DESTROYED;
        save();
        remove(live);
        // Remove ownership/indexes first so chained native explosions cannot kill this identity
        // twice.
        if (protection.use(location)) explosions.explodeVehicle(location, attacker);
    }

    private void remove(Live live) {
        active.remove(live.record.id);
        attackers.remove(live.record.id);
        entities.remove(live.entity.getUniqueId());
        live.model.remove();
        live.entity.remove();
    }

    private void leave(Player p) {
        for (Live live : List.copyOf(active.values()))
            if (live.model.riders().contains(p)) live.model.eject(p);
        interactions.remove(p.getUniqueId());
        riderHud.forget(p.getUniqueId());
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        leave(e.getPlayer());
    }

    @EventHandler
    public void playerDeath(PlayerDeathEvent e) {
        leave(e.getPlayer());
    }

    @EventHandler
    public void world(PlayerChangedWorldEvent e) {
        leave(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void leash(PlayerLeashEntityEvent e) {
        if (managed(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void target(EntityTargetEvent e) {
        if (managed(e.getEntity())) e.setCancelled(true);
    }

    private void holdChunks(Location location) {
        int x = location.getBlockX() >> 4, z = location.getBlockZ() >> 4;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                var ticket = new Ticket(location.getWorld(), x + dx, z + dz);
                if (tickets.add(ticket))
                    ticket.world.addPluginChunkTicket(ticket.x, ticket.z, plugin);
            }
    }

    private void refreshTickets() {
        Set<Ticket> needed = new HashSet<>();
        for (Live live : active.values()) {
            var location = live.entity.getLocation();
            holdChunks(location);
            int x = location.getBlockX() >> 4, z = location.getBlockZ() >> 4;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    needed.add(new Ticket(location.getWorld(), x + dx, z + dz));
        }
        for (Ticket ticket : Set.copyOf(tickets))
            if (!needed.contains(ticket)) {
                ticket.world.removePluginChunkTicket(ticket.x, ticket.z, plugin);
                tickets.remove(ticket);
            }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void nativeMount(EntityMountEvent e) {
        if (managed(e.getMount())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void unload(org.bukkit.event.world.WorldUnloadEvent e) {
        if (active.values().stream().anyMatch(v -> v.entity.getWorld().equals(e.getWorld())))
            e.setCancelled(true);
    }

    private void refreshSeatMenus() {
        if (closed) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Seats seats) seats.refresh();
        }
    }

    private boolean mayChangeSkin(Player player, Live live) {
        return live != null && !closed && active.get(live.record.id) == live
                && !live.record.tutorial && live.record.state == State.DEPLOYED
                && live.record.owner.equals(player.getUniqueId()) && player.hasPermission(SKINS_PERMISSION)
                && !VehicleSkin.alternates(live.record.type).isEmpty() && !navigation.busy(live.record.id)
                && live.entity.isValid() && !live.entity.isDead() && !player.isDead()
                && player.getWorld() == live.entity.getWorld()
                && player.getLocation().distanceSquared(live.entity.getLocation()) <= MENU_RANGE_SQUARED;
    }

    private boolean changeSkin(Player player, Live live, VehicleSkin skin) {
        if (!mayChangeSkin(player, live)
                || (skin != VehicleSkin.FACTORY && !VehicleSkin.alternates(live.record.type).contains(skin))) {
            message(player, "skins.denied");
            return false;
        }
        var previous = live.record.skin;
        if (skin == previous) return true;
        try {
            live.model.skin(skin);
            live.record.skin = skin;
            save();
            return true;
        } catch (RuntimeException | LinkageError error) {
            live.record.skin = previous;
            try {
                live.model.skin(previous);
            } catch (RuntimeException | LinkageError rollback) {
                error.addSuppressed(rollback);
            }
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Cannot change vehicle skin " + live.record.id, error);
            message(player, "unavailable");
            return false;
        }
    }

    private Component skinText(String key, TagResolver... tags) {
        return menuText("skins." + key, tags);
    }

    private Component menuText(String key, TagResolver... tags) {
        return MiniMessage.miniMessage().deserialize(Objects.requireNonNull(messages.getString(key), key), tags)
                .decoration(TextDecoration.ITALIC, false);
    }

    private NamespacedKey previewModel(String type, VehicleSkin skin) {
        return new NamespacedKey("mandomc", skin == VehicleSkin.FACTORY
                ? "vehicles/" + type : "vehicles/skins/" + skin.id());
    }

    private ItemStack skinButton(Material material, Component title, Component... lore) {
        var item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(title);
            meta.lore(List.of(lore));
        });
        return MenuItems.control(item, "vehicle-skins");
    }

    private record VehicleSummary(int health, int fuel, VehicleSkin skin, boolean skinAccess) {}

    private ItemStack summaryItem(VehicleDefinition type, VehicleSummary summary) {
        var lore = new ArrayList<Component>();
        lore.add(menuText("summary.health", Placeholder.unparsed("current", Integer.toString(summary.health)),
                Placeholder.unparsed("max", Integer.toString((int) type.health()))));
        lore.add(menuText("summary.fuel", Placeholder.unparsed("current", Integer.toString(summary.fuel)),
                Placeholder.unparsed("max", Integer.toString(capacity(type.id())))));
        lore.add(menuText("summary.speed", Placeholder.unparsed("max", String.format(Locale.ROOT, "%.1f", type.maxBps()))));
        lore.add(menuText("summary.seats", Placeholder.unparsed("count",
                Integer.toString(1 + type.gunners().size() + type.passengers().size()))));
        lore.add(menuText(navigation.supports(type.id()) ? "summary.hyperdrive-yes" : "summary.hyperdrive-no"));
        lore.add(Component.empty());
        lore.add(skinText("current", Placeholder.component("skin", skinText(summary.skin.id()))));
        if (summary.skinAccess) lore.add(skinText("open"));
        var item = items.create(type.id());
        item.editMeta(meta -> {
            if (summary.skin != VehicleSkin.FACTORY) meta.setItemModel(previewModel(type.id(), summary.skin));
            meta.lore(lore);
            meta.getPersistentDataContainer().remove(ItemCatalog.ITEM_ID);
        });
        return MenuItems.control(item, "vehicle-summary");
    }

    private void switchMenu(Player player, Inventory from, Runnable open) {
        // Bukkit inventory views must be switched after the click event completes.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!closed && player.isOnline() && player.getOpenInventory().getTopInventory() == from) open.run();
        });
    }

    private void tick() {
        if (closed) return;
        sampleTicks++;
        boolean hud = sampleTicks % 5 == 0;
        if (sampleTicks % 20 == 0) refreshTickets();
        navigation.tick();
        for (Live live : List.copyOf(active.values())) {
            if (!live.entity.isValid() || navigation.busy(live.record.id)) continue;
            var r = live.record;
            var position = live.entity.getLocation();
            if (r.lastSample != null && position.getWorld() == r.lastSample.getWorld() && live.model.driver() != null) {
                double blocks = position.distance(r.lastSample);
                r.sampledDistance += blocks;
                if (!r.tutorial) r.fuel.move(blocks, blocksPerUnit);
            }
            r.lastSample = position;
            r.location = position;
            r.health = live.entity.getHealth();
            if (!hud) continue;
            r.speed = r.sampledDistance * 4;
            r.sampledDistance = 0;
            for (Player rider : live.model.riders()) {
                if (net.mandomc.gameplay.tutorial.TutorialInventory.active(rider)) continue;
                long now = System.nanoTime();
                // Some blasters update the overlay only at the start and end of a long reload.
                if (net.mandomc.integrations.weapons.WeaponMechanicsItems.reloading(rider)) {
                    riderHud.notice(rider.getUniqueId(), now);
                    continue;
                }
                if (!riderHud.statsVisible(rider.getUniqueId(), now)) continue;
                rider.sendActionBar(
                        navigation.hud((int)Math.ceil(r.health), (int)definitions.get(r.type).health(),
                                r.fuel.units(), capacity(r), r.speed).insertion(VehicleHud.STATS));
            }
        }
        if (!active.isEmpty() && sampleTicks % 100 == 0) save();
    }

    private final class Seats implements InventoryHolder {
        final UUID id;
        final Player viewer;
        final boolean cabinLayout;
        final int navigationSlot;
        final int vehicleSlot;
        final Inventory inventory;
        final Map<Integer, VehicleModels.SeatStatus> entries = new HashMap<>();
        List<VehicleModels.SeatStatus> displayed;
        VehicleSummary displayedSummary;

        Seats(UUID id, Player viewer) {
            this.id = id;
            this.viewer = viewer;
            var type = definitions.get(active.get(id).record.type);
            cabinLayout = type.id().equals("uwing") && type.gunners().size() == 1 && type.passengers().size() <= 6;
            inventory = Bukkit.createInventory(this, cabinLayout ? 45 : 36,
                    MiniMessage.miniMessage().deserialize(messages.getString("menu-title")));
            navigationSlot = inventory.getSize() - 9;
            vehicleSlot = inventory.getSize() - 1;
            if (navigation.supports(type.id()))
                inventory.setItem(navigationSlot, MenuItems.control(
                        Hyperspace.button(Material.COMPASS, "Hyperdrive", "Pilot • choose a destination"), "hyperdrive"));
            refresh();
        }

        void refresh() {
            var live = active.get(id);
            var seats = live == null ? List.<VehicleModels.SeatStatus>of() : live.model.seats();
            var summary = live == null ? null : new VehicleSummary((int) Math.ceil(live.record.health),
                    live.record.fuel.units(), live.record.skin, mayChangeSkin(viewer, live));
            if (!Objects.equals(summary, displayedSummary)) {
                displayedSummary = summary;
                inventory.setItem(vehicleSlot, summary == null ? null : summaryItem(definitions.get(live.record.type), summary));
                if (summary == null) MenuItems.fill(inventory);
            }
            if (seats.equals(displayed)) return;
            displayed = seats;
            MenuItems.fill(inventory);
            entries.clear();
            int spacing = seats.size() <= 5 ? 2 : 1;
            int start = seats.size() <= 5 ? 13 - (seats.size() - 1) : 9 + (9 - seats.size()) / 2;
            for (int i = 0; i < seats.size(); i++) {
                var seat = seats.get(i);
                int slot = start + i * spacing;
                int passenger = definitions.get(live.record.type).passengers().indexOf(seat.id());
                if (cabinLayout) slot = switch (seat.role()) {
                    case PILOT -> 12;
                    case GUNNER -> 14;
                    case PASSENGER -> 19 + passenger + (passenger >= 3 ? 1 : 0);
                };
                entries.put(slot, seat);
                String headKey = seat.role() != VehicleModels.Seat.PILOT ? "rebel-gunner"
                        : live.record.type.equals("tiefighter") ? "tie-pilot"
                        : live.record.type.equals("speederbike") ? "speeder-pilot" : "rebel-pilot";
                var item = seat.occupant() == null ? emptySeatHeads.get(headKey).clone() : new ItemStack(Material.PLAYER_HEAD);
                var meta = item.getItemMeta();
                if (meta instanceof org.bukkit.inventory.meta.SkullMeta skull && seat.occupant() != null)
                    skull.setPlayerProfile(seat.occupant().getPlayerProfile());
                var role = seat.occupant() == null && seat.role() != VehicleModels.Seat.PASSENGER
                        ? net.kyori.adventure.text.Component.text(emptySeatTitles.get(headKey), net.kyori.adventure.text.format.NamedTextColor.YELLOW)
                        : MiniMessage.miniMessage().deserialize(messages.getString(seat.role().name().toLowerCase(Locale.ROOT)));
                if (cabinLayout && passenger >= 0) role = role.append(net.kyori.adventure.text.Component.text(" " + (passenger + 1)));
                meta.displayName(MiniMessage.miniMessage().deserialize(
                        messages.getString(seat.occupant() == null ? "seat-open" : "seat-occupied"),
                        Placeholder.component("role", role),
                        Placeholder.unparsed("player", seat.occupant() == null ? "" : seat.occupant().getName())));
                item.setItemMeta(meta);
                inventory.setItem(slot, item);
            }
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }

    private final class Skins implements InventoryHolder {
        private static final int FACTORY_SLOT = 11;
        private static final List<Integer> ALTERNATE_SLOTS = List.of(15, 13);
        private static final int BACK_SLOT = 22;
        final Live live;
        final Map<Integer, VehicleSkin> options = new HashMap<>();
        final Inventory inventory;

        Skins(Live live) {
            this.live = live;
            options.put(FACTORY_SLOT, VehicleSkin.FACTORY);
            var alternates = VehicleSkin.alternates(live.record.type);
            for (int i = 0; i < alternates.size(); i++) options.put(ALTERNATE_SLOTS.get(i), alternates.get(i));
            inventory = Bukkit.createInventory(this, 27, skinText("title"));
            MenuItems.fill(inventory);
            inventory.setItem(BACK_SLOT, skinButton(Material.ARROW, skinText("back")));
            refresh();
        }

        void refresh() {
            options.forEach((slot, skin) -> inventory.setItem(slot, option(skin)));
        }

        private ItemStack option(VehicleSkin skin) {
            var item = skinButton(Material.PAPER, skinText(skin.id()),
                    skinText(live.record.skin == skin ? "equipped" : "equip"));
            item.editMeta(meta -> meta.setItemModel(previewModel(live.record.type, skin)));
            return item;
        }

        void click(Player player, int slot) {
            if (slot == BACK_SLOT) {
                switchMenu(player, inventory, () -> {
                    if (mayChangeSkin(player, live)) player.openInventory(new Seats(live.record.id, player).getInventory());
                    else {
                        player.closeInventory();
                        message(player, "skins.denied");
                    }
                });
                return;
            }
            var skin = options.get(slot);
            if (skin != null && changeSkin(player, live, skin)) refresh();
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }

    @EventHandler
    public void click(InventoryClickEvent e) {
        var holder = e.getView().getTopInventory().getHolder();
        if (holder instanceof Skins skins) {
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player player && e.getClick() == ClickType.LEFT)
                skins.click(player, e.getRawSlot());
            return;
        }
        if (!(holder instanceof Seats seats)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        // Re-read occupancy so a stale menu cannot board a different or already occupied seat.
        seats.refresh();
        if (e.getRawSlot() == seats.vehicleSlot && e.getClick() == ClickType.LEFT) {
            var live = active.get(seats.id);
            if (mayChangeSkin(p, live)) switchMenu(p, seats.inventory, () -> {
                if (mayChangeSkin(p, live)) p.openInventory(new Skins(live).getInventory());
            });
            return;
        }
        if (e.getRawSlot() == seats.navigationSlot && e.isLeftClick()) {
            var live = active.get(seats.id);
            if (live != null && navigation.supports(live.record.type)) navigation.open(p, live);
            return;
        }
        var seat = seats.entries.get(e.getRawSlot());
        if (seat == null) return;
        if (seat.occupant() != null) { message(p, "occupied"); return; }
        if (mount(p, seats.id, seat.role(), seat.id())) p.closeInventory();
        seats.refresh();
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        var holder = e.getView().getTopInventory().getHolder();
        if (holder instanceof Seats || holder instanceof Skins) e.setCancelled(true);
    }

    @Override
    public void close() {
        items.categoryPresentation("vehicles", null);
        navigation.close();
        if (hudPackets != null) hudPackets.close();
        closed = true;
        task.cancel();
        restoreTask.cancel();
        menuTask.cancel();
        for (Live live : active.values()) {
            live.record.location = live.entity.getLocation();
            live.record.health = live.entity.getHealth();
        }
        try {
            save();
        } finally {
            for (Live live : List.copyOf(active.values())) remove(live);
            refreshTickets();
            models.close();
            HandlerList.unregisterAll(this);
        }
    }
}
