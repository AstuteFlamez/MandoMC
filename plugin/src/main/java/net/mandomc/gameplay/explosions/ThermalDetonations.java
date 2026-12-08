package net.mandomc.gameplay.explosions;

import java.util.function.Predicate;
import net.mandomc.gameplay.clans.ClanService;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Restricts a thermal blast to unclaimed Wilderness. The shared blast service owns its crater and repair. */
public final class ThermalDetonations implements Listener {
    private static final NamespacedKey MARKER = new NamespacedKey("mandomc", "thermal_blast");
    private final TemporaryExplosions explosions;
    private final Predicate<Location> wilderness;

    public ThermalDetonations(JavaPlugin plugin, TemporaryExplosions explosions, Predicate<Location> wilderness) {
        this.explosions = explosions;
        this.wilderness = wilderness;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public boolean allowed(Location location) {
        if (!wilderness.test(location)) return false;
        ClanService clans = Bukkit.getServicesManager().load(ClanService.class);
        return clans == null || (clans.available() && clans.owner(location) == null);
    }

    public void detonate(Location impact, Player thrower) {
        if (thrower.getWorld() == impact.getWorld() && allowed(thrower.getLocation()) && allowed(impact)) {
            explosions.explode(impact, thrower, MARKER);
        }
    }

    private boolean thermal(Entity source) {
        return source != null && source.getPersistentDataContainer().has(MARKER, PersistentDataType.BYTE);
    }

    // The shared listener seeds at LOWEST, then caps and journals the surviving blocks at HIGHEST/MONITOR.
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void blocks(EntityExplodeEvent event) {
        if (thermal(event.getEntity())) event.blockList().removeIf(block -> !allowed(block.getLocation()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void splash(EntityDamageEvent event) {
        if (thermal(event.getDamageSource().getDirectEntity()) && !allowed(event.getEntity().getLocation())) {
            event.setCancelled(true);
        }
    }
}
