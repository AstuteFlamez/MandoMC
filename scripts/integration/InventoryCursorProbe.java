package net.mandomc.verification;

import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.UUID;
import net.mandomc.bootstrap.MandoPlugin;
import net.minecraft.network.HashedPatchMap;
import net.minecraft.network.HashedStack;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundSetCursorItemPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.RemoteSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Exercises native clicks made before the preceding cursor correction reaches the client. */
public final class InventoryCursorProbe extends JavaPlugin {
    private NativeProbePlayers players;
    private CraftPlayer player;
    private HashedPatchMap.HashGenerator hasher;

    @Override public void onEnable() {
        if (Boolean.getBoolean("mandomc.test.inventory-cursor")) {
            Bukkit.getScheduler().runTask(this, () -> run(this::inventory));
        }
    }

    private void inventory() throws Exception {
        players = new NativeProbePlayers("CursorProbe");
        player = (CraftPlayer) players.create(Bukkit.getWorlds().getFirst().getSpawnLocation().add(0, 4, 0));
        player.setGameMode(GameMode.SURVIVAL);
        player.getHandle().initInventoryMenu();
        var field = RemoteSlot.Synchronized.class.getDeclaredField("hasher");
        field.setAccessible(true);
        hasher = (HashedPatchMap.HashGenerator) field.get(player.getHandle().containerSynchronizer.createSlot());
        exercise(new ItemStack(Items.STONE), 9, 10, () -> {
            player.openInventory(Bukkit.createInventory(null, 27));
            var mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
            var hides = CraftItemStack.asNMSCopy(mando.items().create("bantha_hide"));
            exercise(hides, 29, 0, () -> getLogger().info("INVENTORY CURSOR PASSED"));
        });
    }

    private void exercise(ItemStack item, int source, int destination, Check next) throws Exception {
        var menu = player.getHandle().containerMenu;
        var stack = item.copyWithCount(8);
        menu.getSlot(source).set(stack.copy());
        menu.sendAllDataToRemote();
        players.drainPackets(player);
        var projected = projected(stack, player.getUniqueId());
        check(!ItemStack.isSameItemSameComponents(stack, projected), "tooltips change the client's components");

        int state = menu.getStateId();
        click(state, source, ItemStack.EMPTY, projected);
        check(menu.getCarried().getCount() == 8, "server picks up the stack");
        check(menu.getStateId() == state, "pickup only sends a cursor correction");
        // The client has already predicted a placement when the earlier pickup correction arrives.
        click(state, destination, projected, ItemStack.EMPTY);
        check(menu.getSlot(source).getItem().isEmpty() && menu.getSlot(destination).getItem().getCount() == 8
                && menu.getCarried().isEmpty(), "server moves exactly one stack and empties its cursor");

        Bukkit.getScheduler().runTaskLater(this, () -> run(() -> {
            ItemStack cursor = ItemStack.EMPTY;
            boolean pickupCorrection = false;
            for (var packet : players.drainPackets(player)) {
                if (packet instanceof ClientboundSetCursorItemPacket update) {
                    cursor = update.contents();
                    pickupCorrection |= !cursor.isEmpty();
                } else if (packet instanceof ClientboundContainerSetContentPacket content
                        && content.containerId() == menu.containerId) {
                    cursor = content.carriedItem();
                }
            }
            check(pickupCorrection, "server sends the earlier nonempty cursor correction");
            check(cursor.isEmpty(), "delayed cursor packets leave the client cursor empty in menu " + menu.containerId);
            check(ItemStack.matches(stack, menu.getSlot(destination).getItem()), "stored item retains its original components");
            next.run();
        }), 2);
    }

    private ItemStack projected(ItemStack stack, UUID playerId) throws Exception {
        var plugin = Bukkit.getPluginManager().getPlugin("MandoMC");
        var field = plugin.getClass().getDeclaredField("inventoryBadges");
        field.setAccessible(true);
        var badges = field.get(plugin);
        var packetStack = SpigotConversionUtil.fromBukkitItemStack(CraftItemStack.asBukkitCopy(stack));
        var present = badges.getClass().getDeclaredMethod("present", packetStack.getClass(), UUID.class, int.class, boolean.class);
        present.setAccessible(true);
        var projected = (com.github.retrooper.packetevents.protocol.item.ItemStack)
                present.invoke(badges, packetStack, playerId, -1, false);
        return CraftItemStack.asNMSCopy(SpigotConversionUtil.toBukkitItemStack(projected));
    }

    private void click(int state, int slot, ItemStack predictedSlot, ItemStack predictedCursor) {
        var handle = player.getHandle();
        var changed = new Int2ObjectOpenHashMap<HashedStack>();
        changed.put(slot, HashedStack.create(predictedSlot, hasher));
        handle.connection.handleContainerClick(new ServerboundContainerClickPacket(handle.containerMenu.containerId,
                state, (short) slot, (byte) 0, ContainerInput.PICKUP, changed,
                HashedStack.create(predictedCursor, hasher)));
    }

    private void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        getLogger().info(message);
    }

    private void run(Check check) {
        try {
            check.run();
        } catch (Exception | AssertionError error) {
            getLogger().log(java.util.logging.Level.SEVERE, "INVENTORY CURSOR FAILED", error);
        }
    }

    @Override public void onDisable() {
        if (players != null) players.close();
    }

    @FunctionalInterface private interface Check {
        void run() throws Exception;
    }
}
