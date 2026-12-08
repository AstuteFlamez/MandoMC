package net.mandomc.integrations.models;

import com.ticxo.modelengine.api.events.BaseEntityInteractEvent;
import java.util.function.BiConsumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** Routes a click on a visible ModelEngine hitbox to the underlying Mythic entity. */
public final class TacticalModelClicks implements Listener {
    private final JavaPlugin plugin;
    private final BiConsumer<Player, Entity> encounter;

    public TacticalModelClicks(JavaPlugin plugin, BiConsumer<Player, Entity> encounter) {
        this.plugin = plugin;
        this.encounter = encounter;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void click(BaseEntityInteractEvent event) {
        if (event.getAction() == BaseEntityInteractEvent.Action.ATTACK) return;
        var id = event.getBaseEntity().getUUID();
        var player = event.getPlayer();
        Runnable discover = () -> {
            var entity = Bukkit.getEntity(id);
            if (entity != null && player.getWorld() == entity.getWorld()) encounter.accept(player, entity);
        };
        if (Bukkit.isPrimaryThread()) discover.run();
        else Bukkit.getScheduler().runTask(plugin, discover);
    }
}
