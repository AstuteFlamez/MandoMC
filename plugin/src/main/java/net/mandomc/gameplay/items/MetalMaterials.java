package net.mandomc.gameplay.items;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.FurnaceSmeltEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.persistence.PersistentDataType;

/** Native-backed ingots keep ordinary material recipes while custom recipes require exact catalog metadata. */
public final class MetalMaterials implements Listener {
    private static final java.util.Set<String> OLD_ELECTRUM_DUST_HINTS = java.util.Set.of(
            "Smelt in a normal furnace for one ingot.", "Place as redstone wire.");
    public static final java.util.Map<Material, String> FORMS = java.util.Map.ofEntries(
            java.util.Map.entry(Material.GOLD_ORE, "neuranium_ore"),
            java.util.Map.entry(Material.DEEPSLATE_GOLD_ORE, "deepslate_neuranium_ore"),
            java.util.Map.entry(Material.IRON_BLOCK, "agrinium_block"),
            java.util.Map.entry(Material.IRON_ORE, "agrinium_ore"),
            java.util.Map.entry(Material.DEEPSLATE_IRON_ORE, "deepslate_agrinium_ore"),
            java.util.Map.entry(Material.DIAMOND_BLOCK, "durasteel_block"),
            java.util.Map.entry(Material.DIAMOND_ORE, "durasteel_ore"),
            java.util.Map.entry(Material.DEEPSLATE_DIAMOND_ORE, "deepslate_durasteel_ore"),
            java.util.Map.entry(Material.REDSTONE_ORE, "electrum_ore"),
            java.util.Map.entry(Material.DEEPSLATE_REDSTONE_ORE, "deepslate_electrum_ore"),
            java.util.Map.entry(Material.NETHERITE_BLOCK, "beskar_block"),
            java.util.Map.entry(Material.NETHER_GOLD_ORE, "beskar_ore"),
            java.util.Map.entry(Material.ANCIENT_DEBRIS, "deepslate_beskar_ore"),
            java.util.Map.entry(Material.RAW_IRON, "raw_agrinium"),
            java.util.Map.entry(Material.RAW_IRON_BLOCK, "raw_agrinium_block"));
    private final ItemCatalog items;

    public MetalMaterials(ItemCatalog items) { this.items = items; }

