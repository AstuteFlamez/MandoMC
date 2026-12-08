package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerActionBar;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import net.kyori.adventure.text.Component;
import net.mandomc.gameplay.vehicles.VehicleHud;

/** WeaponMechanics and Paper can send overlays through either play packet. */
public final class VehicleHudPackets extends PacketListenerAbstract implements AutoCloseable {
    private final VehicleHud hud;

    public VehicleHudPackets(VehicleHud hud) {
        super(PacketListenerPriority.HIGHEST);
        this.hud = hud;
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    @Override public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled() || event.getUser() == null || event.getUser().getUUID() == null) return;
        Component message;
        if (event.getPacketType() == PacketType.Play.Server.ACTION_BAR) {
            message = new WrapperPlayServerActionBar(event).getActionBarText();
        } else if (event.getPacketType() == PacketType.Play.Server.SYSTEM_CHAT_MESSAGE) {
            var packet = new WrapperPlayServerSystemChatMessage(event);
            if (!packet.isOverlay()) return;
            message = packet.getMessage();
        } else return;
        if (!hud.allow(event.getUser().getUUID(), message, System.nanoTime())) event.setCancelled(true);
    }

    @Override public void close() { PacketEvents.getAPI().getEventManager().unregisterListener(this); }
}
