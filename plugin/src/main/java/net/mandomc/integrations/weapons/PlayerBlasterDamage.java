package net.mandomc.integrations.weapons;

import java.util.HashMap;
import java.util.Objects;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** Separate handheld base damage where NPC scripts fire the same vendor title without an item stack. */
public final class PlayerBlasterDamage implements Listener {
    private final HashMap<String, Double> values = new HashMap<>();

    public double baseDamage(String title, double configured) {
        return values.getOrDefault(title, configured);
    }

    public PlayerBlasterDamage(JavaPlugin plugin, ConfigurationSection config) throws ReflectiveOperationException {
        for (var title : config.getKeys(false)) {
            double damage = config.getDouble(title);
            if (!Double.isFinite(damage) || damage <= 0) {
                throw new IllegalArgumentException("combat/player-blasters.yml: invalid base-damage." + title);
            }
            values.put(title, damage);
        }
        var manager = plugin.getServer().getPluginManager();
        var loader = Objects.requireNonNull(manager.getPlugin("WeaponMechanics")).getClass().getClassLoader();
        var type = loader.loadClass("me.deecaad.weaponmechanics.weapon.weaponevents.WeaponDamageEntityEvent")
                .asSubclass(Event.class);
        var shooter = type.getMethod("getShooter");
        var stack = type.getMethod("getWeaponStack");
        var title = type.getMethod("getWeaponTitle");
        var source = type.getMethod("getSource");
        var projectile = loader.loadClass("me.deecaad.weaponmechanics.weapon.damage.ProjectileDamageSource");
        var bolt = projectile.getMethod("getProjectile");
        var tag = bolt.getReturnType().getMethod("getIntTag", String.class);
        var set = type.getMethod("setBaseDamage", double.class);
        manager.registerEvent(type, this, EventPriority.LOWEST, (listener, event) -> {
            try {
                if (!(shooter.invoke(event) instanceof Player) || stack.invoke(event) == null) return;
                var damage = values.get(title.invoke(event));
                var origin = source.invoke(event);
                if (damage != null && projectile.isInstance(origin)
                        && (int) tag.invoke(bolt.invoke(origin), SaberProjectiles.NPC_BOLT) == 0) {
                    set.invoke(event, damage);
                }
            } catch (ReflectiveOperationException error) {
                throw new EventException(error);
            }
        }, plugin, true);
    }
}
