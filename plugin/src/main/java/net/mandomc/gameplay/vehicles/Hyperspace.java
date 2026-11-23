package net.mandomc.gameplay.vehicles;

import static net.mandomc.gameplay.vehicles.FlightPath.*;
import com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent;
import com.destroystokyo.paper.event.player.PlayerStopSpectatingEntityEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.integrations.paper.FlightPackets;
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
    private static final int LOAD_TIMEOUT = 900;
    private static final TextColor BLUE = TextColor.color(0x66bbff);
    private final JavaPlugin plugin;
    private final VehicleService vehicles;
    private final ConfigurationSection config;
    private final Map<String, Integer> fares = new HashMap<>();
    private final Map<UUID, Flight> flights = new HashMap<>();
    private final Map<UUID, Flight> passengers = new HashMap<>();
    private final NamespacedKey recovery;
    private final FlightPackets packets;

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
        packets = Bukkit.getPluginManager().isPluginEnabled("packetevents") ? new FlightPackets() : null;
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

    /** Raise the entire orbital backdrop above every terrain column it encloses, without loading chunks on the tick thread. */
    private static double desertLift(Location anchor) {
        var world = anchor.getWorld();
        var center = anchor.clone().add(forward(anchor).multiply(DESERT_SKY_CENTER));
        // A rotated 88-block cube spans at most 125 blocks on either horizontal axis.
        int minX = center.getBlockX()-65, maxX = center.getBlockX()+65;
        int minZ = center.getBlockZ()-65, maxZ = center.getBlockZ()+65;
        int high = world.getMinHeight();
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
            if (!world.isChunkLoaded(cx,cz)) return Math.max(0, world.getMaxHeight()+64-anchor.getY());
            for (int x = Math.max(minX,cx*16); x <= Math.min(maxX,cx*16+15); x++)
                for (int z = Math.max(minZ,cz*16); z <= Math.min(maxZ,cz*16+15); z++)
                    high = Math.max(high,world.getHighestBlockYAt(x,z,HeightMap.WORLD_SURFACE));
        }
        // The cube center is 12 blocks below the anchor and its floor is another 44 below that.
        return Math.max(0, high+64-anchor.getY());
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
            flight.adjusting = true;
            try { flight.begin(live); } finally { flight.adjusting = false; }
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
        final Location origin, pad, entry, orbit, departure;
        final List<VehicleModels.SeatStatus> seats;
        final double departureRise, approachHeight;
        final int landingTicks;
        int departureCameraTick;
        final boolean desert;
        int revealStart = -1;
        final Map<UUID, java.util.concurrent.CompletableFuture<byte[]>> sceneReceipts = new HashMap<>();
        final NamespacedKey sceneKey = new NamespacedKey(plugin, "flight_scene/" + UUID.randomUUID());
        final Map<UUID, RiderCamera> cameras = new LinkedHashMap<>();
        HyperspaceTunnel tunnel;
        int age, wait, arrival, cruiseTicks;
        boolean viewingDestination, transferred, landing, committed, adjusting;
        UUID disconnecting;

        final class RiderCamera {
            final Player rider;
            final Location initial;
            final double side, height, along;
            ItemDisplay camera;
            boolean attached, preciseCamera;
            int attachedAt;
            long savedTime;
            boolean relativeTime, orbitalNight;

            void darkenSky() {
                savedTime = rider.getPlayerTimeOffset();
                relativeTime = rider.isPlayerTimeRelative();
                orbitalNight = true;
                rider.setPlayerTime(18000, false);
            }

            void restoreSky() {
                if (orbitalNight) {
                    rider.setPlayerTime(savedTime, relativeTime);
                    orbitalNight = false;
                }
            }

            RiderCamera(Player rider) {
                this.rider = rider;
                initial = rider.getEyeLocation();
                var offset = initial.toVector().subtract(origin.toVector());
                var heading = forward(origin);
                side = offset.getX() * heading.getZ() - offset.getZ() * heading.getX();
                along = offset.dot(heading);
                height = offset.getY();
            }

            Location seatEye(Location shipAt) {
                var h = forward(shipAt);
                return shipAt.clone().add(h.getX()*along + h.getZ()*side, height, h.getZ()*along - h.getX()*side);
            }

            void spawn(Location eye) {
                camera = eye.getWorld().spawn(eye, ItemDisplay.class, e -> {
                    e.setPersistent(false);
                    e.setGravity(false);
                    e.setInvulnerable(true);
                    e.setVisibleByDefault(false);
                    e.setTeleportDuration(CAMERA_BLEND);
                });
                preciseCamera = packets != null && packets.trackCamera(rider, camera.getEntityId());
                rider.showEntity(plugin, camera);
            }

            void move(Location eye) {
                if (!camera.teleport(eye)) throw new IllegalStateException("Camera movement cancelled");
                if (preciseCamera) packets.moveCamera(rider, camera.getEntityId(), eye);
            }

            void remove() {
                if (camera == null) return;
                if (preciseCamera) packets.releaseCamera(rider, camera.getEntityId());
                camera.remove();
                camera = null;
            }
        }

        Flight(Record ship, Player pilot, String route, Location origin, Location pad, List<VehicleModels.SeatStatus> seats) {
            this.ship = ship; this.pilot = pilot; this.route = route; this.origin = origin; this.pad = pad;
            desert = pad.getWorld().getKey().toString().equals(config.getString("ports.tatooine.world"));
            var lowEntry = approach(pad);
            var start = lowEntry.clone().subtract(forward(pad).multiply(desert ? DESERT_PASS : 32)).add(0,32,0);
            double lift = desert ? desertLift(start) : 0;
            entry = lowEntry.add(0,lift,0);
            orbit = start.add(0,lift,0);
            approachHeight = entry.getY()-pad.getY();
            // Bound descent speed even if an unloaded or built-up landing area needs a high orbital set.
            landingTicks = Math.max(LANDING,(int)Math.ceil(1.875*approachHeight/3));
            this.fare = fares.get(ship.type);
            this.departureRise = Math.clamp(origin.getWorld().getMaxHeight() - origin.getY() - 10, 0, 48);
            this.departure = departureAt(TAKEOFF);
            this.seats = seats.stream().filter(s -> s.occupant() != null).toList();
            for (var seat : this.seats) cameras.put(seat.occupant().getUniqueId(), new RiderCamera(seat.occupant()));
        }

        Location departureAt(int tick) {
            return origin.clone().add(forward(origin).multiply(36 * ramp(tick, LIFT, TAKEOFF-LIFT)))
                    .add(0, takeoffHeight(tick, departureRise), 0);
        }

        Location view(Location at, double pullback) {
            var h = forward(at);
            var camera = at.clone().add(h.getZ()*(13+7*pullback), 8+7*pullback, -h.getX()*(13+7*pullback))
                    .subtract(h.multiply(14 + 11 * pullback));
            camera.setDirection(at.toVector().add(new Vector(0,2,0)).subtract(camera.toVector()));
            return camera;
        }

        Location aft(Location at) {
            var h = forward(at);
            var camera = at.clone().subtract(h.clone().multiply(CHASE_DISTANCE)).add(5*h.getZ(), 6, -5*h.getX());
            camera.setDirection(at.toVector().add(h.multiply(8)).add(new Vector(0,2.3,0)).subtract(camera.toVector()));
            return camera;
        }

        Location blend(Location start, Location end, double t) {
            var point = start.clone().add(end.toVector().subtract(start.toVector()).multiply(t));
            point.setYaw(start.getYaw() + (float)(Location.normalizeYaw(end.getYaw() - start.getYaw()) * t));
            point.setPitch(start.getPitch() + (float)((end.getPitch() - start.getPitch()) * t));
            return point;
        }

        void openTunnel(Location anchor, boolean arrives) {
            String planetId = pad.getWorld().getKey().toString().equals(config.getString("ports.tatooine.world"))
                    ? "tatooine" : "mandalore";
            tunnel = new HyperspaceTunnel(plugin, anchor, seats.stream().map(VehicleModels.SeatStatus::occupant).toList(),
                    planetId, arrives, age, arrives ? 1 : 0, arrives ? 1 : 0);
        }

        void closeTunnel() {
            if (tunnel != null) { tunnel.close(); tunnel = null; }
        }

        void freeze(float heading) {
            var live = vehicles.active(ship.id);
            live.model().beginCinematic(heading);
            var e = live.entity();
            e.setGravity(false); e.setAI(false); e.setVelocity(new Vector());
        }

        void begin(Live live) {
            for (var seat : seats) {
                Player p = seat.occupant();
                if (p.getGameMode() == GameMode.SPECTATOR || passengers.containsKey(p.getUniqueId()))
                    throw new IllegalStateException("A rider is already spectating");
            }
            for (var seat : seats) {
                Player p = seat.occupant();
                var lens = cameras.get(p.getUniqueId());
                lens.spawn(lens.initial);
                p.getPersistentDataContainer().set(recovery, PersistentDataType.STRING,
                        p.getGameMode().name() + "," + ship.id + "," + seat.role() + "," + seat.id());
                p.saveData();
                passengers.put(p.getUniqueId(),this);
                live.model().eject(p);
            }
            freeze(origin.getYaw());
            live.model().cinematicPose(VehicleModels.Pose.LANDED, true);
            // Give the client a full tick to discard the former seats before spectator mode can draw them.
            departureCameraTick = Bukkit.getCurrentTick() + 2;
        }

        void step() {
            if (!transferred) departureStep();
            else if (landing) landingStep();
            else if (viewingDestination || destinationReady()) orbitStep();
        }

        void departureStep() {
            if (age == 0) {
                if (Bukkit.getCurrentTick() - departureCameraTick < 0) return;
                adjusting = true;
                try {
                    for (var lens : cameras.values()) {
                        var p = lens.rider;
                        p.setGameMode(GameMode.SPECTATOR);
                        p.setSpectatorTarget(lens.camera);
                        p.playSound(p, Sound.BLOCK_BEACON_ACTIVATE, .7f, .7f);
                    }
                } finally { adjusting = false; }
            }
            ++age;
            if (age <= TAKEOFF) {
                var at = departureAt(age);
                var live = vehicles.active(ship.id);
                if (age == LIFT) live.model().cinematicPose(VehicleModels.Pose.FLYING, false);
                if (!at.getWorld().getWorldBorder().isInside(at) || at.getWorld().hasCollisionsIn(
                        live.entity().getBoundingBox().shift(at.toVector().subtract(live.entity().getLocation().toVector()))))
                    throw new IllegalStateException("Departure path obstructed");
                vehicles.moveScene(ship, at);
                int sample = Math.min(age + CAMERA_LEAD, TAKEOFF);
                var cameraAt = departureAt(sample);
                double outward = ramp(sample, 0, 42);
                double boom = outward * (1 - ramp(sample, 48, TAKEOFF-48));
                var chase = view(cameraAt, .35);
                for (var lens : cameras.values()) {
                    var eye = lens.seatEye(cameraAt);
                    eye.setYaw(lens.initial.getYaw() + (float)(Location.normalizeYaw(cameraAt.getYaw() - lens.initial.getYaw()) * outward));
                    eye.setPitch((float)(lens.initial.getPitch() * (1-outward)));
                    var shot = blend(eye, chase, boom);
                    shot.add(0, 42 * boom * Math.pow(1-boom, 2), 0);
                    lens.move(shot);
                }
            }
            if (age == TAKEOFF - 18) openTunnel(departure, false);
            if (tunnel != null) tunnel.frame(age, ramp(age,TAKEOFF-18,26), ramp(age,TAKEOFF+STARS,STRETCH),0,0,false);
            if (age == TAKEOFF+STARS) for (var seat : seats)
                seat.occupant().playSound(seat.occupant(), Sound.BLOCK_BEACON_POWER_SELECT, .8f, .65f);
            if (age == TRANSFER - 8) cameras.values().forEach(RiderCamera::darkenSky);
            if (age == TRANSFER) transfer();
        }

        boolean destinationReady() {
            if (++wait > LOAD_TIMEOUT) throw new IllegalStateException("Destination scene acknowledgement timed out");
            tunnel.frame(age + wait, 1, 1, 0, 0, false);
            boolean ready = true;
            adjusting = true;
            try {
                for (var lens : cameras.values()) {
                    if (!lens.attached && sceneReady(lens)) {
                        lens.rider.setSpectatorTarget(lens.camera);
                        lens.attached = true;
                        lens.attachedAt = wait;
                    }
                    // Let the client render the new target before dismissing its panorama.
                    boolean settled = lens.attached && wait - lens.attachedAt >= CAMERA_BLEND;
                    ready &= settled;
                    if (settled && packets != null) packets.reveal(lens.rider);
                    // A client or proxy may wait for the finish signal before reporting its chunks.
                    if (wait == 30 && packets != null) packets.reveal(lens.rider);
                }
            } finally { adjusting = false; }
            if (!ready) return false;
            validatePad();
            viewingDestination = true;
            return true;
        }

        void orbitStep() {
            ++cruiseTicks;
            int approachTick = cruiseTicks - PLANET;
            double advance = ramp(approachTick,0,APPROACH);
            if (revealStart < 0 && approachTick >= APPROACH-REVEAL) {
                // The aft camera is behind the whole ship. Give its client interpolation time to clear the disc too.
                double aftDepth = DESERT_PASS * ramp(approachTick-CAMERA_BLEND,0,APPROACH) - CHASE_DISTANCE;
                if (!desert || aftDepth > FlightPath.planetDistance(advance) + 2) {
                    revealStart = approachTick;
                    cameras.values().forEach(RiderCamera::restoreSky);
                }
            }
            double veil = revealStart < 0 ? 0 : ramp(approachTick,revealStart,REVEAL);
            tunnel.frame(age + wait + cruiseTicks, 1-veil, 1-ramp(cruiseTicks,CRUISE,BRAKE), advance, veil, false);
            if (approachTick <= 0) return;
            var at = blend(orbit, entry, advance);
            vehicles.moveScene(ship, at);
            int sample = Math.min(approachTick + CAMERA_LEAD, APPROACH);
            var cameraAt = blend(orbit, entry, ramp(sample, 0, APPROACH));
            double peel = ramp(sample,12,48);
            var chase = aft(cameraAt);
            for (var lens : cameras.values()) {
                var shot = blend(lens.seatEye(cameraAt),chase,peel);
                shot.add(0, 52 * peel * Math.pow(1-peel, 2), 0);
                lens.move(shot);
            }
            if (approachTick >= APPROACH) {
                closeTunnel();
                landing = true;
                vehicles.active(ship.id).model().cinematicPose(VehicleModels.Pose.LANDED, false);
                pad.getWorld().playSound(entry, Sound.ENTITY_ENDERMAN_TELEPORT, 1.1f, .8f);
            }
        }

        Location landingAt(double remaining) {
            return pad.clone().subtract(forward(pad).multiply(36*remaining*remaining)).add(0,approachHeight*remaining,0);
        }

        void landingStep() {
            ++arrival;
            if (arrival <= landingTicks) vehicles.moveScene(ship, landingAt(1-ramp(arrival,0,landingTicks)));
            int sample = arrival + CAMERA_LEAD;
            double remaining = 1-ramp(sample,0,landingTicks);
            var cameraAt = landingAt(remaining);
            var chase = blend(aft(cameraAt),view(cameraAt,ease(remaining*2)),ramp(sample,0,36));
            double intoSeat = ramp(sample,landingTicks-12,HANDOFF+12-CAMERA_BLEND);
            for (var lens : cameras.values()) lens.move(blend(chase,lens.seatEye(cameraAt),intoSeat));
            if (arrival == landingTicks+HANDOFF) {
                validatePad();
                vehicles.checkpoint(ship, pad, fare);
                committed = true;
                finish(this);
            }
        }

        boolean sceneReady(RiderCamera lens) {
            var viewer = lens.rider;
            if (!viewer.isOnline() || viewer.getWorld() != pad.getWorld()) return false;
            if (!viewer.isChunkSent(lens.camera.getChunk()) || !viewer.isChunkSent(orbit.getChunk())
                    || !lens.camera.isTrackedBy(viewer) || !tunnel.trackedBy(viewer)) return false;
            // The client processes the cookie on its game thread after the preceding chunk and spawn packets.
            var reply = sceneReceipts.computeIfAbsent(viewer.getUniqueId(), ignored -> viewer.retrieveCookie(sceneKey));
            if (reply.isCompletedExceptionally()) throw new IllegalStateException("Destination viewer disconnected");
            return reply.isDone();
        }

        void validatePad() {
            var current = destination(pilot, route);
            if (current == null || current.getWorld()!=pad.getWorld() || current.distanceSquared(pad)>.01
                    || reserved(pad, ship.id) || !clear(pad)) throw new IllegalStateException("Landing zone changed");
        }

        void transfer() {
            validatePad();
            transferred = true;
            adjusting = true;
            var departureSky = tunnel;
            tunnel = null;
            try {
                openTunnel(orbit, true);
                vehicles.moveScene(ship, orbit);
                freeze(orbit.getYaw());
                vehicles.active(ship.id).model().cinematicPose(VehicleModels.Pose.FLYING, true);
                for (var lens : cameras.values()) {
                    var eye = lens.seatEye(orbit);
                    lens.rider.playSound(lens.rider,Sound.ENTITY_ENDERMAN_TELEPORT,1,.65f);
                    lens.rider.setSpectatorTarget(null);
                    lens.remove();
                    lens.spawn(eye);
                    if (packets != null && origin.getWorld() != pad.getWorld()) packets.hold(lens.rider);
                    if (!lens.rider.teleport(eye.clone().subtract(0,lens.rider.getEyeHeight(),0)))
                        throw new IllegalStateException("Rider transfer cancelled");
                }
            } finally {
                departureSky.close();
                adjusting = false;
            }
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
        f.adjusting = true;
        try {
            if (!f.committed) vehicles.moveScene(f.ship, f.origin);
            f.ship.lastSample = null;
            f.ship.sampledDistance = f.ship.speed = 0;
        } finally {
            try {
                if (packets != null) for (var lens : f.cameras.values()) packets.reveal(lens.rider);
                f.closeTunnel();
                var live = vehicles.active(f.ship.id);
                if (live != null) {
                    live.model().endCinematic();
                    live.entity().setAI(true);
                    live.entity().setGravity(true);
                }
                for (var seat : f.seats) {
                    var p = seat.occupant();
                    if (!passengers.remove(p.getUniqueId(), f)) continue;
                    if (p.isOnline() && !p.getUniqueId().equals(f.disconnecting)) {
                        try { restore(p); }
                        catch (RuntimeException error) {
                            plugin.getLogger().log(java.util.logging.Level.SEVERE,"Recovering hyperspace rider " + p.getUniqueId(),error);
                            Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) restore(p); });
                        }
                    }
                }
            } finally {
                for (var lens : f.cameras.values()) { lens.restoreSky(); lens.remove(); }
                f.adjusting = false;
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
        if (flight != null && (flight.age == 0 || flight.transferred && !flight.cameras.get(e.getPlayer().getUniqueId()).attached) && !flight.adjusting
                && (e.hasChangedPosition() || e.hasChangedOrientation())
                && !(e instanceof PlayerTeleportEvent)) e.setCancelled(true);
    }

    private boolean locked(Player p) {
        var flight = passengers.get(p.getUniqueId());
        return flight != null && !flight.adjusting;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void release(PlayerStopSpectatingEntityEvent e) { if (locked(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void switchCamera(PlayerStartSpectatingEntityEvent e) { if (locked(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void changeMode(PlayerGameModeChangeEvent e) { if (locked(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent e) { if (locked(e.getPlayer())) e.setCancelled(true); }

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
        if (packets != null) packets.close();
        HandlerList.unregisterAll(this);
    }
}
