package net.mandomc.gameplay.items;

import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.jawa.JawaSettings;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.persistence.PersistentDataType;

/** Read-only item wiki, acquisition notes and navigable recipe previews. */
public final class RecipeGuide implements Listener, AutoCloseable {
    private final JavaPlugin plugin;
    private final CraftingRecipes recipes;
    private final ConfigurationSection config;
    private final ItemCatalog items;
    private final List<RecipeDefinition> definitions;
    private final Map<String, List<RecipeDefinition>> byResult;
    private final Map<String, String> traderSources;
    private static final String PERMISSION = "mandomc.recipes";
    private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};
    private static final NamespacedKey MENU_CONTROL = new NamespacedKey("mandomc", "menu_control");
    private static final NamespacedKey WIKI_PREVIEW = new NamespacedKey("mandomc", "wiki_preview");

    private static final class Menu implements InventoryHolder {
        private final UUID viewer;
        private String category;
        private final Inventory inventory;
        private final Map<Integer, Consumer<Player>> actions = new HashMap<>();
        private Menu(Player player, Component title) {
            viewer = player.getUniqueId();
            inventory = Bukkit.createInventory(this, 54, title);
            net.mandomc.gameplay.ui.MenuItems.fill(inventory);
        }
        @Override public Inventory getInventory() { return inventory; }
    }

    public RecipeGuide(JavaPlugin plugin, CraftingRecipes recipes, ItemCatalog items, ConfigurationSection config,
                       JawaSettings jawas) {
        this.plugin = plugin;
        this.recipes = recipes;
        this.items = items;
        this.config = config;
        var order = new RecipeGuideOrder(recipes.definitions());
        var all = new ArrayList<>(recipes.guideDefinitions().stream().sorted(order.comparator()).toList());
        all.addAll(NativeWikiRecipes.read(config.getStringList("guide.native-recipes")));
        definitions = List.copyOf(all);
        var grouped = new LinkedHashMap<String, List<RecipeDefinition>>();
        for (var recipe : definitions) grouped.computeIfAbsent(recipe.result(), id -> new ArrayList<>()).add(recipe);
        grouped.forEach((id, choices) -> {
            String preferred = config.getString("guide.preferred-recipes." + id, "");
            choices.sort(Comparator.comparing((RecipeDefinition recipe) -> !recipe.id().equals(preferred))
                    .thenComparing(RecipeDefinition::stonecutting));
        });
        byResult = java.util.Collections.unmodifiableMap(grouped);
        var traders = new LinkedHashMap<String, String>();
        for (var category : jawas.categories()) {
            for (var offer : category.offers()) {
                traders.put(offer.item(), "<gray>Buy from the " + MiniMessage.miniMessage().escapeTags(category.name())
                        + " gray Jawa on Batuu.");
            }
        }
        for (var offer : jawas.basicComponents())
            traders.put(offer.item(), "<gray>Buy from brown Jawas in the Tatooine wilderness.");
        for (var offer : jawas.advancedComponents())
            traders.put(offer.item(), "<gray>Check brown Jawas in the Tatooine wilderness. Stock varies by Jawa.");
        traderSources = Map.copyOf(traders);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        var command = Objects.requireNonNull(plugin.getCommand("wiki"));
        command.setExecutor((sender, ignored, label, args) -> {
            if (!(sender instanceof Player player)) sender.sendMessage(text("player-only", ""));
            else if (args.length == 0) categories(player);
            else {
                String query = String.join(" ", args);
                String id = canonicalId(query.toLowerCase(java.util.Locale.ROOT));
                var direct = recipesFor(id);
                if (!direct.isEmpty()) detail(player, direct.getFirst(), p -> open(p, null, 0));
                else if (entries().containsKey(id)) open(player, null, 0, id, false);
                else open(player, null, 0, query, false);
            }
            return true;
        });
        command.setTabCompleter((sender, ignored, label, args) -> args.length == 1
                ? entries().keySet().stream().sorted().filter(id -> id.startsWith(args[0])).toList() : List.of());
    }

    public static boolean isMenu(Inventory inventory) { return inventory.getHolder() instanceof Menu; }

    public static boolean isCategory(Inventory inventory, String category) {
        return inventory.getHolder() instanceof Menu menu && category.equals(menu.category);
    }

    private Map<String, String> entries() {
        var entries = new LinkedHashMap<String, String>();
        for (var recipe : definitions) entries.putIfAbsent(recipe.result(), recipe.category());
        for (String category : items.categories()) {
            for (String id : items.ids(category)) entries.putIfAbsent(id, category);
        }
        var supplies = new LinkedHashSet<>(traderSources.keySet().stream().sorted().toList());
        var sources = config.getConfigurationSection("sources");
        if (sources != null) supplies.addAll(sources.getKeys(false));
        definitions.forEach(recipe -> supplies.addAll(recipe.ingredients().values()));
        for (String id : supplies) {
            String canonical = canonicalId(id);
            if (canonical.startsWith("minecraft:")) entries.putIfAbsent(canonical, "supplies");
        }
        return entries;
    }

    private void categories(Player player) {
        var menu = new Menu(player, text("title", ""));
        button(menu, 10, Material.KNOWLEDGE_BOOK, "all", "", p -> open(p, null, 0));
        var entries = entries();
        category(menu, 11, "materials", entries);
        int slot = 12;
        for (String category : entries.values().stream().distinct().sorted().toList()) {
            if (category.equals("materials")) continue;
            category(menu, slot, category, entries);
            slot++;
            if (slot % 9 == 8) slot += 2;
        }
        button(menu, 47, Material.COMPASS, "search", "", p -> search(p, null, "", false));
        button(menu, 53, Material.BARRIER, "close", "", Player::closeInventory);
        player.openInventory(menu.inventory);
    }

    private void category(Menu menu, int slot, String category, Map<String, String> entries) {
        var ids = entries.entrySet().stream().filter(entry -> matchesCategory(entry.getKey(), entry.getValue(), category))
                .map(Map.Entry::getKey).toList();
        if (ids.isEmpty()) return;
        var sample = icon(ids.getFirst());
        var icon = new ItemStack(sample.getType());
        icon.copyDataFrom(sample, type -> type == DataComponentTypes.ITEM_MODEL
                || type == DataComponentTypes.CUSTOM_MODEL_DATA);
        var meta = icon.getItemMeta();
        meta.displayName(text("category", label(category)));
        meta.lore(List.of(text("category-hint", Integer.toString(ids.size()))));
        meta.addItemFlags(ItemFlag.values());
        meta.getPersistentDataContainer().set(MENU_CONTROL, PersistentDataType.STRING, "wiki-category");
        icon.setItemMeta(meta);
        menu.inventory.setItem(slot, icon);
        menu.actions.put(slot, p -> open(p, category, 0));
    }

    private static boolean matchesCategory(String id, String itemCategory, String category) {
        return category == null || itemCategory.equals(category)
                || category.equals("lightsabers") && id.equals("saber_workbench")
                || category.equals("materials") && java.util.Set.of("components", "metals").contains(itemCategory);
    }

    private static String canonicalId(String id) {
        return switch (id) {
            case "#minecraft:planks" -> "minecraft:oak_planks";
            case "minecraft:leather" -> "bantha_hide";
            case "minecraft:iron_ingot" -> "agrinium";
            case "minecraft:iron_block" -> "agrinium_block";
            case "minecraft:raw_iron" -> "raw_agrinium";
            case "minecraft:redstone" -> "electrum_dust";
            default -> MetalMigration.ingotId(id);
        };
    }

    private ItemStack icon(String id) {
        try {
            return recipes.ingredient(id);
        } catch (IllegalStateException unavailable) {
            if (!items.external(id)) throw unavailable;
            // WeaponMechanics may not have loaded its templates yet.
            var placeholder = new ItemStack(Material.PAPER);
            placeholder.editMeta(meta -> meta.displayName(Component.text(label(id))));
            return placeholder;
        }
    }

    private static String label(String category) {
        return Character.toUpperCase(category.charAt(0)) + category.substring(1).replace('_', ' ');
    }

    private void open(Player player, String category, int requestedPage) {
        open(player, category, requestedPage, "", false);
    }

    private void search(Player player, String category, String query, boolean uses) {
        net.mandomc.gameplay.ui.TextPrompt.open(plugin, player, text("search", ""),
                text("search-label", ""), text("search-submit", ""), query, 64,
                (viewer, value) -> { if (viewer.hasPermission(PERMISSION)) open(viewer, category, 0, value, uses); });
    }

    private boolean match(String query, String id) {
        if (RecipeSearch.matches(query, id, "")) return true;
        if (id.startsWith("#minecraft:") || id.startsWith("minecraft:")) return false;
        var meta = icon(id).getItemMeta();
        var display = meta.hasDisplayName() ? meta.displayName() : meta.itemName();
        return display != null && RecipeSearch.matches(query, id, PlainTextComponentSerializer.plainText().serialize(display));
    }

    private void open(Player player, String category, int requestedPage, String query, boolean uses) {
        var choices = entries().entrySet().stream().filter(entry -> matchesCategory(entry.getKey(), entry.getValue(), category))
                .map(Map.Entry::getKey)
                .filter(id -> uses
                        ? recipesFor(id).stream().anyMatch(recipe -> recipe.ingredients().values().stream()
                                .anyMatch(ingredient -> match(query, ingredient)))
                        : query.isBlank() || match(query, id)).toList();
        int page = ItemBrowser.clampPage(requestedPage, choices.size());
        var menu = new Menu(player, text("title", ""));
        menu.category = category;
        for (int slot = 0, i = page * 45; slot < 45 && i < choices.size(); slot++, i++) {
            String id = choices.get(i);
            var matches = recipesFor(id);
            menu.inventory.setItem(slot, obtainPreview(icon(id), id, matches.isEmpty() ? "" : "hint"));
            menu.actions.put(slot, p -> {
                if (matches.isEmpty()) p.sendMessage(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), source(id)));
                else detail(p, matches.getFirst(), v -> open(v, category, page, query, uses));
            });
        }
        button(menu, 45, Material.CHEST, "categories", "", this::categories);
        if (page > 0) button(menu, 48, Material.ARROW, "previous", "", p -> open(p, category, page - 1, query, uses));
        if (page + 1 < ItemBrowser.pageCount(choices.size())) {
            button(menu, 50, Material.ARROW, "next", "", p -> open(p, category, page + 1, query, uses));
        }
        button(menu, 46, Material.MILK_BUCKET, "search-clear", "", p -> open(p, category, 0));
        button(menu, 47, Material.COMPASS, "search", query, p -> search(p, category, query, uses));
        button(menu, 51, Material.HOPPER, uses ? "search-uses" : "search-outputs", "",
                p -> open(p, category, 0, query, !uses));
        if (choices.isEmpty()) button(menu, 22, Material.PAPER, "search-empty", "", p -> search(p, category, query, uses));
        button(menu, 49, Material.PAPER, "page", (page + 1) + " / " + ItemBrowser.pageCount(choices.size()), p -> {});
        button(menu, 53, Material.BARRIER, "close", "", Player::closeInventory);
        player.openInventory(menu.inventory);
    }

    private void detail(Player player, RecipeDefinition recipe, Consumer<Player> back) {
        var menu = new Menu(player, text("detail-title", ""));
        for (int slot : GRID) {
            menu.inventory.setItem(slot, null);
        }
        for (int y = 0; y < recipe.shape().size(); y++) {
            for (int x = 0; x < recipe.shape().get(y).length(); x++) {
                char symbol = recipe.shape().get(y).charAt(x);
                if (symbol == ' ') continue;
                String ingredient = recipe.ingredients().get(symbol);
                int slot = GRID[(y + recipe.guideRowOffset()) * 3 + x];
                String id = canonicalId(ingredient);
                var matches = recipesFor(id);
                menu.inventory.setItem(slot, obtainPreview(icon(id), ingredient, matches.isEmpty() ? "" : "hint"));
                menu.actions.put(slot, p -> {
                    if (matches.isEmpty()) p.sendMessage(Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), source(id)));
                    else detail(p, matches.getFirst(), v -> detail(v, recipe, back));
                });
            }
        }
        var result = icon(recipe.result());
        result.setAmount(recipe.amount());
        if (recipe.result().startsWith("minecraft:")) {
            // Mark vanilla results as item previews so their sale price is shown in the menu.
            result.editPersistentDataContainer(data -> data.set(WIKI_PREVIEW, PersistentDataType.BYTE, (byte) 1));
        }
        menu.inventory.setItem(25, result);
        button(menu, 23, recipe.category().equals("lightsabers") ? Material.SMITHING_TABLE : recipe.stonecutting() ? Material.STONECUTTER : recipe.smelting()
                        ? recipe.blasting() ? Material.BLAST_FURNACE : Material.FURNACE : Material.CRAFTING_TABLE,
                recipe.category().equals("lightsabers") ? "saber-workbench" : recipe.stonecutting() ? "stonecutting" : recipe.smelting() ? recipe.blasting() ? "smelting" : "furnace"
                        : recipe.shapeless() ? "shapeless" : "crafting", "", p -> {});
        if (recipe.smelting()) button(menu, 32, Material.CLOCK, "smelting-time",
                String.format(java.util.Locale.ROOT, "%.1f", recipe.cookTime() / 20.0), p -> {});
        button(menu, 49, Material.BOOK, "ingredient-hint", "", p -> {});
        var variants = byResult.getOrDefault(recipe.result(), List.of());
        if (variants.size() > 1) {
            int next = (variants.indexOf(recipe) + 1) % variants.size();
            button(menu, 50, Material.ARROW, "other-recipe", (next + 1) + " / " + variants.size(),
                    p -> detail(p, variants.get(next), back));
        }
        button(menu, 45, Material.ARROW, "back", "", back);
        button(menu, 53, Material.BARRIER, "close", "", Player::closeInventory);
        player.openInventory(menu.inventory);
    }

    private void button(Menu menu, int slot, Material material, String key, String value, Consumer<Player> action) {
        var item = new ItemStack(material);
        var meta = item.getItemMeta();
        meta.displayName(text(key, value));
        if (key.equals("search")) meta.lore(List.of(text("search-hint", "")));
        meta.getPersistentDataContainer().set(MENU_CONTROL, PersistentDataType.STRING, "wiki-control");
        item.setItemMeta(meta);
        menu.inventory.setItem(slot, item);
        menu.actions.put(slot, action);
    }

    private ItemStack obtainPreview(ItemStack original, String itemId, String hint) {
        var preview = original.clone();
        var meta = preview.getItemMeta();
        var lore = meta.lore() == null ? new ArrayList<Component>() : new ArrayList<>(meta.lore());
        lore.add(Component.empty());
        if (hint.isEmpty()) source(canonicalId(itemId)).forEach(line -> lore.add(ItemTooltip.menuFooter(line)));
        else {
            if (itemId.startsWith("#")) lore.add(ItemTooltip.menuFooter(text("planks-hint", "")));
            lore.add(ItemTooltip.menuFooter(text(hint, "")));
        }
        meta.lore(lore);
        preview.setItemMeta(meta);
        return preview;
    }

    private List<Component> source(String id) {
        String note = config.getString("sources." + id);
        if (note == null || note.isBlank()) note = traderSources.get(id);
        if (note == null || note.isBlank()) return List.of(text("unavailable", ""));
        return note.lines().filter(line -> !line.isBlank()).map(this::render).toList();
    }

    private List<RecipeDefinition> recipesFor(String itemId) {
        String id = canonicalId(itemId);
        var matches = byResult.get(id);
        if (matches != null) return matches;
        return definitions.stream().filter(recipe -> recipe.id().equals(id)).toList();
    }

    private Component text(String key, String value) {
        return render(Objects.requireNonNull(config.getString("guide." + key),
                "items/recipes.yml: guide." + key).replace("<value>", value));
    }

    private Component render(String value) {
        return MiniMessage.miniMessage().deserialize(value).decoration(TextDecoration.ITALIC, false);
    }

    @EventHandler public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !player.getUniqueId().equals(menu.viewer)) return;
        if (!event.isLeftClick() && !event.isRightClick()) return;
        var action = menu.actions.get(event.getRawSlot());
        if (action == null) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory() == menu.inventory
                    && player.hasPermission(PERMISSION)) action.accept(player);
        });
    }

    @EventHandler public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    @Override public void close() {
        for (var player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Menu) player.closeInventory();
        }
        org.bukkit.event.HandlerList.unregisterAll(this);
    }
}
