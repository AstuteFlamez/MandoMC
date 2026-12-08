package net.mandomc.gameplay.tactical;

import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.component;
import static net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.mandomc.gameplay.items.ItemCatalog;
import net.mandomc.gameplay.items.ItemTooltip;
import net.mandomc.gameplay.mobs.TwilekPalette;
import net.mandomc.gameplay.ui.MenuItems;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class TacticalGuide implements Listener, AutoCloseable {
    private static final String LANGUAGE = "language/tactical-guide.yml";
    private static final int GRID_WIDTH = 7;
    private static final int GRID_START = 10;
    private static final int PAGE_SIZE = 28;
    private static final int BIOMES_GRID_INDEX = GRID_WIDTH * 2;
    private static final List<Integer> TWILEK_PALETTE_SLOTS = List.of(10, 12, 14, 16, 20, 22, 24);
    private final JavaPlugin plugin;
    private final TacticalCatalog catalog;
    private final ConfigurationSection language;
    private final Function<Entity, String> mobType;
    private final NamespacedKey discoveries;
    private final ItemCatalog items;
    private final TacticalDrops drops;

    private enum Screen { PLANETS, GROUPS, BIOMES, MOBS }

    private record View(Screen screen, TacticalCatalog.Planet planet, TacticalCatalog.Group group, TacticalCatalog.Biome biome, int page,
                        View parent) {
        View child(Screen screen, TacticalCatalog.Planet planet, TacticalCatalog.Group group) {
            return new View(screen, planet, group, null, 0, this);
        }

        View biome(TacticalCatalog.Biome choice) {
            return new View(Screen.MOBS, planet, null, choice, 0, this);
        }

        View page(int value) {
            return new View(screen, planet, group, biome, value, parent);
        }
    }

    private record Card(ItemStack item, Runnable action) {}

    private static final View HOME = new View(Screen.PLANETS, null, null, null, 0, null);

    private static final class Menu implements InventoryHolder {
        private final Map<Integer, Runnable> actions = new HashMap<>();
        private final Inventory inventory;

        private Menu(Component title) {
            this(title, 54);
        }

        private Menu(Component title, int size) {
            inventory = Bukkit.createInventory(this, size, title);
        }

        @Override public Inventory getInventory() {
            return inventory;
        }

        void button(int slot, ItemStack item, Runnable action) {
            inventory.setItem(slot, item);
            actions.put(slot, action);
        }
    }

    public TacticalGuide(JavaPlugin plugin, ConfigurationSection config, ConfigurationSection language,
                         Function<Entity, String> mobType, ItemCatalog items, TacticalDrops drops) throws IOException {
        this.plugin = plugin;
        catalog = TacticalCatalog.read(config);
        this.language = language;
        try (var reader = new InputStreamReader(Objects.requireNonNull(plugin.getResource(LANGUAGE)),
                StandardCharsets.UTF_8)) {
            language.getRoot().setDefaults(YamlConfiguration.loadConfiguration(reader));
        }
        this.mobType = mobType;
        this.items = items;
        this.drops = drops;
        discoveries = new NamespacedKey(plugin, "tactical_discoveries_v1");
        var command = Objects.requireNonNull(plugin.getCommand("tacticalguide"));
        command.setExecutor((sender, ignored, label, args) -> {
            if (args.length != 0) return false;
            if (sender instanceof Player player) open(player, HOME);
            else sender.sendMessage(text("players-only"));
            return true;
        });
        command.setTabCompleter((sender, ignored, label, args) -> List.of());
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public List<String> biomeNames(String planet) {
        return catalog.biomes().stream().filter(biome -> biome.planet().id().equals(planet))
                .map(TacticalCatalog.Biome::name).toList();
    }

    private Component text(String key, TagResolver... placeholders) {
        String template = Objects.requireNonNull(language.getString(key), LANGUAGE + ": " + key);
        return MiniMessage.miniMessage().deserialize(template, placeholders).decoration(TextDecoration.ITALIC, false);
    }

    private List<String> known(Player player) {
        return player.getPersistentDataContainer().getOrDefault(
                discoveries, PersistentDataType.LIST.strings(), List.of());
    }

    public void encounter(Player player, Entity entity) {
        if (!(entity instanceof LivingEntity mob) || entity instanceof Player || !player.isOnline()
                || (player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE)) return;
        var entry = catalog.byMob().get(mobType.apply(entity));
        if (entry == null) return;
        TwilekPalette palette = TwilekPalette.MOB.equals(entry.mob()) ? TwilekPalette.forGuard(mob) : null;
        String discovery = palette == null ? entry.id() : paletteDiscovery(entry, palette);
        var known = new ArrayList<>(known(player));
        if (known.contains(discovery)) return;
        known.add(discovery);
        player.getPersistentDataContainer().set(discoveries, PersistentDataType.LIST.strings(), known);
        if (palette != null) {
            var name = paletteName(palette);
            var found = text("variants.found", component("color", name)).color(name.color());
            player.sendMessage(text("variants.discovered", component("found", found)));
        }
        if (discovered(entry, known)) player.sendMessage(text("discovered", unparsed("mob", entry.name())));
    }

    public void combat(Entity attacker, Entity victim) {
        if (attacker instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
            attacker = shooter;
        }
        if (attacker instanceof Player player) encounter(player, victim);
        if (victim instanceof Player player) encounter(player, attacker);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void damage(EntityDamageByEntityEvent event) {
        if (event.getFinalDamage() <= 0) return;
        Entity attacker = event.getDamageSource().getCausingEntity();
        combat(attacker == null ? event.getDamager() : attacker, event.getEntity());
    }

    // Custom trade/riding handlers can cancel vanilla behavior while still accepting the click.
    @EventHandler(priority = EventPriority.MONITOR)
    public void interact(PlayerInteractEntityEvent event) {
        if (event.getRightClicked().getWorld() == event.getPlayer().getWorld()) {
            encounter(event.getPlayer(), event.getRightClicked());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void interactAt(PlayerInteractAtEntityEvent event) {
        interact(event);
    }

    private void open(Player player, View view) {
        List<String> known = known(player);
        List<TacticalCatalog.Entry> entries = catalog.entries(view.planet(), view.group());
        if (view.biome() != null) entries = entries.stream().filter(entry -> entry.biomes().contains(view.biome())).toList();
        List<Card> cards = cards(player, view, entries, known);
        boolean showBiomes = view.screen() == Screen.GROUPS && !biomeNames(view.planet().id()).isEmpty();
        int pageSize = showBiomes ? PAGE_SIZE - 1 : PAGE_SIZE;
        int pages = Math.max(1, (cards.size() + pageSize - 1) / pageSize);
        var menu = new Menu(switch (view.screen()) {
            case PLANETS -> text("title");
            case GROUPS -> text("planet-title", unparsed("planet", view.planet().name()));
            case BIOMES -> text("biomes-title", unparsed("planet", view.planet().name()));
            case MOBS -> view.biome() != null ? Component.text(view.biome().name())
                    : view.group() == null ? text("all-title") : text("group-title", unparsed("group", view.group().name()));
        });
        int start = view.page() * pageSize;
        for (int i = start; i < Math.min(start + pageSize, cards.size()); i++) {
            var card = cards.get(i);
            int index = i - start;
            if (showBiomes && index >= BIOMES_GRID_INDEX) index++;
            int slot = gridSlot(index);
            if (card.action() == null) menu.inventory.setItem(slot, card.item());
            else menu.button(slot, card.item(), card.action());
        }
        if (showBiomes) {
            menu.button(gridSlot(BIOMES_GRID_INDEX), item(Material.GRASS_BLOCK, text("biomes")),
                    () -> open(player, view.child(Screen.BIOMES, view.planet(), null)));
        }
        if (view.parent() != null) {
            menu.button(45, item(Material.ARROW, text("back")), () -> open(player, view.parent()));
        }
        if (view.page() > 0) {
            menu.button(48, item(Material.ARROW, text("previous")), () -> open(player, view.page(view.page() - 1)));
        }
        var progress = progress(entries, known);
        menu.inventory.setItem(49, pages == 1 ? item(Material.MAP, text("progress-title"), progress)
                : item(Material.MAP, text("progress-title"), progress,
                        text("page", unparsed("page", String.valueOf(view.page() + 1)),
                                unparsed("pages", String.valueOf(pages)))));
        if (view.page() + 1 < pages) {
            menu.button(50, item(Material.ARROW, text("next")), () -> open(player, view.page(view.page() + 1)));
        }
        menu.button(53, item(Material.BARRIER, text("close")), player::closeInventory);
        MenuItems.fill(menu.inventory);
        player.openInventory(menu.inventory);
    }

    private static int gridSlot(int index) {
        return GRID_START + index / GRID_WIDTH * 9 + index % GRID_WIDTH;
    }

    private List<Card> cards(Player player, View view, List<TacticalCatalog.Entry> entries, List<String> known) {
        var cards = new ArrayList<Card>();
        switch (view.screen()) {
            case PLANETS -> {
                cards.add(new Card(item(Material.BOOK, text("all-title"), progress(entries, known)),
                        () -> open(player, view.child(Screen.MOBS, null, null))));
                for (var planet : catalog.planets()) {
                    var matches = catalog.entries(planet, null);
                    if (!matches.isEmpty()) {
                        cards.add(new Card(icon(planet.icon(), text("category", unparsed("name", planet.name())),
                                progress(matches, known)), () -> open(player, view.child(Screen.GROUPS, planet, null))));
                    }
                }
            }
            case GROUPS -> {
                for (var group : catalog.groups()) {
                    var matches = catalog.entries(view.planet(), group);
                    if (!matches.isEmpty()) {
                        cards.add(new Card(icon(group.icon(), text("category", unparsed("name", group.name())),
                                progress(matches, known)), () -> open(player, view.child(Screen.MOBS, view.planet(), group))));
                    }
                }
            }
            case BIOMES -> {
                for (var biome : catalog.biomes()) {
                    if (!biome.planet().equals(view.planet())) continue;
                    var matches = entries.stream().filter(entry -> entry.biomes().contains(biome)).toList();
                    cards.add(new Card(icon(biome.icon(), text("category", unparsed("name", biome.name())),
                            badge(biome.rarity(), "biome"), Component.empty(), progress("biome-progress", matches, known)),
                            () -> open(player, view.biome(biome))));
                }
            }
            case MOBS -> {
                for (var entry : entries) {
                    Runnable action = TwilekPalette.MOB.equals(entry.mob())
                            ? () -> openTwilekPalettes(player, view, entry) : null;
                    cards.add(new Card(mobCard(entry, known), action));
                }
            }
        }
        return cards;
    }

    private ItemStack mobCard(TacticalCatalog.Entry entry, List<String> known) {
        var location = text("location", unparsed("planet", entry.planet().name()),
                unparsed("location", entry.location()));
        var badge = badge(entry.rarity(), "mob");
        boolean twilek = TwilekPalette.MOB.equals(entry.mob());
        if (!discovered(entry, known)) {
            if (twilek) return item(Material.GRAY_DYE, text("variants.locked", unparsed("mob", entry.name())),
                    badge, Component.empty(), location, Component.empty(), paletteProgress(entry, known),
                    text("variants.requirement"), text("variants.open-gallery"));
            return item(Material.GRAY_DYE, text("undiscovered"), badge, Component.empty(), location);
        }
        var lore = new ArrayList<>(List.of(badge, Component.empty(),
                text("description", unparsed("description", entry.description())), location));
        var rows = drops.forMob(entry.mob());
        if (!rows.isEmpty()) {
            lore.add(Component.empty());
            lore.add(text("drops-title"));
            for (var row : rows) {
                String amount = row.min() == row.max() ? String.valueOf(row.min()) : row.min() + "–" + row.max();
                var line = text("drop", component("item", dropName(row.item())),
                        unparsed("amount", amount), unparsed("chance", ItemTooltip.number(row.chance() * 100)));
                lore.add(row.condition().isEmpty() ? line : line.append(text("drop-conditions." + row.condition())));
            }
        }
        if (twilek) {
            lore.add(Component.empty());
            lore.add(paletteProgress(entry, known));
            lore.add(text("variants.open-gallery"));
        }
        return icon(entry.portrait(), text("entry", unparsed("name", entry.name())), lore.toArray(Component[]::new));
    }

    private void openTwilekPalettes(Player player, View parent, TacticalCatalog.Entry entry) {
        var menu = new Menu(text("variants.title", unparsed("mob", entry.name())), 36);
        var known = known(player);
        for (int i = 0; i < TwilekPalette.AVAILABLE.size(); i++) {
            var palette = TwilekPalette.AVAILABLE.get(i);
            var name = paletteName(palette);
            var card = known.contains(paletteDiscovery(entry, palette)) ? icon(palette.portrait(), name)
                    : item(Material.GRAY_DYE, name, text("variants.color-locked"));
            menu.inventory.setItem(TWILEK_PALETTE_SLOTS.get(i), card);
        }
        menu.button(27, item(Material.ARROW, text("back")), () -> open(player, parent));
        menu.inventory.setItem(31, item(Material.MAP, text("progress-title"), paletteProgress(entry, known)));
        menu.button(35, item(Material.BARRIER, text("close")), player::closeInventory);
        MenuItems.fill(menu.inventory);
        player.openInventory(menu.inventory);
    }

    private Component paletteName(TwilekPalette palette) {
        return text("variants.names." + palette.id()).color(TextColor.color(palette.rgb()));
    }

    private Component paletteProgress(TacticalCatalog.Entry entry, List<String> known) {
        return text("variants.progress", unparsed("count", String.valueOf(paletteCount(entry, known))),
                unparsed("total", String.valueOf(TwilekPalette.AVAILABLE.size())));
    }

    private static String paletteDiscovery(TacticalCatalog.Entry entry, TwilekPalette palette) {
        return entry.id() + "/" + palette.id();
    }

    private static long paletteCount(TacticalCatalog.Entry entry, List<String> known) {
        return TwilekPalette.AVAILABLE.stream().filter(palette -> known.contains(paletteDiscovery(entry, palette))).count();
    }

    private static boolean discovered(TacticalCatalog.Entry entry, List<String> known) {
        return TwilekPalette.MOB.equals(entry.mob()) ? paletteCount(entry, known) == TwilekPalette.AVAILABLE.size()
                : known.contains(entry.id());
    }

    private Component dropName(String id) {
        String nameKey = "drop-names." + id;
        String guideName = language.getString(nameKey);
        if (guideName != null && !guideName.isBlank()) return text(nameKey);
        if (id.startsWith("minecraft:")) {
            return Component.translatable(Objects.requireNonNull(Material.matchMaterial(id)).translationKey());
        }
        var stack = items.create(id);
        if (stack == null) return Component.text(id.replace('_', ' '));
        var meta = stack.getItemMeta();
        if (meta.hasDisplayName()) return meta.displayName();
        if (meta.hasItemName()) return meta.itemName();
        return Component.translatable(stack.getType().translationKey());
    }

    private Component badge(TacticalCatalog.Rarity rarity, String type) {
        return text("rarity." + rarity.name().toLowerCase(Locale.ROOT)).append(text("badge-" + type));
    }

    private Component progress(List<TacticalCatalog.Entry> entries, List<String> known) {
        return progress("progress", entries, known);
    }

    private Component progress(String key, List<TacticalCatalog.Entry> entries, List<String> known) {
        long count = entries.stream().filter(entry -> discovered(entry, known)).count();
        return text(key, unparsed("count", String.valueOf(count)),
                unparsed("total", String.valueOf(entries.size())));
    }

    private static ItemStack item(Material material, Component name, Component... lore) {
        var item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(name);
            meta.lore(List.of(lore));
        });
        return MenuItems.control(item, "tactical-guide");
    }

    private static ItemStack icon(NamespacedKey model, Component name, Component... lore) {
        var item = item(Material.PAPER, name, lore);
        item.editMeta(meta -> meta.setItemModel(model));
        return item;
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        event.setCancelled(true);
        if (event.getClick() != ClickType.LEFT || !(event.getWhoClicked() instanceof Player player)) return;
        var action = menu.actions.get(event.getRawSlot());
        if (action != null) Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory() == menu.inventory) action.run();
        });
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu) event.setCancelled(true);
    }

    @Override public void close() {
        HandlerList.unregisterAll(this);
        for (var player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Menu) player.closeInventory();
        }
    }
}