    public ItemStack canonical(ItemStack original) {
        if (original == null || original.isEmpty()) return original;
        String id = original.hasItemMeta()
                ? original.getItemMeta().getPersistentDataContainer().get(ItemCatalog.ITEM_ID, PersistentDataType.STRING) : null;
        String replacementId = switch (id == null ? "" : id) {
            case "electrum_scrap" -> "electrum_dust";
            case "" -> original.getType() == Material.REDSTONE && !original.hasItemMeta() ? "electrum_dust" : null;
            case "electrum" -> original.getType() == Material.COPPER_INGOT ? null : id;
            case "electrum_block" -> original.getType() == Material.WAXED_COPPER_BLOCK ? null : id;
            default -> null;
        };
        if (replacementId != null) {
            var replacement = items.create(replacementId);
            replacement.setAmount(original.getAmount());
            return original.equals(replacement) ? original : replacement;
        }
        if ("rhydonium_barrel".equals(id) || id == null && net.mandomc.gameplay.trophies.RhydoniumBarrel.legacy(original)) {
            var copy = id == null ? items.create("rhydonium_barrel") : original.clone();
            copy.setAmount(original.getAmount());
            net.mandomc.gameplay.trophies.RhydoniumBarrel.fill(copy, net.mandomc.gameplay.trophies.RhydoniumBarrel.units(original));
            return copy.equals(original) ? original : copy;
        }
        if ("electrum_dust".equals(id)) {
            var meta = original.getItemMeta();
            var lore = meta.lore();
            if (lore == null) return original;
            var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
            if (lore.stream().noneMatch(line -> OLD_ELECTRUM_DUST_HINTS.contains(plain.serialize(line)))) {
                return original;
            }
            var updated = items.create(id).getItemMeta().lore().getLast();
            var refreshedLore = lore.stream()
                    .map(line -> OLD_ELECTRUM_DUST_HINTS.contains(plain.serialize(line)) ? updated : line).toList();
            meta.lore(refreshedLore);
            var replacement = original.clone();
            replacement.setItemMeta(meta);
            return replacement;
        }
        if (MetalMigration.isSheet(id)) {
            var replacement = items.create(MetalMigration.ingotId(id));
            replacement.setAmount(original.getAmount());
            return replacement;
        }
        if (id != null && id.endsWith("_scrap") && items.create(id) != null && !id.equals("metal_scrap")) {
            var replacement = items.create(id); replacement.setAmount(original.getAmount());
            if (!original.equals(replacement)) return replacement;
        }
        if (original.getItemMeta() instanceof org.bukkit.inventory.meta.BlockStateMeta meta
                && meta.getBlockState() instanceof org.bukkit.block.Container container) {
            var before = container.getInventory().getContents(); normalize(container.getInventory());
            if (!java.util.Arrays.equals(before, container.getInventory().getContents())) {
                var copy = original.clone(); meta.setBlockState(container); copy.setItemMeta(meta); return copy;
            }
        }
        if (original.getItemMeta() instanceof org.bukkit.inventory.meta.BundleMeta meta) {
            var before = meta.getItems(); var after = before.stream().map(this::canonical).toList();
            if (!before.equals(after)) { var copy = original.clone(); meta.setItems(after); copy.setItemMeta(meta); return copy; }
        }
        String form = FORMS.get(original.getType());
        if (form != null) {
            if (original.hasItemMeta()) return original;
            var result = items.create(form); result.setAmount(original.getAmount()); return result;
        }
        String metal = switch (original.getType()) {
            case IRON_INGOT -> "agrinium";
            // Migrate the old catalog bases without losing stable IDs or quantities.
            case ECHO_SHARD -> "agrinium".equals(id) ? id : null;
            default -> null;
        };
        if (metal == null || original.hasItemMeta() && !metal.equals(id)) return original;
        if (metal.equals(id)) {
            var expected = items.create(metal).getType();
            if (original.getType() == expected) return original;
            var migrated = original.clone(); migrated.setType(expected); items.refreshMaterialBadge(migrated); return migrated;
        }
        var result = items.create(metal);
        result.setAmount(original.getAmount());
        return result;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void smelt(FurnaceSmeltEvent event) { event.setResult(canonical(event.getResult())); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void craft(PrepareItemCraftEvent event) {
        event.getInventory().setResult(canonical(event.getInventory().getResult()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void smith(PrepareSmithingEvent event) {
        if (!"electrum_dust".equals(items.identify(event.getInventory().getInputMineral()))) return;
        var result = event.getResult();
        if (result == null || !(result.getItemMeta() instanceof ArmorMeta armor) || !armor.hasTrim()) return;
        var trim = armor.getTrim();
        if (!TrimMaterial.LAPIS.equals(trim.getMaterial())) return;
        armor.setTrim(new ArmorTrim(TrimMaterial.REDSTONE, trim.getPattern()));
        result.setItemMeta(armor);
        event.setResult(result);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void automatic(org.bukkit.event.block.CrafterCraftEvent event) {
        event.setResult(canonical(event.getResult()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void open(InventoryOpenEvent event) {
        if (!RecipeGuide.isMenu(event.getInventory())) normalize(event.getInventory());
        normalize(event.getPlayer().getInventory());
    }

    @EventHandler public void join(PlayerJoinEvent event) { normalize(event.getPlayer().getInventory()); normalize(event.getPlayer().getEnderChest()); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void blockDrops(org.bukkit.event.block.BlockDropItemEvent event) {
        for (var entity : event.getItems()) entity.setItemStack(canonical(entity.getItemStack()));
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void pickup(org.bukkit.event.entity.EntityPickupItemEvent event) {
        event.getItem().setItemStack(canonical(event.getItem().getItemStack()));
    }

    private void normalize(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            var original = inventory.getItem(slot);
            var normalized = canonical(original);
            if (normalized != original && !normalized.equals(original)) inventory.setItem(slot, normalized);
        }
    }
}
