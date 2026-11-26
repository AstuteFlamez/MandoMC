package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.mandomc.integrations.weapons.BlasterCooling;
import org.bukkit.plugin.java.JavaPlugin;

/** Paper raises no item-drop event for a Q press with an empty main hand. */
public final class BlasterPackets extends PacketListenerAbstract implements AutoCloseable {
    private final Set<UUID> pending = ConcurrentHashMap.newKeySet();
    private final JavaPlugin plugin;
    private final BlasterCooling cooling;
    public BlasterPackets(JavaPlugin plugin, BlasterCooling cooling) {
        super(PacketListenerPriority.NORMAL);
        this.plugin = plugin;
        this.cooling = cooling;
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }
    @Override public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled() || event.getPacketType() != PacketType.Play.Client.PLAYER_DIGGING
                || new WrapperPlayClientPlayerDigging(event).getAction() != DiggingAction.DROP_ITEM) return;
        var id = event.getUser().getUUID();
        if (id == null || !pending.add(id)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pending.remove(id);
            var player = plugin.getServer().getPlayer(id);
            if (player != null && player.getInventory().getItemInMainHand().isEmpty()) cooling.vent(player);
        });
    }
    @Override public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        pending.clear();
    }
}
