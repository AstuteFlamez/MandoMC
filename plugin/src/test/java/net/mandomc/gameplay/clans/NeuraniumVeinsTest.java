package net.mandomc.gameplay.clans;

import java.util.Arrays;
import org.bukkit.Material;
import org.junit.Test;
import static org.junit.Assert.*;

public class NeuraniumVeinsTest {
    @Test public void frozenMapConversionIsDeterministicAndLimitedToOriginalConnectedOre() {
        var chunk = new ClanState.Chunk("minecraft:tatooine_review", -20, -20);
        String[] blocks = new String[256 * 64];
        Arrays.fill(blocks, "minecraft:stone");
        int seed = 20 * 256 + 12 * 16 + 7;
        for (int i : new int[] {seed, seed + 1, seed + 16, seed + 17})
            blocks[i] = "minecraft:deepslate_iron_ore";
        blocks[seed + 2] = "minecraft:chest";
        var vein = NeuraniumVeins.select(chunk, -48, blocks);
        assertEquals(4, vein.size());
        assertEquals(vein, NeuraniumVeins.select(chunk, -48, blocks));
        assertTrue(vein.stream().allMatch(c -> c.ore() == Material.DEEPSLATE_GOLD_ORE &&
                blocks[c.index()].equals("minecraft:deepslate_iron_ore")));
        assertTrue(NeuraniumVeins.select(new ClanState.Chunk("minecraft:devworld",-20,-20),-48,blocks).isEmpty());
    }
}
