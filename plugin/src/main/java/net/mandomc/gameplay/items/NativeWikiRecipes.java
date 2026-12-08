package net.mandomc.gameplay.items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.persistence.PersistentDataType;

/** Picks public acquisition routes from the live Minecraft recipes, including MandoMC's replacements. */
final class NativeWikiRecipes {
    private NativeWikiRecipes() { }

    static List<RecipeDefinition> read(List<String> keys) {
        return keys.stream().map(NativeWikiRecipes::read).toList();
    }

    private static RecipeDefinition read(String key) {
        var recipe = Bukkit.getRecipe(NamespacedKey.minecraft(key));
        var ingredients = new LinkedHashMap<Character, String>();
        if (recipe instanceof ShapedRecipe shaped) {
            shaped.getChoiceMap().forEach((symbol, choice) -> {
                if (choice != null) ingredients.put(symbol, input(choice));
            });
            var shape = new ArrayList<String>();
            for (String row : shaped.getShape()) {
                char[] cells = row.toCharArray();
                // Paper's native recipe adapter assigns a character to each cell, including empty ones.
                for (int i = 0; i < cells.length; i++) if (!ingredients.containsKey(cells[i])) cells[i] = ' ';
                shape.add(new String(cells));
            }
            return definition(key, shaped.getResult(), shape, ingredients, 0, false, false);
        }
        if (recipe instanceof ShapelessRecipe shapeless) {
            var shape = new ArrayList<String>();
            var row = new StringBuilder();
            for (var choice : shapeless.getChoiceList()) {
                char symbol = (char) ('A' + ingredients.size());
                String id = input(choice);
                // Electrum Dust is the obtainable lapis item accepted by the native blue dye recipe.
                if (key.equals("blue_dye") && id.equals("minecraft:lapis_lazuli")) id = "electrum_dust";
                ingredients.put(symbol, id);
                row.append(symbol);
                if (row.length() == 3) {
                    shape.add(row.toString());
                    row.setLength(0);
                }
            }
            if (!row.isEmpty()) shape.add(row.toString());
            return definition(key, shapeless.getResult(), shape, ingredients, 0, true, false);
        }
        if (recipe instanceof CookingRecipe<?> cooking && (cooking instanceof FurnaceRecipe || cooking instanceof BlastingRecipe)) {
            return definition(key, cooking.getResult(), List.of("I"), Map.of('I', input(cooking.getInputChoice())),
                    cooking.getCookingTime(), false, cooking instanceof BlastingRecipe);
        }
        if (recipe instanceof StonecuttingRecipe cutting) {
            return definition(key, cutting.getResult(), List.of("I"), Map.of('I', input(cutting.getInputChoice())), -1, false, false);
        }
        throw new IllegalArgumentException("Wiki recipe is missing or unsupported: minecraft:" + key);
    }

    private static RecipeDefinition definition(String key, org.bukkit.inventory.ItemStack result, List<String> shape,
            Map<Character, String> ingredients, int cookTime, boolean shapeless, boolean blasting) {
        Material material = result.getType();
        String category = switch (material) {
            case STONE_PICKAXE, STONE_AXE, STONE_SHOVEL, STONE_HOE -> "tools";
            default -> "supplies";
        };
        return new RecipeDefinition("minecraft:" + key, material.getKey().toString(), result.getAmount(),
                category, shape, ingredients, cookTime, 0, shapeless, 0, blasting);
    }

    private static String input(RecipeChoice choice) {
        if (choice instanceof RecipeChoice.MaterialChoice materials) {
            var options = materials.getChoices();
            for (var preferred : List.of(Material.OAK_PLANKS, Material.WHITE_WOOL, Material.BROWN_WOOL, Material.COAL,
                    Material.SAND, Material.SOUL_SAND, Material.BONE_MEAL, Material.COBBLESTONE, Material.IRON_INGOT)) {
                if (options.contains(preferred)) return itemId(preferred);
            }
            return itemId(options.stream().filter(m -> m.name().endsWith("_LOG") && !m.name().startsWith("STRIPPED_"))
                    .findFirst().orElse(options.getFirst()));
        }
        var options = ((RecipeChoice.ExactChoice) choice).getChoices();
        for (var option : options) {
            String id = option.getPersistentDataContainer().get(ItemCatalog.ITEM_ID, PersistentDataType.STRING);
            if (id != null) return id;
        }
        return itemId(options.getFirst().getType());
    }

    static String itemId(Material material) {
        return switch (material) {
            case IRON_INGOT -> "agrinium";
            case IRON_BLOCK -> "agrinium_block";
            case REDSTONE -> "electrum_dust";
            case LEATHER -> "bantha_hide";
            default -> material.getKey().toString();
        };
    }
}
