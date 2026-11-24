package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerActionBar;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSystemChatMessage;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.mandomc.integrations.weapons.BlasterHands;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedMainHandEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.MainHand;
import org.bukkit.plugin.java.JavaPlugin;

/** The vendor lays out its two rows from the physical left hand to the right hand. */
public final class BlasterPackets extends PacketListenerAbstract implements Listener, AutoCloseable {
    private static final String ROW = "mandomc:blaster_hud";
    private final Set<UUID> leftHanded = ConcurrentHashMap.newKeySet();

    private final Set<UUID> pendingDrops = ConcurrentHashMap.newKeySet();
    private final JavaPlugin plugin;
    private final BlasterHands hands;

    public BlasterPackets(JavaPlugin plugin, BlasterHands hands) {
        super(PacketListenerPriority.NORMAL);
        this.plugin = plugin;
        this.hands = hands;
        plugin.getServer().getOnlinePlayers().forEach(p -> preference(p.getUniqueId(), p.getMainHand()));
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    private void preference(UUID id, MainHand hand) {
        if (hand == MainHand.LEFT) leftHanded.add(id);
        else leftHanded.remove(id);
    }

    @EventHandler public void join(PlayerJoinEvent e) { preference(e.getPlayer().getUniqueId(), e.getPlayer().getMainHand()); }
    @EventHandler public void change(PlayerChangedMainHandEvent e) { preference(e.getPlayer().getUniqueId(), e.getNewMainHand()); }
    @EventHandler public void quit(PlayerQuitEvent e) { leftHanded.remove(e.getPlayer().getUniqueId()); }

    private Component selected(Component message, UUID player) {
        var parts = message.children();
        if (parts.size() != 3 || !ROW.equals(parts.getFirst().insertion()) || !ROW.equals(parts.getLast().insertion())) {
            return message;
        }
        return leftHanded.contains(player) ? parts.getFirst() : parts.getLast();
    }

    @Override public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled() || event.getUser() == null) return;
        var id = event.getUser().getUUID();
        if (id == null) return;
        if (event.getPacketType() == PacketType.Play.Server.ACTION_BAR) {
            var packet = new WrapperPlayServerActionBar(event);
            var before = packet.getActionBarText();
            var after = selected(before, id);
            if (before != after) { packet.setActionBarText(after); event.markForReEncode(true); }
        } else if (event.getPacketType() == PacketType.Play.Server.SYSTEM_CHAT_MESSAGE) {
            var packet = new WrapperPlayServerSystemChatMessage(event);
            if (!packet.isOverlay()) return;
            var before = packet.getMessage();
            var after = selected(before, id);
            if (before != after) { packet.setMessage(after); event.markForReEncode(true); }
        }
    }

    @Override public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled() || event.getPacketType() != PacketType.Play.Client.PLAYER_DIGGING
                || new WrapperPlayClientPlayerDigging(event).getAction() != DiggingAction.DROP_ITEM) return;
        var id = event.getUser().getUUID();
        if (id == null || !pendingDrops.add(id)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pendingDrops.remove(id);
            var player = plugin.getServer().getPlayer(id);
            if (player != null) hands.reloadWithEmptyMain(player);
        });
    }

    @Override public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        leftHanded.clear();
        pendingDrops.clear();
    }
}
