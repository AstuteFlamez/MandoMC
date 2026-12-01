package net.mandomc.gameplay.items;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;

/** Immutable catalog identity checks shared by Jawa transactions and outgoing inventory tooltips. */
public final class SaleItemIds {
    private final Map<String, String> materials;
    private final Map<String, String> weaponIds;
    private final Map<String, String> ammoIds;
    private final Map<String, String> bookIds;

    SaleItemIds(Collection<ItemDefinition> definitions, ConfigurationSection external) {
        var carriers = new HashMap<String, String>();
        var books = new HashMap<String, String>();
        for (var item : definitions) {
            carriers.put(item.id(), item.material().getKey().toString());
            if (item.storedEnchantments().size() == 1) {
                item.storedEnchantments().forEach((key, level) -> books.put(key + "@" + level, item.id()));
            }
        }
        var weapons = new HashMap<String, String>();
        var ammo = new HashMap<String, String>();
        if (external != null) for (String id : external.getKeys(false)) {
            var entry = external.getConfigurationSection(id);
            boolean weapon = entry.getString("kind").equals("weapon");
            (weapon ? weapons : ammo).put(entry.getString("vendor-id"), id);
        }
        materials = Map.copyOf(carriers);
        weaponIds = Map.copyOf(weapons);
        ammoIds = Map.copyOf(ammo);
        bookIds = Map.copyOf(books);
    }

    public String book(String enchantment, int level) {
        return bookIds.get(enchantment + "@" + level);
    }

    public String resolve(String material, String id, String weapon, String ammo) {
        // Native WeaponMechanics identities survive heat, ammo changes and player renames.
        if (weapon != null && material.equals("minecraft:diamond_hoe")) return weaponIds.getOrDefault(weapon, material);
        if (ammo != null && material.equals("minecraft:echo_shard")) return ammoIds.getOrDefault(ammo, material);
        if (id == null) return material;
        if (material.equals(materials.get(id))) return id;
        // These retired identities had different native carriers before the metal migration.
        if (material.equals("minecraft:echo_shard")) {
            if (MetalMigration.isSheet(id)) return MetalMigration.ingotId(id);
            if (id.equals("electrum_scrap")) return "electrum_dust";
            if (net.mandomc.gameplay.saber.SaberDesigns.LEGACY_HILTS.contains(id)) return "single_hilt";
        }
        if (id.equals("electrum") && material.equals("minecraft:redstone")) return id;
        if (id.equals("electrum_block") && material.equals("minecraft:redstone_block")) return id;
        if (id.equals("saber_forge") && material.equals("minecraft:smithing_table")) return "saber_workbench";
        return material;
    }
}
