package net.mandomc.integrations.weapons;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.mandomc.gameplay.trophies.EWebIntegrity;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** WeaponMechanics bolts strike the E-Web's four native barrier carriers as blocks. */
public final class EWebBlasterHits implements Listener {
    public EWebBlasterHits(JavaPlugin plugin, EWebIntegrity hull, PlayerBlasterDamage held) throws ReflectiveOperationException {
        var manager = plugin.getServer().getPluginManager();
        var vendor = java.util.Objects.requireNonNull(manager.getPlugin("WeaponMechanics"));
        var loader = vendor.getClass().getClassLoader();
        var eventType = loader.loadClass("me.deecaad.weaponmechanics.weapon.weaponevents.ProjectileHitBlockEvent").asSubclass(Event.class);
        var block = eventType.getMethod("getBlock");
        var shooter = eventType.getMethod("getShooter");
        var title = eventType.getMethod("getWeaponTitle");
        var stack = eventType.getMethod("getWeaponStack");
        var projectile = eventType.getMethod("getProjectile");
        var registry = vendor.getClass().getMethod("getWeaponConfigurations");
        var getDouble = loader.loadClass("me.deecaad.core.file.Configuration").getMethod("getDouble", String.class);
        var struck = new WeakHashMap<Object, Set<UUID>>();
        manager.registerEvent(eventType, this, EventPriority.MONITOR, (listener, event) -> {
            try {
                var carrier = (Block) block.invoke(event);
                if (carrier.getType() != Material.BARRIER || !(shooter.invoke(event) instanceof LivingEntity attacker)) return;
                var id = hull.cannonAt(carrier);
                if (id == null) return;
                var bolt = projectile.invoke(event);
                var hits = struck.computeIfAbsent(bolt, ignored -> new HashSet<>());
                if (hits.contains(id)) return;
                String weapon = (String) title.invoke(event);
                double damage = (double) getDouble.invoke(registry.invoke(vendor), weapon + ".Damage.Base_Damage");
                if (attacker instanceof Player && stack.invoke(event) != null) damage = held.baseDamage(weapon, damage);
                if (hull.hit(carrier, attacker, damage)) hits.add(id);
            } catch (ReflectiveOperationException error) { throw new EventException(error); }
        }, plugin, true);
    }
}
