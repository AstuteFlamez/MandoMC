package net.mandomc.gameplay.trophies;

import java.util.ArrayList;
import java.util.List;
import net.mandomc.gameplay.trophies.TrophyJournal.Cell;
import net.mandomc.gameplay.trophies.TrophyJournal.Face;
import org.bukkit.Location;
import org.bukkit.World;

/** Grid pose shared by the footprint check, the journal and the item display. */
public record PlacementPlan(Cell anchor, int yaw, Face face, int width, int height, int depth) {
    PlacementPlan(Cell anchor, int yaw, Face face, int width, int height) {
        this(anchor, yaw, face, width, height, 1);
    }

    public List<Cell> cells() {
        var cells = new ArrayList<Cell>(width * height * depth);
        for (int y = 0; y < height; y++) {
            for (int offset = -(width / 2); offset < width - width / 2; offset++) {
                for (int along = -(depth / 2); along < depth - depth / 2; along++) {
                    int x = anchor.x() + (yaw % 180 == 0 ? offset : along);
                    int z = anchor.z() + (yaw % 180 == 0 ? along : offset);
                    cells.add(new Cell(anchor.world(), x, anchor.y() + y, z));
                }
            }
        }
        return List.copyOf(cells);
    }

    public Location center(World world) {
        int extentX = yaw % 180 == 0 ? width : depth;
        int extentZ = yaw % 180 == 0 ? depth : width;
        return new Location(world, anchor.x() + (extentX % 2) * .5, anchor.y() + .5,
                anchor.z() + (extentZ % 2) * .5, yaw, 0);
    }
}
