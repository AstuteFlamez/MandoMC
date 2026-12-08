package net.mandomc.gameplay.clans;

import java.util.*;
import org.bukkit.Material;

/** Stable positions in a frozen Tatooine original. Only a connected native metal vein is eligible. */
final class NeuraniumVeins extends org.bukkit.generator.BlockPopulator {
    @Override public void populate(org.bukkit.generator.WorldInfo world, Random random, int cx, int cz,
                                   org.bukkit.generator.LimitedRegion region) {
        if (!eligible(new ClanState.Chunk("minecraft:tatooine_review", cx, cz))) return;
        int x = cx * 16 + 4 + random.nextInt(8), z = cz * 16 + 4 + random.nextInt(8);
        int y = random.nextInt(Math.max(-48,world.getMinHeight()) + 1, Math.min(48,world.getMaxHeight()-1));
        for (int i = 0; i < 8; i++) {
            int xx=x+(i&1), yy=y+(i>>2), zz=z+(i>>1&1);
            Material host=region.getType(xx,yy,zz);
            if (host==Material.STONE || host==Material.DEEPSLATE)
                region.setType(xx,yy,zz,host==Material.STONE ? Material.GOLD_ORE : Material.DEEPSLATE_GOLD_ORE);
        }
    }
    static boolean eligible(ClanState.Chunk c) {
        return c.world().equals("minecraft:tatooine_review") && Math.floorMod(31 * c.x() + 13 * c.z(), 4) == 0;
    }
    record Cell(int index, Material before, Material ore) {}
    static List<Cell> select(ClanState.Chunk chunk, int bottom, String[] blocks) {
        if (!eligible(chunk)) return List.of();
        int start = Math.floorMod(Objects.hash(chunk.x(), chunk.z(), 64351) * 175971, blocks.length);
        for (int k = 0; k < blocks.length; k++) {
            int i = (start + k) % blocks.length;
            if (bottom + i / 256 < -48 || bottom + i / 256 > 48 || metal(blocks[i]) == null) continue;
            var found = new ArrayList<Cell>();
            var queue = new ArrayDeque<Integer>();
            var seen = new HashSet<Integer>();
            queue.add(i);
            while (!queue.isEmpty() && found.size() < 8) {
                int n = queue.remove();
                if (n < 0 || n >= blocks.length || !seen.add(n) || metal(blocks[n]) == null) continue;
                var before = metal(blocks[n]);
                found.add(new Cell(n, before, before == Material.IRON_ORE ? Material.GOLD_ORE : Material.DEEPSLATE_GOLD_ORE));
                if ((n & 15) > 0) queue.add(n - 1);
                if ((n & 15) < 15) queue.add(n + 1);
                if ((n >> 4 & 15) > 0) queue.add(n - 16);
                if ((n >> 4 & 15) < 15) queue.add(n + 16);
                if (bottom + n / 256 > -48) queue.add(n - 256);
                if (bottom + n / 256 < 48) queue.add(n + 256);
            }
            if (found.size() >= 2) return found;
        }
        return List.of();
    }
    private static Material metal(String data) {
        return switch (data) {
            case "minecraft:iron_ore" -> Material.IRON_ORE;
            case "minecraft:deepslate_iron_ore" -> Material.DEEPSLATE_IRON_ORE;
            default -> null;
        };
    }
}
