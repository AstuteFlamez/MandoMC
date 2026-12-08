package net.mandomc.gameplay.trophies;

import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;

enum StationPart implements PreviewBlock {
    DRILL("drill"), PIPE("pipe"), PUMP("pump"), METAL("neuranium_block");
    private final NamespacedKey model;
    StationPart(String model) { this.model = new NamespacedKey("mandomc", "fuel/" + model); }
    @Override public NamespacedKey model(ItemStack held) { return model; }
    @Override public Block site(Block clicked, BlockFace face) {
        return this == METAL && clicked.isReplaceable() ? clicked : clicked.getRelative(face);
    }
    @Override public PlacementPlan plan(TrophyJournal.Cell site, BlockFace face, float yaw) {
        return new PlacementPlan(site, 0, TrophyJournal.Face.UP, 1, 1);
    }
    @Override public int width() { return 1; }
    @Override public int height() { return 1; }
    @Override public String messages() { return "station-text."; }
}
