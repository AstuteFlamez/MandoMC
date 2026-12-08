package net.mandomc.gameplay.trophies;

import java.util.List;
import net.mandomc.gameplay.trophies.TrophyJournal.Cell;
import net.mandomc.gameplay.trophies.TrophyJournal.Face;
import org.junit.Test;
import static org.junit.Assert.*;

public class PlacementPlanTest {
    @Test public void panelFacesOppositeTheNearestCardinalLookDirection() {
        var barrel = new RhydoniumBarrel();
        var site = new Cell("minecraft:devworld", 0, 64, 0);
        float[] looks = {0, 44.99f, 45, 90, 135, 180, -135, -90, -45, 360, -360};
        int[] towardPlayer = {180, 180, 270, 270, 0, 0, 90, 90, 180, 180, 180};
        for (int i = 0; i < looks.length; i++) {
            assertEquals(towardPlayer[i], barrel.plan(site, org.bukkit.block.BlockFace.UP, looks[i]).yaw());
        }
    }

    @Test public void percentThresholdsMatchPlacedFuelStages() {
        int[] units = {-1, 0, 1, 124, 125, 249, 250, 374, 375, 499, 500, Integer.MAX_VALUE};
        int[] expected = {0, 0, 1, 1, 1, 1, 2, 2, 3, 3, 4, 4};
        for (int i = 0; i < units.length; i++) assertEquals(expected[i], RhydoniumBarrel.stage(units[i], 500));
        assertEquals(2, RhydoniumBarrel.stage(10, 20));
        assertEquals(0, RhydoniumBarrel.stage(10, 0));
    }

    @Test public void barrelOccupiesBothLevelsAndWideFootprintsCrossChunkEdges() {
        var anchor = new Cell("minecraft:devworld", -1, 64, 15);
        assertEquals(List.of(anchor, new Cell(anchor.world(), -1, 65, 15)),
                new PlacementPlan(anchor, 0, Face.UP, 1, 2).cells());
        var alongX = new PlacementPlan(anchor, 0, Face.UP, 3, 1).cells();
        var alongZ = new PlacementPlan(anchor, 90, Face.UP, 3, 1).cells();
        assertEquals(List.of(-1, -1, 0), alongX.stream().map(c -> c.x() >> 4).toList());
        assertEquals(List.of(0, 0, 1), alongZ.stream().map(c -> c.z() >> 4).toList());
    }
    @Test public void cannonKeepsAllFourFacingsAndItsExactCenterAtNegativeChunkEdges() {
        var anchor = new Cell("minecraft:devworld", -16, 64, 0);
        for (int yaw : new int[]{0, 90, 180, 270}) {
            var level = CannonBlock.INSTANCE.plan(anchor, org.bukkit.block.BlockFace.UP, yaw);
            assertEquals(yaw, level.yaw());
            assertEquals(8, level.cells().size());
            assertEquals(-16.0, level.center(null).getX(), 0);
            assertEquals(0.0, level.center(null).getZ(), 0);
            assertEquals(64.5, level.center(null).getY(), 0);
            assertEquals(4, level.cells().stream().map(c -> List.of(c.x() >> 4, c.z() >> 4)).distinct().count());
            for (int x = -17; x <= -16; x++) for (int z = -1; z <= 0; z++) for (int y = 64; y <= 65; y++)
                assertTrue(level.cells().contains(new Cell(anchor.world(), x, y, z)));
        }
        assertEquals(Face.NORTH, CannonBlock.INSTANCE.plan(anchor, org.bukkit.block.BlockFace.NORTH, 0).face());
    }
}
