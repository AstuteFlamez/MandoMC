package net.mandomc.gameplay.saber;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.mandomc.bootstrap.MandoPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.persistence.PersistentDataType;

/** Carries the original workbench identity in both halves so either block resolves to one bench. */
final class SaberWorkbenchBlocks implements Listener {
    private static final List<BlockFace> DIRECTIONS = List.of(BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.NORTH);
    private static final String PREFIX = "forge_";
    private static final java.util.regex.Pattern COORDINATES = java.util.regex.Pattern.compile(
            "forge_(-?[0-9]{1,8})_(-?[0-9]{1,5})_(-?[0-9]{1,8})");
    private final MandoPlugin plugin;
    private final Set<Block> anchors = new HashSet<>();
    private boolean checking;

    record Bench(Block anchor, BlockFace right, boolean wide) {
        Block other() { return wide ? anchor.getRelative(right) : anchor; }

        // Local x is along the width and positive z is toward the player-facing edge.
        Location at(double x, double y, double z) {
            double center = wide ? .5 : 0;
            return anchor.getLocation().add(.5 + (center + x) * right.getModX() - z * right.getModZ(),
                    y, .5 + (center + x) * right.getModZ() + z * right.getModX());
        }
    }

    SaberWorkbenchBlocks(MandoPlugin plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        for (var world : Bukkit.getWorlds()) for (var chunk : world.getLoadedChunks()) scan(chunk);
    }

