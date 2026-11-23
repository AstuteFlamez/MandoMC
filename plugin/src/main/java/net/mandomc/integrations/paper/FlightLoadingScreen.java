package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChangeGameState;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChangeGameState.Reason;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/** Keep the vanilla loading panorama up until the same connection has received its cockpit camera. */
public final class FlightLoadingScreen extends PacketListenerAbstract implements AutoCloseable {
    private final ConcurrentHashMap<UUID, Boolean> waiting = new ConcurrentHashMap<>();

    public FlightLoadingScreen() {
        super(PacketListenerPriority.HIGHEST);
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    public void hold(Player rider) { waiting.put(rider.getUniqueId(), false); }

    @Override public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled() || event.getPacketType() != PacketType.Play.Server.CHANGE_GAME_STATE
                || event.getUser() == null) return;
        var id = event.getUser().getUUID();
        if (id == null || !waiting.containsKey(id)) return;
        if (new WrapperPlayServerChangeGameState(event).getReason() == Reason.START_LOADING_CHUNKS) {
            waiting.computeIfPresent(id, (key, previous) -> {
                event.setCancelled(true);
                return true;
            });
        }
    }

    public void reveal(Player rider) {
        if (Boolean.TRUE.equals(waiting.remove(rider.getUniqueId())) && rider.isOnline())
            PacketEvents.getAPI().getPlayerManager().sendPacket(rider,
                    new WrapperPlayServerChangeGameState(Reason.START_LOADING_CHUNKS, 0));
    }

    @Override public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        waiting.clear();
    }
}
