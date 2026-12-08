package net.mandomc.integrations.weapons;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.clans.ClanService;
import org.bukkit.*;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** Detonate a handheld Relby bolt at its first solid impact or confirmed direct hit. */
public final class RelbySplash implements Listener {
    private static final double RADIUS = 3.0;
    private static final double PEAK_DAMAGE = 5.0;
    private final MandoPlugin plugin;
    private record Impact(Player shooter, Location point, Event collision) {}
    private final Map<UUID, Impact> pending = new HashMap<>();

    public RelbySplash(MandoPlugin plugin) throws ReflectiveOperationException {
        this.plugin = plugin;
        var manager = Bukkit.getPluginManager();
        var loader = manager.getPlugin("WeaponMechanics").getClass().getClassLoader();
        String events = "me.deecaad.weaponmechanics.weapon.weaponevents.";
        var weapon = loader.loadClass(events + "WeaponEvent");
        var title = weapon.getMethod("getWeaponTitle");
        var shooter = weapon.getMethod("getShooter");
        var stack = weapon.getMethod("getWeaponStack");
        for (String name : new String[]{"WeaponShootEvent", "ProjectileHitBlockEvent", "ProjectileHitEntityEvent"}) {
            var type = loader.loadClass(events + name).asSubclass(Event.class);
            var projectile = type.getMethod("getProjectile");
            var boltType = projectile.getReturnType();
            var tag = boltType.getMethod("getIntTag", String.class);
            boolean launch = name.equals("WeaponShootEvent");
            boolean block = name.equals("ProjectileHitBlockEvent");
            var through = launch ? boltType.getMethod("setThrough", boltType.getMethod("getThrough").getReturnType()) : null;
            var point = launch ? null : type.getMethod("getHitLocation");
            var face = block ? type.getMethod("getHitFace") : null;
            var entity = !launch && !block ? type.getMethod("getEntity") : null;
            manager.registerEvent(type, this, EventPriority.MONITOR, (listener, event) -> {
                try {
                    if (!"RelbyV10".equals(title.invoke(event)) || !(shooter.invoke(event) instanceof Player player)
                            || stack.invoke(event) == null) return;
                    var bolt = projectile.invoke(event);
                    if ((int)tag.invoke(bolt, SaberProjectiles.NPC_BOLT) != 0) return;
                    if (launch) {
                        through.invoke(bolt, new Object[]{null});
                        return;
                    }
                    var center = (Location)point.invoke(event);
                    if (block) {
                        // Move the ray origin just off the struck surface so the wall shields its far side.
                        var normal = (org.bukkit.block.BlockFace)face.invoke(event);
                        if (normal != null) center.add(normal.getDirection().multiply(.02));
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (!((Cancellable)event).isCancelled()) detonate(player, center, null);
                        });
                    } else {
                        var target = (LivingEntity)entity.invoke(event);
                        var impact = new Impact(player, center, event);
                        pending.put(target.getUniqueId(), impact);
                        Bukkit.getScheduler().runTask(plugin, () -> pending.remove(target.getUniqueId(), impact));
                    }
                } catch (ReflectiveOperationException error) { throw new EventException(error); }
            }, plugin, true);
        }
        manager.registerEvents(this, plugin);
    }

    @EventHandler(priority=EventPriority.MONITOR, ignoreCancelled=true)
    public void damaged(EntityDamageByEntityEvent event) {
        var target = event.getEntity();
        var hit = pending.get(target.getUniqueId());
        if (hit == null || event.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.PROJECTILE
                || !hit.shooter.equals(event.getDamageSource().getCausingEntity()) || event.getFinalDamage() <= 0) return;
        pending.remove(target.getUniqueId());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!event.isCancelled() && !((Cancellable)hit.collision).isCancelled()) detonate(hit.shooter, hit.point, target);
        });
    }

    private void detonate(Player shooter, Location center, Entity direct) {
        var world = center.getWorld();
        if (!shooter.isOnline() || shooter.getWorld() != world || !plugin.territories().combat(center)
                || !plugin.territories().combat(shooter.getLocation())) return;
        world.spawnParticle(Particle.FLASH, center, 1, Color.fromRGB(255, 177, 91));
        world.spawnParticle(Particle.FLAME, center, 20, .22, .16, .22, .08);
        world.playSound(center, Sound.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, .65f, 1.65f);
        var clans = Bukkit.getServicesManager().load(ClanService.class);
        var source = DamageSource.builder(DamageType.PLAYER_EXPLOSION).withCausingEntity(shooter)
                .withDirectEntity(shooter).withDamageLocation(center).build();
        for (var target : world.getNearbyLivingEntities(center, RADIUS)) {
            if (target == direct || target == shooter || !target.isValid() || target.isInvulnerable()) continue;
            if (!(target instanceof Player || target instanceof Enemy || target instanceof Mob mob && mob.getTarget() == shooter)) continue;
            if (!plugin.territories().combat(target.getLocation()) || clans != null && clans.friendly(shooter, target)) continue;
            var ray = target.getBoundingBox().getCenter().subtract(center.toVector());
            double distance = ray.length();
            if (distance >= RADIUS || distance > .001 && world.rayTraceBlocks(center, ray.normalize(), distance,
                    FluidCollisionMode.NEVER, true) != null) continue;
            target.damage(PEAK_DAMAGE * (1 - distance / RADIUS), source);
        }
    }
}
