package net.mandomc.gameplay.items;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.mandomc.gameplay.saber.SaberDesigns;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.java.JavaPlugin;

/** Owns native crafting registration and the recipe data displayed by the player guide. */
public final class CraftingRecipes implements org.bukkit.event.Listener, AutoCloseable {
    private final ItemCatalog items;
    private org.bukkit.scheduler.BukkitTask vendorRegistration;
    private StonecutterRules stonecutterRules;
    private final List<NamespacedKey> keys = new ArrayList<>();
    private final List<NamespacedKey> compatibilityKeys = new ArrayList<>();
    private final List<NamespacedKey> electrumKeys = new ArrayList<>();
    private final List<org.bukkit.inventory.Recipe> displaced = new ArrayList<>();
    private final List<RecipeDefinition> definitions;
    private final java.util.Set<String> hiddenResults;
    private final java.util.Set<String> hiddenRecipes;

    public CraftingRecipes(JavaPlugin plugin, ItemCatalog items, ConfigurationSection config, SaberDesigns saberDesigns) {
        this.items = items;
        hiddenResults = java.util.Set.copyOf(config.getStringList("guide.hidden-results"));
        hiddenRecipes = java.util.Set.copyOf(config.getStringList("guide.hidden-recipes"));
        if (config.getInt("schema-version", -1) != 1) throw new IllegalArgumentException("items/recipes.yml: unsupported schema-version");
        var section = Objects.requireNonNull(config.getConfigurationSection("recipes"), "items/recipes.yml: recipes missing");
        var pending = new ArrayList<org.bukkit.inventory.Recipe>();
        var parsed = new ArrayList<RecipeDefinition>();
        var vendorRecipes = new ArrayList<RecipeDefinition>();
        for (String id : section.getKeys(false)) {
            var definition = RecipeDefinition.parse(id, section.getConfigurationSection(id));
            if (saberDesigns.design(definition.result()) != null || SaberDesigns.LEGACY_HILTS.contains(definition.result())) continue;
            if (items.external(definition.result())) vendorRecipes.add(definition);
            else pending.add(craftingRecipe(plugin, definition, ingredient(definition.result())));
            parsed.add(definition);
        }
        var smelting = config.getConfigurationSection("smelting");
        if (smelting != null) {
            for (String id : smelting.getKeys(false)) {
                var definition = RecipeDefinition.parseSmelting(id, smelting.getConfigurationSection(id));
                var result = Objects.requireNonNull(items.create(definition.result()), "Unknown smelting result: " + id);
                String input = definition.ingredients().get('I');
                var ingredient = ingredient(input);
                RecipeChoice choice = input.startsWith("minecraft:") ? new RecipeChoice.MaterialChoice(ingredient.getType())
                        : new RecipeChoice.ExactChoice(ingredient);
                var key = new NamespacedKey(plugin, "smelt_" + id);
                pending.add(definition.blasting()
                        ? new org.bukkit.inventory.BlastingRecipe(key, result, choice, definition.experience(), definition.cookTime())
                        : new org.bukkit.inventory.FurnaceRecipe(key, result, choice, definition.experience(), definition.cookTime()));
                parsed.add(definition);
            }
        }
        var stonecutting = config.getConfigurationSection("stonecutting");
        if (stonecutting != null) {
            for (String id : stonecutting.getKeys(false)) {
                var definition = RecipeDefinition.parseStonecutting(id, stonecutting.getConfigurationSection(id));
                if (saberDesigns.design(definition.result()) != null) continue;
                var input = ingredient(definition.ingredients().get('I'));
                var result = Objects.requireNonNull(items.create(definition.result()), "Unknown stonecutting result: " + id);
                pending.add(new org.bukkit.inventory.StonecuttingRecipe(new NamespacedKey(plugin, "refinish_" + id),
                        result, new RecipeChoice.MaterialChoice(input.getType())));
                parsed.add(definition);
            }
        }
        parsed.addAll(saberDesigns.recipes());
        definitions = List.copyOf(parsed);
        if (definitions.stream().anyMatch(RecipeDefinition::stonecutting)) {
            stonecutterRules = new StonecutterRules(plugin, items, definitions,
                    config.getString("guide.stonecutter-denied", "<red>This style requires the original, undamaged <item>."));
        }
        try {
            for (String id : config.getStringList("replace-native")) {
                var key = org.bukkit.NamespacedKey.fromString(id);
                if (key == null || !key.getNamespace().equals("minecraft")) throw new IllegalArgumentException("Invalid replaced recipe: " + id);
                var previous = Bukkit.getRecipe(key);
                if (previous == null || !Bukkit.removeRecipe(key)) throw new IllegalArgumentException("Missing replaced recipe: " + id);
                displaced.add(previous);
            }
            for (var recipe : pending) {
                if (!Bukkit.addRecipe(recipe)) throw new IllegalStateException("Duplicate recipe: " + ((org.bukkit.Keyed) recipe).getKey());
                keys.add(((org.bukkit.Keyed) recipe).getKey());
                if (recipe instanceof ShapedRecipe shaped && shaped.getKey().getKey().equals("craft_saber_workbench")) {
                    // Retain the old registry key while saved player recipe books migrate on join.
                    var oldKey = new NamespacedKey(plugin, "craft_saber_forge");
                    var legacy = new ShapedRecipe(oldKey, shaped.getResult()).shape(shaped.getShape());
                    shaped.getChoiceMap().forEach((symbol, choice) -> { if (choice != null) legacy.setIngredient(symbol, choice); });
                    if (!Bukkit.addRecipe(legacy)) throw new IllegalStateException("Duplicate legacy workbench recipe");
                    compatibilityKeys.add(oldKey);
                }
            }
            registerElectrumCircuits();
        } catch (RuntimeException error) {
            close();
            throw error;
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getOnlinePlayers().forEach(this::discover);
        if (!vendorRecipes.isEmpty()) {
            // WeaponMechanics loads its templates asynchronously after plugin onEnable.
            // Resolve every genuine template before registering any vendor-output recipes.
            vendorRegistration = new org.bukkit.scheduler.BukkitRunnable() {
                private int attempts;
                @Override public void run() {
                    var templates = new ArrayList<ItemStack>();
                    try {
                        for (var definition : vendorRecipes) templates.add(ingredient(definition.result()));
                    } catch (IllegalStateException error) {
                        if (++attempts >= 200) {
                            cancel();
                            plugin.getLogger().severe("Vendor crafting unavailable after 200 ticks: " + error.getMessage());
                        }
                        return;
                    }
                    cancel();
                    var added = new ArrayList<NamespacedKey>();
                    try {
                        for (int i = 0; i < vendorRecipes.size(); i++) {
                            var recipe = craftingRecipe(plugin, vendorRecipes.get(i), templates.get(i));
                            var key = ((org.bukkit.Keyed) recipe).getKey();
                            if (!Bukkit.addRecipe(recipe)) throw new IllegalStateException("Duplicate recipe: " + key);
                            added.add(key);
                        }
                        keys.addAll(added);
                        Bukkit.getOnlinePlayers().forEach(CraftingRecipes.this::discover);
                        plugin.getLogger().info("Registered " + added.size() + " vendor crafting recipes.");
                    } catch (RuntimeException error) {
                        added.forEach(Bukkit::removeRecipe);
                        plugin.getLogger().log(java.util.logging.Level.SEVERE, "Vendor crafting registration failed", error);
                    }
                }
            }.runTaskTimer(plugin, 1, 1);
        }
    }

    private void registerElectrumCircuits() {
        var originals = new ArrayList<Recipe>();
        Bukkit.recipeIterator().forEachRemaining(recipe -> {
            if (recipe instanceof ShapedRecipe shaped && shaped.getKey().getNamespace().equals("minecraft")
                    && shaped.getChoiceMap().values().stream().anyMatch(CraftingRecipes::usesDust)) {
                originals.add(shaped);
            } else if (recipe instanceof ShapelessRecipe shapeless && shapeless.getKey().getNamespace().equals("minecraft")
                    && shapeless.getChoiceList().stream().anyMatch(CraftingRecipes::usesDust)) {
                originals.add(shapeless);
            }
        });
        for (Recipe original : originals) {
            Recipe replacement;
            NamespacedKey key;
            if (original instanceof ShapedRecipe shaped) {
                key = shaped.getKey();
                var copy = new ShapedRecipe(key, shaped.getResult()).shape(shaped.getShape());
                copy.setGroup(shaped.getGroup());
                copy.setCategory(shaped.getCategory());
                shaped.getChoiceMap().forEach((symbol, choice) -> {
                    if (choice != null) copy.setIngredient(symbol, circuitChoice(choice));
                });
                replacement = copy;
            } else {
                var shapeless = (ShapelessRecipe) original;
                key = shapeless.getKey();
                var copy = new ShapelessRecipe(key, shapeless.getResult());
                copy.setGroup(shapeless.getGroup());
                copy.setCategory(shapeless.getCategory());
                shapeless.getChoiceList().forEach(choice -> copy.addIngredient(circuitChoice(choice)));
                replacement = copy;
            }
            if (!Bukkit.removeRecipe(key)) throw new IllegalStateException("Missing circuit recipe: " + key);
            displaced.add(original);
            if (!Bukkit.addRecipe(replacement)) throw new IllegalStateException("Unable to update circuit recipe: " + key);
            electrumKeys.add(key);
        }
    }

    private static boolean usesDust(RecipeChoice choice) {
        return choice instanceof RecipeChoice.MaterialChoice materials && materials.getChoices().contains(Material.REDSTONE);
    }

    private RecipeChoice circuitChoice(RecipeChoice choice) {
        if (!(choice instanceof RecipeChoice.MaterialChoice materials) || !usesDust(choice)) return choice;
        var choices = new ArrayList<>(materials.getChoices().stream().map(ItemStack::new).toList());
        choices.add(Objects.requireNonNull(items.create("electrum_dust")));
        return new RecipeChoice.ExactChoice(choices);
    }

    private void discover(org.bukkit.entity.Player player) {
        compatibilityKeys.forEach(player::undiscoverRecipe);
        player.discoverRecipes(keys);
    }

    @org.bukkit.event.EventHandler
    public void join(org.bukkit.event.player.PlayerJoinEvent event) {
        discover(event.getPlayer());
    }

    @org.bukkit.event.EventHandler
    public void discoverNotice(org.bukkit.event.player.PlayerRecipeDiscoverEvent event) {
        if (keys.contains(event.getRecipe())) event.shouldShowNotification(false);
    }

    private org.bukkit.inventory.Recipe craftingRecipe(JavaPlugin plugin, RecipeDefinition definition, ItemStack result) {
        if (definition.amount() > result.getMaxStackSize()) throw new IllegalArgumentException("Recipe output exceeds stack limit: " + definition.id());
        result.setAmount(definition.amount());
        var key = new NamespacedKey(plugin, "craft_" + definition.id());
        var shaped = definition.shapeless() ? null : new ShapedRecipe(key, result);
        var shapeless = definition.shapeless() ? new org.bukkit.inventory.ShapelessRecipe(key, result) : null;
        if (shaped != null) shaped.shape(definition.shape().toArray(String[]::new));
        for (var entry : definition.ingredients().entrySet()) {
            RecipeChoice ingredient = choice(entry.getValue());
            if (shaped != null) shaped.setIngredient(entry.getKey(), ingredient);
            else shapeless.addIngredient(ingredient);
        }
        return shaped != null ? shaped : shapeless;
    }

    public List<RecipeDefinition> definitions() { return definitions; }

    boolean visibleInGuide(String itemId) {
        return !hiddenResults.contains(itemId);
    }

    public List<RecipeDefinition> guideDefinitions() {
        return definitions.stream().filter(recipe -> visibleInGuide(recipe.result())
                && !hiddenRecipes.contains(recipe.id())).toList();
    }

    public ItemStack ingredient(String id) {
        if (id.equals("minecraft:leather")) return Objects.requireNonNull(items.create("bantha_hide"));
        if (id.startsWith("#minecraft:")) {
            var tag = Objects.requireNonNull(Bukkit.getTag(org.bukkit.Tag.REGISTRY_ITEMS,
                    NamespacedKey.fromString(id.substring(1)), Material.class), "Unknown item tag: " + id);
            return new ItemStack(tag.isTagged(Material.OAK_PLANKS) ? Material.OAK_PLANKS
                    : tag.getValues().stream().sorted().findFirst().orElseThrow());
        }
        if (!id.startsWith("minecraft:")) return Objects.requireNonNull(items.create(id), "Unknown recipe ingredient: " + id);
        Material material = Material.matchMaterial(id);
        if (material == null || material.isAir() || !material.isItem()) throw new IllegalArgumentException("Invalid recipe material: " + id);
        return new ItemStack(material);
    }

    private RecipeChoice choice(String id) {
        if (id.equals("bantha_hide")) return new RecipeChoice.MaterialChoice(Material.LEATHER);
        if (id.startsWith("#minecraft:")) return new RecipeChoice.MaterialChoice(Objects.requireNonNull(
                Bukkit.getTag(org.bukkit.Tag.REGISTRY_ITEMS, NamespacedKey.fromString(id.substring(1)), Material.class)));
        var ingredient = ingredient(id);
        return id.startsWith("minecraft:") ? new RecipeChoice.MaterialChoice(ingredient.getType()) : items.exactIngredient(id, ingredient);
    }

    public ItemStack result(RecipeDefinition recipe) {
        var result = ingredient(recipe.result());
        result.setAmount(recipe.amount());
        return result;
    }

    @Override public void close() {
        org.bukkit.event.HandlerList.unregisterAll(this);
        if (vendorRegistration != null) vendorRegistration.cancel();
        if (stonecutterRules != null) stonecutterRules.close();
        keys.forEach(Bukkit::removeRecipe);
        keys.clear();
        compatibilityKeys.forEach(Bukkit::removeRecipe);
        compatibilityKeys.clear();
        electrumKeys.forEach(Bukkit::removeRecipe);
        electrumKeys.clear();
        displaced.forEach(Bukkit::addRecipe);
        displaced.clear();
    }
}
