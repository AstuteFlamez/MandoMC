package net.mandomc.gameplay.trophies;

import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.mandomc.gameplay.blasters.HeatGauge;
import net.mandomc.gameplay.trophies.TrophyJournal.Entry;
import net.mandomc.gameplay.explosions.TemporaryExplosions;
import net.mandomc.gameplay.tutorial.TutorialInventory;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/** A gunner controls a placed cannon from the ground. The journal owns the item and both displays. */
public final class EWebCannons implements Listener, AutoCloseable {
    private static final double REACH = 3.5;
    private static final double MUZZLE_FORWARD = .972;
    private static final double MUZZLE_UP = .144;
    private static final double MUZZLE_DISTANCE = Math.hypot(MUZZLE_FORWARD, MUZZLE_UP);
    private record Gunner(Entry entry, ItemDisplay head) {}

    private final RancorTrophies trophies;
    private final EWebWeapon weapon;
    private final EWebIntegrity integrity;
    private final Map<UUID, Gunner> gunners = new HashMap<>();
    private final Map<UUID, UUID> occupants = new HashMap<>();
    private final HeatGauge heatGauge;
    private final Map<UUID, EWebHeat> heat = new HashMap<>();
    private final Map<UUID, Long> nextShot = new HashMap<>();
    private final Map<String, Component> messages = new HashMap<>();
    private final BukkitTask task;
    private long tick;

