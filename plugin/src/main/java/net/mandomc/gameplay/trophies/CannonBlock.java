package net.mandomc.gameplay.trophies;

import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;

/** Click the southeast floor tile. The swivel sits at the shared corner of the four reserved tiles. */
enum CannonBlock implements PreviewBlock {
    INSTANCE;

    static final String ITEM = "e_web_cannon";
    static final NamespacedKey WHOLE = new NamespacedKey("mandomc", "cannon/e_web");
    static final NamespacedKey BASE = new NamespacedKey("mandomc", "cannon/e_web_base");
    static final NamespacedKey HEAD = new NamespacedKey("mandomc", "cannon/e_web_head");

    @Override public int width() { return 2; }
    @Override public int height() { return 2; }
    @Override public String messages() { return "cannon-text."; }
    @Override public NamespacedKey model(ItemStack held) { return WHOLE; }
    @Override public Block site(Block clicked, BlockFace face) { return clicked.getRelative(BlockFace.UP); }

    @Override public PlacementPlan plan(TrophyJournal.Cell site, BlockFace face, float yaw) {
        int facing = Math.floorMod(Math.round(yaw / 90f), 4) * 90;
        return new PlacementPlan(site, facing, TrophyJournal.Face.valueOf(face.name()), width(), height(), width());
    }
}
