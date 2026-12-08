package net.mandomc.gameplay.worlds;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/** Updates the authored footprint's biome palettes over time without loading chunks or changing blocks. */
public final class MandaloreBiomes implements Listener, AutoCloseable {
    private static final NamespacedKey WORLD = NamespacedKey.minecraft("mandalore_review");
    private static final NamespacedKey VERSION = new NamespacedKey("mandomc", "mandalore_biomes_v1");
    private record Column(int x, int z) {}

    private final Queue<Column> pending = new ArrayDeque<>();
    private final Set<Column> queued = new HashSet<>();
    private final Biome caves;
    private final Biome wastelands;
    private final BukkitTask task;

    public MandaloreBiomes(JavaPlugin plugin) {
        caves = Registry.BIOME.get(new NamespacedKey("mandalore", "beskar_caves"));
        wastelands = Registry.BIOME.get(new NamespacedKey("mandalore", "wastelands"));
        if (caves == null || wastelands == null) {
            task = null;
            plugin.getLogger().info("Mandalore biome registry unavailable. Install the mandomc-mandalore datapack.");
            return;
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        var world = Bukkit.getWorld(WORLD);
        if (world != null) for (Chunk chunk : world.getLoadedChunks()) enqueue(chunk);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::convertLoaded, 1, 1);
    }

    @EventHandler public void loaded(ChunkLoadEvent event) {
        enqueue(event.getChunk());
    }

    private void enqueue(Chunk chunk) {
        if (!chunk.getWorld().getKey().equals(WORLD) || !authoredChunk(chunk.getX(), chunk.getZ())
                || chunk.getPersistentDataContainer().has(VERSION, PersistentDataType.BYTE)) return;
        var column = new Column(chunk.getX(), chunk.getZ());
        if (queued.add(column)) pending.add(column);
    }

    static boolean authoredChunk(int x, int z) {
        return x >= -16 && x < 16 && z >= -16 && z < 16;
    }

    static boolean cave(int x, int y, int z) {
        return x >= -80 && x < 88 && z >= -112 && z < 128 && y <= 40;
    }

    private void convertLoaded() {
        if (pending.isEmpty()) return;
        var world = Bukkit.getWorld(WORLD);
        if (world == null) return;
        for (int count = 0; count < 4 && !pending.isEmpty(); count++) {
            var next = pending.remove();
            queued.remove(next);
            if (!world.isChunkLoaded(next.x(), next.z())) continue;
            var chunk = world.getChunkAt(next.x(), next.z());
            int baseX = next.x() << 4, baseZ = next.z() << 4;
            for (int dx = 0; dx < 16; dx += 4) {
                for (int dz = 0; dz < 16; dz += 4) {
                    for (int y = world.getMinHeight(); y < world.getMaxHeight(); y += 4) {
                        int x = baseX + dx, z = baseZ + dz;
                        world.setBiome(x, y, z, cave(x, y, z) ? caves : wastelands);
                    }
                }
            }
            chunk.getPersistentDataContainer().set(VERSION, PersistentDataType.BYTE, (byte) 1);
            if (!chunk.getPlayersSeeingChunk().isEmpty()) world.refreshChunk(next.x(), next.z());
        }
    }

    @Override public void close() {
        if (task != null) task.cancel();
        HandlerList.unregisterAll(this);
        pending.clear();
        queued.clear();
    }
}