    public EWebCannons(JavaPlugin plugin, RancorTrophies trophies, EWebWeapon weapon, ConfigurationSection language,
            HeatGauge heatGauge, TemporaryExplosions explosions) {
        this.trophies = trophies;
        this.weapon = weapon;
        this.integrity = weapon.installIntegrity(plugin, trophies, explosions);
        this.heatGauge = heatGauge;
        for (var key : new String[] {"connected", "released", "occupied", "empty-hands", "unavailable"}) {
            var line = Objects.requireNonNull(language.getString(key), "Missing E-Web message " + key);
            messages.put(key, MiniMessage.miniMessage().deserialize(line));
        }
        trophies.cannons(this);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::update, 1, 1);
    }

    public EWebIntegrity integrity() { return integrity; }
    boolean occupied(UUID cannon) { return occupants.containsKey(cannon); }
    boolean connected(Player player) { return gunners.containsKey(player.getUniqueId()); }

    boolean use(Player player, Entry entry) {
        if (connected(player)) return true;
        if (occupied(entry.id())) {
            player.sendActionBar(messages.get("occupied"));
            return true;
        }
        if (!emptyHands(player)) {
            player.sendActionBar(messages.get("empty-hands"));
            return true;
        }
        var head = trophies.cannonHead(entry);
        var anchor = trophies.loaded(entry.cell());
        if (head == null || !trophies.ready(entry) || !inReach(player, head)
                || anchor == null || !trophies.editableAt(player, anchor) || !canSeeMount(player, entry, head)) {
            player.sendActionBar(messages.get("unavailable"));
            return true;
        }
        var gun = new Gunner(entry, head);
        gunners.put(player.getUniqueId(), gun);
        occupants.put(entry.id(), player.getUniqueId());
        aim(player, gun);
        player.sendActionBar(messages.get("connected"));
        return true;
    }

    private static boolean emptyHands(Player p) {
        var inventory = p.getInventory();
        return inventory.getItemInMainHand().isEmpty() && inventory.getItemInOffHand().isEmpty();
    }

    private static boolean inReach(Player p, ItemDisplay head) {
        return p.isOnline() && !p.isDead() && !p.isInsideVehicle() && !p.isSneaking()
                && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.CREATIVE)
                && !TutorialInventory.active(p) && head.isValid() && p.getWorld() == head.getWorld()
                && p.getEyeLocation().distanceSquared(head.getLocation()) <= REACH * REACH;
    }

    private boolean canSeeMount(Player p, Entry entry, ItemDisplay head) {
        var eye = p.getEyeLocation();
        var toPivot = head.getLocation().toVector().subtract(eye.toVector());
        if (toPivot.lengthSquared() < 1e-8) return true;
        var hit = p.getWorld().rayTraceBlocks(eye, toPivot, toPivot.length(), FluidCollisionMode.NEVER, true);
        return hit == null || hit.getHitBlock() != null && trophies.cannonCarrier(entry, hit.getHitBlock());
    }

    private Location aim(Player player, Gunner gun) {
        var head = gun.head();
        var pose = head.getLocation();
        var target = weapon.sight(player, block -> trophies.cannonCarrier(gun.entry(), block));
        var angles = player.getEyeLocation();
        if (target != null) {
            var offset = target.toVector().subtract(pose.toVector());
            double distance = offset.length();
            if (distance > 1e-5) {
                angles.setDirection(offset);
                // Aim the bore through distant hits and the hinge-to-muzzle segment through nearer hits.
                double tilt = Math.asin(MUZZLE_UP / Math.max(distance, MUZZLE_DISTANCE));
                angles.setPitch(angles.getPitch() + (float) Math.toDegrees(tilt));
            }
        }
        float pitch = Math.clamp(angles.getPitch(), -35f, 25f);
        if (pose.getYaw() != angles.getYaw() || pose.getPitch() != pitch) {
            pose.setYaw(angles.getYaw());
            pose.setPitch(pitch);
            head.teleport(pose);
        }
        return pose;
    }

    private void update() {
        tick++;
        weapon.tick();
        nextShot.values().removeIf(ready -> tick >= ready);
        var it = gunners.entrySet().iterator();
        while (it.hasNext()) {
            var row = it.next();
            var gun = row.getValue();
            var player = Bukkit.getPlayer(row.getKey());
            if (player == null || !inReach(player, gun.head()) || !emptyHands(player)
                    || !trophies.ready(gun.entry()) || !gun.entry().equals(trophies.journal().entries().get(gun.entry().id()))) {
                it.remove();
                occupants.remove(gun.entry().id());
                if (player != null) player.sendActionBar(messages.get("released"));
            } else if (tick % 2 == 0) {
                aim(player, gun);
            }
        }
        if (tick % 2 == 0) updateHeat();
    }

    private void updateHeat() {
        var rules = weapon.heatRules();
        heat.entrySet().removeIf(row -> {
            var burst = row.getValue();
            int amount = burst.remaining(rules, tick);
            var operator = occupants.get(row.getKey());
            var player = operator == null ? null : Bukkit.getPlayer(operator);
            if (player != null) {
                player.sendActionBar(heatGauge.automatic((double) amount / rules.capacity(),
                        amount < burst.stored(), burst.lockedTicks(rules, tick)));
            }
            return amount == 0;
        });
    }

    private void fire(Player player, Gunner gun) {
        var entry = gun.entry();
        if (nextShot.containsKey(entry.id()) || !inReach(player, gun.head()) || !emptyHands(player)
                || !entry.equals(trophies.journal().entries().get(entry.id())) || !trophies.ready(entry)) return;
        var anchor = trophies.loaded(entry.cell());
        if (anchor == null || !trophies.editableAt(player, anchor) || !canSeeMount(player, entry, gun.head())) {
            release(player, true);
            return;
        }
        var burst = heat.getOrDefault(entry.id(), EWebHeat.COLD);
        if (burst.lockedTicks(weapon.heatRules(), tick) > 0) return;
        var pivot = aim(player, gun);
        var direction = pivot.getDirection();
        var up = pivot.clone();
        up.setPitch(pivot.getPitch() - 90);
        // The muzzle is forward and above the model's rotating joint.
        var muzzle = pivot.clone().add(direction.clone().multiply(MUZZLE_FORWARD)).add(up.getDirection().multiply(MUZZLE_UP));
        if (weapon.fire(player, pivot, direction, muzzle, block -> trophies.cannonCarrier(entry, block))) {
            nextShot.put(entry.id(), tick + weapon.cooldownTicks());
            heat.put(entry.id(), burst.fired(weapon.heatRules(), tick));
        }
    }

    // Paper can send only the punch animation when the crosshair is over a nearby part of the emplacement.
    // All attack inputs share the cannon's recharge, including the paired entity-attack and punch packets.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void swing(PlayerArmSwingEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        var gun = gunners.get(event.getPlayer().getUniqueId());
        if (gun != null) fire(event.getPlayer(), gun);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void attack(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        var gun = gunners.get(event.getPlayer().getUniqueId());
        if (gun == null) return;
        var action = event.getAction();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            fire(event.getPlayer(), gun);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void attackEntity(PrePlayerAttackEntityEvent event) {
        var gun = gunners.get(event.getPlayer().getUniqueId());
        if (gun == null) return;
        event.setCancelled(true);
        fire(event.getPlayer(), gun);
    }

    private void release(Player player, boolean notify) {
        var gun = gunners.remove(player.getUniqueId());
        if (gun == null) return;
        occupants.remove(gun.entry().id());
        if (notify) player.sendActionBar(messages.get("released"));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void sneak(PlayerToggleSneakEvent event) { if (event.isSneaking()) release(event.getPlayer(), true); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent event) { release(event.getPlayer(), true); }

    @EventHandler public void quit(PlayerQuitEvent event) { release(event.getPlayer(), false); }
    @EventHandler public void death(PlayerDeathEvent event) { release(event.getEntity(), false); }

    @Override public void close() {
        trophies.cannons(null);
        task.cancel();
        integrity.close();
        weapon.close();
        HandlerList.unregisterAll(this);
        gunners.clear();
        occupants.clear();
        nextShot.clear();
        heat.clear();
    }
}
