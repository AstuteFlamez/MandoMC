package net.mandomc.gameplay.vehicles;

import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.ui.MenuItems;
import net.mandomc.gameplay.vehicles.VehicleService.Live;
import net.mandomc.gameplay.vehicles.VehicleService.Record;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.*;

/** A jump holds its origin checkpoint until the destination, with its fuel charge, is durably committed. */
public final class Hyperspace implements Listener, AutoCloseable {
    private static final int LIFT_TICKS = 24, DEPARTURE = 84, LANDING = 90, LOAD_TIMEOUT = 900;
    private static final int STRETCH = 20, CRUISE = 32, REVEAL = 14, HANDOFF = 16;
    private static final TextColor BLUE = TextColor.color(0x66bbff);
    private final JavaPlugin plugin;
    private final VehicleService vehicles;
    private final ConfigurationSection config;
    private final Map<String, Integer> fares = new HashMap<>();
    private final Map<UUID, Flight> flights = new HashMap<>();
    private final Map<UUID, Flight> passengers = new HashMap<>();
    private final NamespacedKey recovery;
    private boolean cameraChange;

    Hyperspace(JavaPlugin plugin, VehicleService vehicles, ConfigurationSection config) {
        this.plugin = plugin;
        this.vehicles = vehicles;
        this.config = config;
        for (String type : List.of("xwing", "uwing")) {
            int cost = config.getInt("jump-costs." + type, config.getInt("jump-cost"));
            if (cost < 1 || cost > config.getInt("ship-capacity"))
                throw new IllegalArgumentException("Invalid jump cost for " + type);
            fares.put(type, cost);
        }
        recovery = new NamespacedKey(plugin, "hyperspace_seat");
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public Location cantina() { return configured("cantina"); }

    private Location configured(String path) {
        var c = Objects.requireNonNull(config.getConfigurationSection(path), path);
        var worldKey = NamespacedKey.fromString(c.getString("world", ""));
        var world = worldKey == null ? null : Bukkit.getWorld(worldKey);
        if (world == null) throw new IllegalStateException("World unavailable for " + path);
        var point = new Location(world, c.getDouble("x"), c.getDouble("y"), c.getDouble("z"), (float)c.getDouble("yaw"), 0);
        point.checkFinite();
        return point;
    }

    public boolean portWorld(World world) {
        return List.of("tatooine","mandalore").stream().anyMatch(k ->
                world.getKey().toString().equals(config.getString("ports." + k + ".world")));
    }

    private Location destination(Player pilot, String id) {
        if (!id.equals("clan")) return configured("ports." + id);
        var clans = Bukkit.getServicesManager().load(ClanService.class);
        var at = clans == null ? null : clans.landing(pilot);
        return at != null && portWorld(at.getWorld()) ? at : null;
    }

    boolean supports(String type) { return fares.containsKey(type); }

    boolean busy(UUID id) { return flights.containsKey(id); }

    Component fuelLine(int units, int capacity) {
        return Component.text(units + "/" + capacity + " ⛽", BLUE).decoration(TextDecoration.ITALIC, false);
    }

    Component hud(int health, int maxHealth, int units, int capacity, double speed) {
        var bar = Component.text(" | ", NamedTextColor.GRAY);
        return Component.text(health + "/" + maxHealth + " ♥", NamedTextColor.RED).append(bar)
                .append(fuelLine(units, capacity)).append(bar)
                .append(Component.text(String.format(Locale.ROOT, "%.1f bps", speed), NamedTextColor.GREEN));
    }

    static ItemStack button(Material type, String title, String... lines) {
        var item = new ItemStack(type);
        item.editMeta(meta -> {
            meta.displayName(Component.text(title, NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false));
            meta.lore(Arrays.stream(lines).map(s -> Component.text(s, NamedTextColor.GRAY)
                    .decoration(TextDecoration.ITALIC, false)).toList());
        });
        return item;
    }

    ItemStack fuelItem(Record r) {
        var details = new ArrayList<String>();
        details.add(r.fuel.units() + "/" + vehicles.capacity(r) + " ⛽");
        details.add("");
        details.addAll(vehicles.stats(r.type));
        var item = button(Material.ECHO_SHARD, "Rhydonium tank", details.toArray(String[]::new));
        item.editMeta(meta -> meta.setItemModel(NamespacedKey.fromString("mandomc:legacy/rhydonium_canister")));
        return item;
    }

    private static final class MapMenu implements InventoryHolder {
        final UUID ship;
        final Map<Integer,String> routes = new HashMap<>();
        final Inventory inventory = Bukkit.createInventory(this, 54, Component.text("Hyperspace"));

        MapMenu(UUID ship) { this.ship = ship; }
        @Override public Inventory getInventory() { return inventory; }
    }

    void open(Player p, Live live) {
        if (vehicles.piloted(p) != live || live.record().tutorial || !supports(live.record().type) || busy(live.record().id)) {
            p.sendMessage("Only the seated pilot can open hyperspace navigation."); return;
        }
        int fare = fares.get(live.record().type);
        var menu = new MapMenu(live.record().id);
        var inv = menu.getInventory();
        for (String id : List.of("tatooine","mandalore","clan")) {
            // Match the recovered galaxy chart. Clan Home occupies the former homeworld slot.
            int slot = switch (id) { case "tatooine" -> 43; case "mandalore" -> 32; default -> 28; };
            var at = destination(p, id);
            if (at == null) continue;
            boolean local = !id.equals("clan") && at.getWorld().equals(p.getWorld());
            int remaining = live.record().fuel.units() - fare;
            String name = id.equals("clan") ? "Clan Home" : config.getString("ports." + id + ".name", id);
            var item = button(id.equals("clan") ? Material.LODESTONE : Material.STICK, name,
                    local ? "Current planet" : "Ship tank: " + fare + " rhydonium per jump",
                    local ? "Fly locally to this landing zone." : remaining < 0 ? "Need " + (-remaining) + " more rhydonium."
                            : "On arrival: " + remaining + " ⛽  •  Click to jump");
            if (!id.equals("clan")) item.editMeta(meta -> meta.setItemModel(NamespacedKey.fromString("mandomc:planets/" + id)));
            inv.setItem(slot, item);
            if (!local) menu.routes.put(slot, id);
        }
        inv.setItem(22, fuelItem(live.record()));
        MenuItems.fill(inv);
        p.openInventory(inv);
    }

    @EventHandler public void click(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof MapMenu m)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClick() != ClickType.LEFT) return;
        String route = m.routes.get(e.getRawSlot());
        if (route == null) return;
        var live = vehicles.active(m.ship);
        if (live == null || vehicles.piloted(p) != live) return;
        p.closeInventory();
        launch(p, live, route);
    }

    @EventHandler public void drag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof MapMenu) e.setCancelled(true);
    }

    private static Vector forward(Location l) {
        double yaw = Math.toRadians(l.getYaw());
        return new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    private static Location approach(Location pad) {
        return pad.clone().subtract(forward(pad).multiply(36)).add(0,22,0);
    }

    /** Check sky, animated wing clearance and approach; the center must have a dry, supporting surface. */
    public static boolean clear(Location pad) {
        var world = pad.getWorld();
        if (!world.getWorldBorder().isInside(pad) || pad.getY() + 38 >= world.getMaxHeight()) return false;
        var support = pad.clone().subtract(0,.1,0).getBlock();
        if (!support.getType().isSolid() || support.isLiquid() || !pad.getBlock().isPassable()) return false;
        var forward = forward(pad);
        // Sample every column across both the landing footprint and the segment swept by the ship.
        for (int x = -64; x <= 64; x++) for (int z = -64; z <= 64; z++) {
            double along = -(x * forward.getX() + z * forward.getZ());
            double side = Math.abs(x * forward.getZ() - z * forward.getX());
            if (side > 26 || along < -26 || along > 62) continue;
            var column = pad.clone().add(x,0,z);
            if (!world.getWorldBorder().isInside(column)) return false;
            int top = world.getHighestBlockYAt(column, HeightMap.WORLD_SURFACE);
            double maxGround = pad.getY() - 1 + Math.max(0, along - 26) * 22 / 36;
            if (top > maxGround + .01) return false;
            if (Math.abs(x) <= 4 && Math.abs(z) <= 4 && (top < pad.getBlockY() - 2
                    || !world.getBlockAt(column.getBlockX(), top, column.getBlockZ()).getType().isSolid())) return false;
        }
        return true;
    }

    private boolean reserved(Location pad, UUID self) {
        return vehicles.occupiedPad(pad, self) || flights.values().stream().anyMatch(f ->
                !f.ship.id.equals(self) && pad.getWorld().equals(f.pad.getWorld()) && pad.distanceSquared(f.pad) < 53 * 53);
    }

    boolean launch(Player pilot, Live live, String route) {
        var r = live.record();
        if (vehicles.piloted(pilot) != live || r.tutorial || !supports(r.type) || busy(r.id)
                || !List.of("tatooine","mandalore","clan").contains(route)) return false;
        if (vehicles.combatLocked(live)) { pilot.sendMessage("Hyperspace is locked during combat."); return false; }
        int fare = fares.get(r.type);
        if (r.fuel.units() < fare) { pilot.sendMessage("Need " + (fare - r.fuel.units()) + " more rhydonium."); return false; }
        var pad = destination(pilot, route);
        if (pad == null || (!route.equals("clan") && pilot.getWorld().equals(pad.getWorld()))) return false;
        if (reserved(pad, r.id) || !clear(pad)) { pilot.sendMessage("The landing zone or its approach is obstructed."); return false; }
        var start = live.entity().getLocation();
        var flight = new Flight(r, pilot, route, start, pad, live.model().seats());
        flights.put(r.id, flight);
        try {
            vehicles.checkpoint(r, start, 0);
            cameraChange = true;
            try { flight.begin(live); } finally { cameraChange = false; }
            return true;
        } catch (RuntimeException error) {
            fail(flight, error); return false;
        }
    }

    private final class Flight {
        final Record ship;
        final Player pilot;
        final int fare;
        final String route;
        final Location origin, pad, entry;
        final List<VehicleModels.SeatStatus> seats;
        final double departureRise;
        final Map<UUID, java.util.concurrent.CompletableFuture<byte[]>> sceneReceipts = new HashMap<>();
        final NamespacedKey sceneKey = new NamespacedKey(plugin, "flight_scene/" + UUID.randomUUID());
        final Location pilotEye;
        ItemDisplay camera;
        HyperspaceTunnel tunnel;
        int tunnelClock, cruiseTicks;
        boolean viewingDestination;
        UUID disconnecting;
        int age, wait, arrival;
        boolean transferred, landing, committed;

        Flight(Record ship, Player pilot, String route, Location origin, Location pad, List<VehicleModels.SeatStatus> seats) {
            this.ship = ship; this.pilot = pilot; this.route = route; this.origin = origin; this.pad = pad;
            this.entry = approach(pad);
            this.pilotEye = pilot.getEyeLocation();
            this.fare = fares.get(ship.type);
            this.departureRise = Math.clamp(origin.getWorld().getMaxHeight() - origin.getY() - 10, 0, 18);
            this.seats = seats.stream().filter(s -> s.occupant() != null).toList();
        }

        Location view(Location at, double pullback) {
            var heading = forward(at);
            var side = new Vector(heading.getZ(), 0, -heading.getX());
            var cam = at.clone().subtract(heading.multiply(14 + 11 * pullback))
                    .add(side.multiply(13 + 7 * pullback)).add(0, 8 + 7 * pullback, 0);
            cam.setDirection(at.toVector().add(new Vector(0,2,0)).subtract(cam.toVector()));
            return cam;
        }
        ItemDisplay camera(Location l) {
            return l.getWorld().spawn(l, ItemDisplay.class, e -> {
                e.setGravity(false); e.setPersistent(false); e.setInvulnerable(true);
                e.setTeleportDuration(2);
            });
        }

        double ease(double t) {
            t = Math.clamp(t, 0, 1);
            return t * t * t * (10 + t * (-15 + 6 * t));
        }

        Location blend(Location start, Location end, double t) {
            var point = start.clone().add(end.toVector().subtract(start.toVector()).multiply(t));
            point.setYaw(start.getYaw() + (float)(Location.normalizeYaw(end.getYaw() - start.getYaw()) * t));
            point.setPitch(start.getPitch() + (float)((end.getPitch() - start.getPitch()) * t));
            return point;
        }

        void openTunnel(double strength) {
            var viewers = seats.stream().map(VehicleModels.SeatStatus::occupant).toList();
            tunnel = new HyperspaceTunnel(plugin, camera.getLocation(), viewers,
                    ship.id.getLeastSignificantBits(), tunnelClock, strength);
        }

        void tunnelFrame(double strength) {
            if (++tunnelClock % 2 == 0) tunnel.frame(tunnelClock, strength, false);
        }

        void closeTunnel() {
            if (tunnel != null) { tunnel.close(); tunnel = null; }
        }

        void freeze() {
            var e = vehicles.active(ship.id).entity();
            e.setGravity(false); e.setAI(false); e.setVelocity(new Vector());
        }
        void begin(Live live) {
            camera = camera(pilotEye);
            for (var seat : seats) {
                Player p = seat.occupant();
                if (p.getGameMode() == GameMode.SPECTATOR || passengers.containsKey(p.getUniqueId()))
                    throw new IllegalStateException("A rider is already spectating");
                p.getPersistentDataContainer().set(recovery, PersistentDataType.STRING,
                        p.getGameMode().name() + "," + ship.id + "," + seat.role() + "," + seat.id());
                p.saveData();
                passengers.put(p.getUniqueId(),this);
                live.model().eject(p);
                p.setGameMode(GameMode.SPECTATOR);
                p.setSpectatorTarget(camera);
                p.playSound(origin, Sound.BLOCK_BEACON_ACTIVATE, .7f, .7f);
            }
            freeze();
            live.model().cinematicPose(VehicleModels.Pose.LANDED, true);
        }
        void step() {
            if (!transferred) {
                ++age;
                double lift = Math.min(1, age / (double)LIFT_TICKS);
                double sweep = Math.max(0, (age - LIFT_TICKS) / (double)(DEPARTURE - LIFT_TICKS));
                double clearance = Math.min(6, departureRise);
                // Vertical lift blends continuously into a forward arc. Its tangent is vertical at clearance.
                double climb = departureRise - clearance;
                double endSlope = climb * LIFT_TICKS / (DEPARTURE - LIFT_TICKS);
                double height = clearance * lift * lift * (3 - 2 * lift)
                        + endSlope * lift * lift * (lift - 1) + climb * sweep;
                Location at = origin.clone().add(forward(origin).multiply(36 * sweep * sweep)).add(0, height, 0);
                if (age == LIFT_TICKS) vehicles.active(ship.id).model().cinematicPose(VehicleModels.Pose.FLYING, false);
                if (!at.getWorld().getWorldBorder().isInside(at) || at.getWorld().hasCollisionsIn(
                        vehicles.active(ship.id).entity().getBoundingBox().shift(
                        at.toVector().subtract(vehicles.active(ship.id).entity().getLocation().toVector()))))
                    throw new IllegalStateException("Departure path obstructed");
                vehicles.moveScene(ship, at);
                if (age <= DEPARTURE - STRETCH) {
                    var shot = view(at, ease(lift));
                    moveCamera(blend(pilotEye, shot, ease(age / 28.0)));
                }
                if (age == DEPARTURE - STRETCH) {
                    openTunnel(0);
                    for (var seat : seats) seat.occupant().playSound(seat.occupant(), Sound.BLOCK_BEACON_POWER_SELECT, .75f, .6f);
                }
                if (tunnel != null) tunnelFrame(ease((age - DEPARTURE + STRETCH) / (double)STRETCH));
                if (age == DEPARTURE) transfer();
            } else if (!landing) {
                if (!viewingDestination) {
                    if (++wait > LOAD_TIMEOUT) throw new IllegalStateException("Destination scene acknowledgement timed out");
                    boolean ready = true;
                    for (var seat : seats) ready &= sceneReady(seat.occupant());
                    if (!ready) { tunnelFrame(1); return; }
                    validatePad();
                    cameraChange = true;
                    try {
                        for (var seat : seats) seat.occupant().setSpectatorTarget(camera);
                    } finally { cameraChange = false; }
                    viewingDestination = true;
                }
                cruiseTicks++;
                tunnelFrame(1 - ease((cruiseTicks - CRUISE) / (double)REVEAL));
                if (cruiseTicks < CRUISE + REVEAL) return;
                closeTunnel();
                landing = true;
                vehicles.active(ship.id).model().cinematicPose(VehicleModels.Pose.LANDED, false);
                pad.getWorld().playSound(entry, Sound.ENTITY_ENDERMAN_TELEPORT, 1.1f,.8f);
            } else {
                ++arrival;
                double remaining = 1 - ease(arrival / (double)LANDING);
                // Shed forward speed first, flare above the pad, then settle vertically onto the gear.
                var at = pad.clone().subtract(forward(pad).multiply(36 * remaining * remaining)).add(0,22 * remaining,0);
                if (arrival <= LANDING) vehicles.moveScene(ship, at);
                var shot = view(at, ease(remaining * 2));
                if (arrival >= LANDING - 8) {
                    var cockpit = seatLocation(vehicles.active(ship.id), VehicleModels.Seat.PILOT, "mount");
                    cockpit.add(0, pilot.getEyeHeight(), 0);
                    shot = blend(shot, cockpit, ease((arrival - LANDING + 8.0) / (HANDOFF + 8)));
                }
                moveCamera(shot);
                if (arrival == LANDING + HANDOFF) {
                    validatePad();
                    vehicles.checkpoint(ship, pad, fare);
                    committed = true;
                    finish(this);
                }
            }
        }

        boolean sceneReady(Player viewer) {
            if (!viewer.isOnline() || viewer.getWorld() != pad.getWorld()) return false;
            if (!viewer.isChunkSent(camera.getChunk()) || !viewer.isChunkSent(entry.getChunk())
                    || !camera.isTrackedBy(viewer) || !tunnel.trackedBy(viewer)) return false;
            // The vanilla client processes this request on its game thread after the queued world, chunk and
            // camera-spawn packets. No cookie is stored. Paper's death/respawn event can skip ordinary teleports.
            var reply = sceneReceipts.computeIfAbsent(viewer.getUniqueId(), ignored -> viewer.retrieveCookie(sceneKey));
            if (reply.isCompletedExceptionally()) throw new IllegalStateException("Destination viewer disconnected");
            return reply.isDone();
        }

        void moveCamera(Location shot) {
            // Match the client interpolation interval instead of restarting it every server tick.
            if ((age + arrival) % 2 == 0 && !camera.teleport(shot))
                throw new IllegalStateException("Camera movement cancelled");
        }
        void validatePad() {
            var current = destination(pilot, route);
            if (current == null || current.getWorld()!=pad.getWorld() || current.distanceSquared(pad)>.01
                    || reserved(pad, ship.id) || !clear(pad)) throw new IllegalStateException("Landing zone changed");
        }
        void transfer() {
            validatePad();
            transferred = true;
            cameraChange = true;
            try {
                for (var seat : seats) {
                    var p = seat.occupant();
                    p.playSound(p,Sound.ENTITY_ENDERMAN_TELEPORT,1,.65f);
                    p.setSpectatorTarget(null);
                }
                closeTunnel();
                camera.remove(); camera = null;
                vehicles.moveScene(ship, entry); freeze();
                vehicles.active(ship.id).model().cinematicPose(VehicleModels.Pose.FLYING, true);
                var view = view(entry,1);
                camera = camera(view);
                for (var seat : seats) {
                    Player p = seat.occupant();
                    if (!p.teleport(view.clone().subtract(0, p.getEyeHeight(), 0))) throw new IllegalStateException("Rider transfer cancelled");
                    // Keep the player self-spectating until their client can resolve the destination camera.
                }
                openTunnel(1);
            } finally { cameraChange = false; }
        }
    }

    void tick() {
        for (Flight f : List.copyOf(flights.values())) {
            try { f.step(); } catch (RuntimeException error) { fail(f,error); }
        }
    }

    private void fail(Flight f, RuntimeException error) {
        plugin.getLogger().warning("Hyperspace " + f.ship.id + ": " + error.getMessage());
        for (var seat : f.seats) seat.occupant().sendMessage(f.committed ? "Arrived." : "Jump interrupted. Fuel retained.");
        finish(f);
    }

    private void finish(Flight f) {
        flights.remove(f.ship.id);
        cameraChange = true;
        try {
            if (!f.committed) vehicles.moveScene(f.ship, f.origin);
            f.ship.lastSample = null;
            f.ship.sampledDistance = f.ship.speed = 0;
        } finally {
            try {
                f.closeTunnel();
                var live = vehicles.active(f.ship.id);
                if (live != null) { live.entity().setAI(true); live.entity().setGravity(true); }
                for (var seat : f.seats) {
                    var p = seat.occupant();
                    passengers.remove(p.getUniqueId());
                    if (p.isOnline() && !p.getUniqueId().equals(f.disconnecting)) {
                        try { restore(p); }
                        catch (RuntimeException error) {
                            plugin.getLogger().log(java.util.logging.Level.SEVERE,"Recovering hyperspace rider " + p.getUniqueId(),error);
                            Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) restore(p); });
                        }
                    }
                }
            } finally {
                if (f.camera != null) f.camera.remove();
                cameraChange = false;
            }
        }
    }

    private Location seatLocation(Live live, VehicleModels.Seat role, String id) {
        var base = live.entity().getLocation();
        var seat = live.model().muzzle(role == VehicleModels.Seat.PILOT ? "mount" : id);
        if (seat == null || seat.getWorld() != base.getWorld()) return base.clone().add(0, 1, 0);
        seat.setYaw(base.getYaw());
        seat.setPitch(0);
        return seat;
    }

    private void restore(Player p) {
        var data = p.getPersistentDataContainer();
        var raw = data.get(recovery, PersistentDataType.STRING);
        if (raw == null) return;
        var parts = raw.split(",",4);
        var live = vehicles.active(UUID.fromString(parts[1]));
        if (p.getGameMode() == GameMode.SPECTATOR) p.setSpectatorTarget(null);
        var role = VehicleModels.Seat.valueOf(parts[2]);
        Location at = live == null ? cantina() : seatLocation(live, role, parts[3]);
        boolean positioned = p.teleport(at);
        p.setGameMode(GameMode.valueOf(parts[0]));
        p.setFallDistance(0);
        if (!positioned) {
            p.clearTitle();
            p.sendMessage("Ship recovery is pending. Rejoin to return to your vehicle.");
            return;
        }
        if (live != null && !p.isDead()) live.model().restoreSeat(p, role, parts[3]);
        p.clearTitle();
        data.remove(recovery); p.saveData();
    }

    @EventHandler(ignoreCancelled = true) public void holdArrival(PlayerMoveEvent e) {
        var flight = passengers.get(e.getPlayer().getUniqueId());
        if (flight != null && flight.transferred && !flight.viewingDestination && !cameraChange
                && (e.hasChangedPosition() || e.hasChangedOrientation())
                && !(e instanceof PlayerTeleportEvent)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true) public void release(PlayerStopSpectatingEntityEvent e) {
        if (!cameraChange && passengers.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true) public void teleport(PlayerTeleportEvent e) {
        if (!cameraChange && passengers.containsKey(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void command(PlayerCommandPreprocessEvent e) {
        if (passengers.containsKey(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("Navigation controls return at touchdown.");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST) public void quit(PlayerQuitEvent e) {
        var f = passengers.get(e.getPlayer().getUniqueId());
        if (f != null) {
            f.disconnecting = e.getPlayer().getUniqueId();
            fail(f,new IllegalStateException("Rider disconnected"));
        }
    }
    @EventHandler public void join(PlayerJoinEvent e) {
        var p = e.getPlayer();
        if (p.getPersistentDataContainer().has(recovery))
            Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) restore(p); }, 22);
    }
    @Override public void close() {
        for (var f : List.copyOf(flights.values())) finish(f);
        HandlerList.unregisterAll(this);
    }
}
