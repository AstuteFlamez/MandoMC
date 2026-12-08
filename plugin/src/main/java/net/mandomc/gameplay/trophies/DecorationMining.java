package net.mandomc.gameplay.trophies;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.mandomc.gameplay.trophies.TrophyJournal.Entry;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/** Display-backed blocks keep their invisible collision and use the client's dig and release inputs. */
final class DecorationMining implements Listener, AutoCloseable {
    private record Dig(Player player, Block block, Entry entry, ItemStack tool, int started, int duration) {}

    private final RancorTrophies trophies;
    private final int decorationTicks;
    private final int machineTicks;
    private final Map<UUID, Dig> digs = new HashMap<>();
    private final BukkitTask task;

    DecorationMining(JavaPlugin plugin, RancorTrophies trophies, int decorationTicks, int machineTicks) {
        if (decorationTicks < 2 || machineTicks < 2) {
            throw new IllegalArgumentException("trophies/settings.yml: break durations must be at least two ticks");
        }
        this.trophies = trophies;
        this.decorationTicks = decorationTicks;
        this.machineTicks = machineTicks;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    static boolean canUse(Player player, StationPart part) {
        if (part == null || player.getGameMode() == GameMode.CREATIVE) return true;
        var tool = player.getInventory().getItemInMainHand().getType();
        if (part == StationPart.PIPE) return Tag.ITEMS_PICKAXES.isTagged(tool);
        return switch (tool) {
            case IRON_PICKAXE, DIAMOND_PICKAXE, NETHERITE_PICKAXE -> true;
            default -> false;
        };
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void damage(BlockDamageEvent event) {
        var player = event.getPlayer();
        stop(player);
        var block = event.getBlock();
        if (block.getType() != Material.BARRIER || event.getInstaBreak() || player.getGameMode() != GameMode.SURVIVAL) return;
        var entry = trophies.journal().at(RancorTrophies.cell(block));
        if (!trophies.mayBreak(player, entry, block)) return;
        var part = trophies.stationPart(entry);
        if (!canUse(player, part)) return;
        digs.put(player.getUniqueId(), new Dig(player, block, entry, event.getItemInHand().clone(),
                Bukkit.getCurrentTick(), part == null ? decorationTicks : machineTicks));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void deniedAttack(PlayerInteractEvent event) {
        if (event.getAction() == Action.LEFT_CLICK_BLOCK && event.useInteractedBlock() == Event.Result.DENY) {
            stop(event.getPlayer());
        }
    }

    @EventHandler public void abort(BlockDamageAbortEvent event) { stop(event.getPlayer()); }
    @EventHandler(ignoreCancelled = true) public void held(PlayerItemHeldEvent event) { stop(event.getPlayer()); }
    @EventHandler public void quit(PlayerQuitEvent event) { stop(event.getPlayer()); }

    private void stop(Player player) {
        digs.remove(player.getUniqueId());
    }

    private void tick() {
        var iterator = digs.values().iterator();
        while (iterator.hasNext()) {
            var dig = iterator.next();
            var player = dig.player();
            if (player.getGameMode() != GameMode.SURVIVAL || !trophies.mayBreak(player, dig.entry(), dig.block())
                    || !player.getInventory().getItemInMainHand().equals(dig.tool()) || !aimedAt(dig)) {
                iterator.remove();
                continue;
            }
            int elapsed = Bukkit.getCurrentTick() - dig.started();
            if (elapsed >= dig.duration()) {
                iterator.remove();
                trophies.finishMining(player, dig.entry(), dig.block(), null);
                continue;
            }
            if (elapsed % 4 == 0) {
                var sound = RancorTrophies.soundData(dig.block()).getSoundGroup();
                player.playSound(dig.block().getLocation(), sound.getHitSound(), SoundCategory.BLOCKS, .25f, 1);
            }
        }
    }

    private boolean aimedAt(Dig dig) {
        var hit = trophies.aim(dig.player());
        return hit != null && dig.block().equals(hit.getHitBlock());
    }

    @Override public void close() {
        task.cancel();
        HandlerList.unregisterAll(this);
        digs.clear();
    }
}