    static boolean loaded(Block block) {
        return block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4);
    }

    private static NamespacedKey marker(Block block) {
        return new NamespacedKey("mandomc", PREFIX + block.getX() + "_" + block.getY() + "_" + block.getZ());
    }

    private static int stamp(Block block) {
        if (!loaded(block) || block.getType() != Material.SMITHING_TABLE) return 0;
        return block.getChunk().getPersistentDataContainer().getOrDefault(marker(block), PersistentDataType.BYTE, (byte) 0);
    }

    private static void stamp(Block block, int value) {
        var data = block.getChunk().getPersistentDataContainer();
        if (value == 0) data.remove(marker(block));
        else data.set(marker(block), PersistentDataType.BYTE, (byte) value);
    }

    boolean marked(Block block) { return stamp(block) > 0; }

    Bench resolve(Block block) {
        int code = stamp(block);
        if (code == 1) return new Bench(block, BlockFace.EAST, false);
        if (code >= 2 && code <= 5) {
            BlockFace right = DIRECTIONS.get(code - 2);
            return stamp(block.getRelative(right)) == code + 4 ? new Bench(block, right, true) : null;
        }
        if (code >= 6 && code <= 9) {
            BlockFace right = DIRECTIONS.get(code - 6);
            var anchor = block.getRelative(right.getOppositeFace());
            return stamp(anchor) == code - 4 ? new Bench(anchor, right, true) : null;
        }
        return null;
    }

    Set<Block> anchors() { return anchors; }

    private void scan(Chunk chunk) {
        for (NamespacedKey key : chunk.getPersistentDataContainer().getKeys()) {
            if (!key.getNamespace().equals("mandomc") || !key.getKey().startsWith(PREFIX)) continue;
            var coordinates = COORDINATES.matcher(key.getKey());
            if (!coordinates.matches()) continue;
            int x = Integer.parseInt(coordinates.group(1));
            int y = Integer.parseInt(coordinates.group(2));
            int z = Integer.parseInt(coordinates.group(3));
            if (x >> 4 != chunk.getX() || z >> 4 != chunk.getZ()
                    || y < chunk.getWorld().getMinHeight() || y >= chunk.getWorld().getMaxHeight()) continue;
            var block = chunk.getWorld().getBlockAt(x, y, z);
            int code = stamp(block);
            if (code >= 1 && code <= 5) anchors.add(block);
        }
    }

    @EventHandler public void load(ChunkLoadEvent event) { scan(event.getChunk()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void unload(ChunkUnloadEvent event) {
        var chunk = event.getChunk();
        anchors.removeIf(block -> block.getWorld() == chunk.getWorld()
                && block.getX() >> 4 == chunk.getX() && block.getZ() >> 4 == chunk.getZ());
    }

    private boolean workbench(BlockPlaceEvent event) {
        return !checking && event.getBlockPlaced().getType() == Material.SMITHING_TABLE
                && "saber_workbench".equals(plugin.items().identify(event.getItemInHand()));
    }

    private static int orientation(BlockPlaceEvent event) {
        return switch (event.getPlayer().getFacing()) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void validatePlace(BlockPlaceEvent event) {
        if (!workbench(event)) return;
        var block = event.getBlockPlaced();
        var other = block.getRelative(DIRECTIONS.get(orientation(event)));
        boolean ready = loaded(other) && other.getType().isAir()
                && block.getRelative(BlockFace.DOWN).getType().isSolid()
                && other.getRelative(BlockFace.DOWN).getType().isSolid()
                && other.getWorld().getWorldBorder().isInside(other.getLocation().add(.5, .5, .5))
                && other.getWorld().getNearbyEntities(new org.bukkit.util.BoundingBox(
                        other.getX(), other.getY(), other.getZ(), other.getX() + 1, other.getY() + 1, other.getZ() + 1),
                        e -> e instanceof org.bukkit.entity.LivingEntity).isEmpty();
        if (ready && placeAllowed(event, other)) return;
        event.setCancelled(true);
        plugin.forge().notice(event.getPlayer(), "placement");
    }

    private boolean placeAllowed(BlockPlaceEvent origin, Block other) {
        var previous = other.getState();
        checking = true;
        try {
            other.setType(Material.SMITHING_TABLE, false);
            var check = new BlockPlaceEvent(other, previous, origin.getBlockPlaced(), origin.getItemInHand(),
                    origin.getPlayer(), true, origin.getHand());
            Bukkit.getPluginManager().callEvent(check);
            return !check.isCancelled() && check.canBuild();
        } finally {
            previous.update(true, false);
            checking = false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void install(BlockPlaceEvent event) {
        if (checking || !event.canBuild()) return;
        var anchor = event.getBlockPlaced();
        if (!workbench(event)) {
            stamp(anchor, 0);
            anchors.remove(anchor);
            return;
        }
        int orientation = orientation(event);
        var other = anchor.getRelative(DIRECTIONS.get(orientation));
        other.setType(Material.SMITHING_TABLE, false);
        stamp(anchor, orientation + 2);
        stamp(other, orientation + 6);
        anchors.add(anchor);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void validateBreak(BlockBreakEvent event) {
        if (checking) return;
        var clicked = event.getBlock();
        int code = stamp(clicked);
        if (code >= 2 && code <= 9) {
            var direction = DIRECTIONS.get((code - 2) % DIRECTIONS.size());
            var neighbor = clicked.getRelative(code >= 6 ? direction.getOppositeFace() : direction);
            if (!loaded(neighbor)) {
                event.setCancelled(true);
                plugin.forge().notice(event.getPlayer(), "unloaded");
                return;
            }
        }
        var bench = resolve(clicked);
        if (bench == null || !bench.wide()) return;
        var other = bench.anchor().equals(event.getBlock()) ? bench.other() : bench.anchor();
        checking = true;
        try {
            var check = new BlockBreakEvent(other, event.getPlayer());
            Bukkit.getPluginManager().callEvent(check);
            if (check.isCancelled()) event.setCancelled(true);
        } finally {
            checking = false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void breakBoth(BlockBreakEvent event) {
        if (checking || !marked(event.getBlock())) return;
        var clicked = event.getBlock();
        var bench = resolve(clicked);
        // Paper still replaces the clicked block after the event. Only remove the other half once that succeeds.
        boolean drops = event.isDropItems() && event.getPlayer().getGameMode() != GameMode.CREATIVE;
        event.setDropItems(false);
        int code = stamp(clicked);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!loaded(clicked) || clicked.getType() == Material.SMITHING_TABLE) return;
            stamp(clicked, 0);
            if (bench != null && bench.wide()) {
                var other = bench.anchor().equals(clicked) ? bench.other() : bench.anchor();
                int expected = bench.anchor().equals(clicked) ? code + 4 : code - 4;
                if (stamp(other) == expected) {
                    stamp(other, 0);
                    other.setType(Material.AIR, false);
                }
                anchors.remove(bench.anchor());
            } else anchors.remove(clicked);
            if (drops) {
                clicked.getWorld().dropItemNaturally(clicked.getLocation().add(.5, .5, .5),
                        plugin.items().create("saber_workbench"));
            }
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void push(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::marked)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void pull(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::marked)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void explode(EntityExplodeEvent event) { event.blockList().removeIf(this::marked); }

    @EventHandler(ignoreCancelled = true)
    public void explode(BlockExplodeEvent event) { event.blockList().removeIf(this::marked); }

    void close() { HandlerList.unregisterAll(this); }
}
