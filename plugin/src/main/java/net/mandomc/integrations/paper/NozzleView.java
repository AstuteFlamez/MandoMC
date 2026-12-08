package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class NozzleView {
    private NozzleView() {}
    public static void held(Player player, int slot, ItemStack item) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerSetPlayerInventory(slot, SpigotConversionUtil.fromBukkitItemStack(item)));
    }
}
