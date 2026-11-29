package net.mandomc.gameplay.trophies;

import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class RhydoniumBarrel implements PreviewBlock {
    public static final String ITEM = "rhydonium_barrel";
    public static final int CAPACITY = 500;
    public static final List<String> STATES = List.of("empty", "quarter", "half", "three_quarters", "full");
    private static final List<String> MODELS = List.of("block", "quarter", "half", "three", "full");
    private static final NamespacedKey CURRENT = new NamespacedKey("mandomc", "current_fuel");
    private static final NamespacedKey MAX = new NamespacedKey("mandomc", "max_fuel");

    @Override public int width() { return 1; }
    @Override public int height() { return 2; }
    @Override public String messages() { return "barrel-text."; }
    @Override public Block site(Block clicked, BlockFace face) { return clicked.getRelative(BlockFace.UP); }
    @Override public PlacementPlan plan(TrophyJournal.Cell site, BlockFace face, float playerYaw) {
        int towardPlayer = Math.floorMod(Math.round(playerYaw / 90f) + 2, 4) * 90;
        return new PlacementPlan(site, towardPlayer, TrophyJournal.Face.UP, width(), height());
    }
    static int stage(int current, int maximum) {
        if (current <= 0 || maximum <= 0) return 0;
        if (current >= maximum) return 4;
        if (4L * current >= 3L * maximum) return 3;
        return 2L * current >= maximum ? 2 : 1;
    }
    public static boolean legacy(ItemStack item) {
        if (item == null || item.getType() != org.bukkit.Material.ECHO_SHARD || !item.hasItemMeta()) return false;
        var meta = item.getItemMeta();
        boolean fuelTags = meta.getPersistentDataContainer().has(CURRENT, PersistentDataType.INTEGER)
                && meta.getPersistentDataContainer().has(MAX, PersistentDataType.INTEGER);
        var model = meta.getItemModel();
        return legacy(fuelTags, model == null ? "" : model.toString(), meta.getCustomModelDataComponent().getFloats(),
                meta.displayName());
    }
    public static boolean legacy(boolean fuelTags, String model, List<Float> cmd, net.kyori.adventure.text.Component name) {
        if (fuelTags || model.equals("mandomc:legacy/" + ITEM)
                || MODELS.stream().anyMatch(s -> model.equals("mandomc:legacy/" + ITEM + "_" + s))) return true;
        return cmd.size() == 1 && cmd.getFirst() >= 6 && cmd.getFirst() <= 10 && name != null
                && net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(name)
                        .equalsIgnoreCase("Rhydonium Barrel");
    }
    public static int units(ItemStack item) {
        Integer exact = item.getPersistentDataContainer().get(CURRENT, PersistentDataType.INTEGER);
        if (exact != null) return Math.clamp(exact, 0, CAPACITY);
        var meta = item.getItemMeta();
        for (int i = 0; i < MODELS.size(); i++)
            if (modelKey(i).equals(meta.getItemModel())) return i * 125;
        var floats = meta.getCustomModelDataComponent().getFloats();
        return floats.isEmpty() ? CAPACITY : Math.clamp(Math.round(floats.getFirst()) - 6, 0, 4) * 125;
    }
    private static NamespacedKey modelKey(int index) {
        return new NamespacedKey("mandomc", "legacy/" + ITEM + "_" + MODELS.get(index));
    }
    public static void fill(ItemStack item, int units) {
        if (units < 0 || units > CAPACITY) throw new IllegalArgumentException("Invalid barrel fuel");
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(CURRENT, PersistentDataType.INTEGER, units);
            meta.getPersistentDataContainer().set(MAX, PersistentDataType.INTEGER, CAPACITY);
            meta.setItemModel(modelKey(stage(units, CAPACITY)));
        });
    }
    @Override public NamespacedKey model(ItemStack held) { return modelKey(stage(units(held), CAPACITY)); }
}
