package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChangeGameState;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChangeGameState.Reason;
import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper;
import com.github.retrooper.packetevents.protocol.entity.EntityPositionData;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityPositionSync;
import org.bukkit.Location;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/** Full-precision private camera poses and the vanilla world-loading handoff. */
public final class FlightPackets extends PacketListenerAbstract implements AutoCloseable {
    private final ConcurrentHashMap<UUID, Integer> cameras = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, Boolean> waiting = new ConcurrentHashMap<>();

    public FlightPackets() {
        super(PacketListenerPriority.HIGHEST);
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    public boolean trackCamera(Player rider, int id) {
        var api = PacketEvents.getAPI();
        if (!api.getInjector().isPlayerSet(api.getPlayerManager().getChannel(rider))) return false;
        cameras.put(rider.getUniqueId(), id);
        return true;
    }

    public void releaseCamera(Player rider, int id) { cameras.remove(rider.getUniqueId(), id); }

    public void moveCamera(Player rider, int id, Location pose) {
        var position = new Vector3d(pose.getX(), pose.getY(), pose.getZ());
        var target = new EntityPositionData(position, Vector3d.zero(), pose.getYaw(), pose.getPitch());
        PacketEvents.getAPI().getPlayerManager().sendPacketSilently(rider,
                new WrapperPlayServerEntityPositionSync(id, target, false));
    }

    public void hold(Player rider) { waiting.put(rider.getUniqueId(), false); }

    @Override public void onPacketSend(PacketSendEvent event) {
        if ((cameras.isEmpty() && waiting.isEmpty()) || event.isCancelled() || event.getUser() == null) return;
        var id = event.getUser().getUUID();
        if (id == null) return;
        var type = event.getPacketType();
        if (type == PacketType.Play.Server.ENTITY_RELATIVE_MOVE || type == PacketType.Play.Server.ENTITY_ROTATION
                || type == PacketType.Play.Server.ENTITY_RELATIVE_MOVE_AND_ROTATION
                || type == PacketType.Play.Server.ENTITY_TELEPORT || type == PacketType.Play.Server.ENTITY_POSITION_SYNC) {
            var camera = cameras.get(id);
            if (camera == null) return;
            // These tracker packets all start with the entity ID. Only our lens has a separate pose stream.
            var buffer = event.getByteBuf();
            int index = ByteBufHelper.readerIndex(buffer);
            try {
                if (ByteBufHelper.readVarInt(buffer) == camera) event.setCancelled(true);
            } finally {
                ByteBufHelper.readerIndex(buffer, index);
            }
            return;
        }
        if (type != PacketType.Play.Server.CHANGE_GAME_STATE || !waiting.containsKey(id)) return;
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
        cameras.clear();
    }
}
