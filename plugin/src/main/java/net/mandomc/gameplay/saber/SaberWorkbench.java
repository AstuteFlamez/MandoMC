package net.mandomc.gameplay.saber;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.admin.StaffMode;
import net.mandomc.gameplay.enchantments.EnchantmentService;
import net.mandomc.gameplay.tutorial.TutorialInventory;
import net.mandomc.gameplay.ui.MenuItems;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;

/** The picker holds real inputs and renders separate, untakeable previews. */
public final class SaberWorkbench implements Listener, AutoCloseable {
    private static final int SIZE = 54;
    private static final int HILT = 18, CRYSTAL = 27, SABER = 36, PREVIEW = 22, STATUS = 40;
    private static final int CLOSE = 45, ENCHANT = 47, LIBRARY = 49, CONFIRM = 51;
    private static final int[] PART_SLOTS = {24, 33, 42};
    private static final int[] TILES = {20, 21, 22, 23, 24, 29, 30, 31, 32, 33};
    private static final NamespacedKey HELD_INPUTS = new NamespacedKey("mandomc", "workbench_inputs");
    private static final Map<Integer, String> INPUT_LABELS = Map.of(
            HILT, "hilt-input", CRYSTAL, "crystal-input", SABER, "saber-input");

    private final MandoPlugin plugin;
    private final YamlConfiguration config;
    private final SaberDesigns designs;
    private final Map<UUID, Menu> menus = new HashMap<>();
    private final Set<UUID> loadedPack = new HashSet<>();
    private final Map<UUID, AnvilSession> anvils = new HashMap<>();

    private record AnvilSession(Block station, Inventory inventory) { }

    private static final class Menu implements InventoryHolder {
        final Player owner;
        final Block station;
        final boolean textured;
        final Map<Integer, ItemStack> inputs = new HashMap<>();
        Inventory inventory;
        String selected;
        int page;
        boolean library;
        boolean switching;

        Menu(Player owner, Block station, boolean textured) {
            this.owner = owner;
            this.station = station;
            this.textured = textured;
        }

        @Override public Inventory getInventory() { return inventory; }
    }

    public SaberWorkbench(MandoPlugin plugin, YamlConfiguration config, SaberDesigns designs) {
        this.plugin = plugin;
        this.config = config;
        this.designs = designs;
        if (config.getInt("schema-version") != 1) {
            throw new IllegalArgumentException("saber-workbench.yml: schema-version 1 required");
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    private Component text(String key, String... replacements) {
        var tags = new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[replacements.length / 2];
        for (int index = 0; index < tags.length; index++) {
            tags[index] = Placeholder.unparsed(replacements[2 * index], replacements[2 * index + 1]);
        }
        return MiniMessage.miniMessage().deserialize(config.getString("text." + key, key), tags)
                .decoration(TextDecoration.ITALIC, false);
    }

    // Keep the placed-block marker so existing stations open the new picker in place.
    private NamespacedKey marker(Block block) {
        return new NamespacedKey("mandomc", "forge_" + block.getX() + "_" + block.getY() + "_" + block.getZ());
    }

    public boolean station(Block block) {
        return block.getType() == Material.SMITHING_TABLE
                && block.getChunk().getPersistentDataContainer().has(marker(block), PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void place(BlockPlaceEvent event) {
        var block = event.getBlockPlaced();
        var state = block.getChunk().getPersistentDataContainer();
        state.remove(marker(block));
        if ("saber_workbench".equals(plugin.items().identify(event.getItemInHand()))) {
            state.set(marker(block), PersistentDataType.BYTE, (byte) 1);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void drops(BlockDropItemEvent event) {
        var block = event.getBlock();
        if (!block.getChunk().getPersistentDataContainer().has(marker(block), PersistentDataType.BYTE)) return;
        for (var drop : event.getItems()) {
            if (drop.getItemStack().getType() == Material.SMITHING_TABLE) {
                drop.setItemStack(plugin.items().create("saber_workbench"));
            }
        }
        block.getChunk().getPersistentDataContainer().remove(marker(block));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void broken(BlockBreakEvent event) {
        var block = event.getBlock();
        if (!station(block)) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (block.getType() != Material.SMITHING_TABLE) {
                block.getChunk().getPersistentDataContainer().remove(marker(block));
            }
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void push(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::station)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void pull(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::station)) event.setCancelled(true);
    }

    private boolean allowed(Player player, Block block) {
        return player.getWorld() == block.getWorld()
                && player.getLocation().distanceSquared(block.getLocation().add(.5, .5, .5)) <= 36
                && station(block) && !player.isDead() && !player.isInsideVehicle()
                && !plugin.combat().tagged(player) && !plugin.sabers().busy(player)
                && !TutorialInventory.active(player)
                && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE
                    || StaffMode.active(player) && player.getGameMode() == GameMode.CREATIVE);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void use(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND
                || event.getClickedBlock() == null || !station(event.getClickedBlock())
                || event.useInteractedBlock() == Event.Result.DENY) return;
        event.setCancelled(true);
        open(event.getPlayer(), event.getClickedBlock());
    }

    public void open(Player player, Block block) {
        if (!allowed(player, block)) {
            player.sendMessage(text("unsafe"));
            return;
        }
        var menu = new Menu(player, block, loadedPack.contains(player.getUniqueId()));
        menu.inventory = Bukkit.createInventory(menu, SIZE, title(menu));
        render(menu);
        if (player.openInventory(menu.inventory) != null) menus.put(player.getUniqueId(), menu);
    }

    private Component title(Menu menu) {
        if (!menu.textured) return text(menu.library ? "library-title" : "title");
        return Component.text(menu.library ? "\ue000\ue002" : "\ue000\ue001")
                .font(net.kyori.adventure.key.Key.key("mandomc:gui/saber_workbench"))
                .color(net.kyori.adventure.text.format.NamedTextColor.WHITE);
    }

    @EventHandler
    public void pack(org.bukkit.event.player.PlayerResourcePackStatusEvent event) {
        var serverPack = Bukkit.getServer().getServerResourcePack();
        if (serverPack == null || !serverPack.getId().equals(event.getID())) return;
        if (event.getStatus() == org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) {
            loadedPack.add(event.getPlayer().getUniqueId());
        } else {
            switch (event.getStatus()) {
                case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, DISCARDED, INVALID_URL ->
                        loadedPack.remove(event.getPlayer().getUniqueId());
                default -> { }
            }
        }
    }

    @EventHandler
    public void quit(org.bukkit.event.player.PlayerQuitEvent event) {
        loadedPack.remove(event.getPlayer().getUniqueId());
    }

    private void button(Menu menu, int slot, Material material, String model, String key, Component... lore) {
        var icon = new ItemStack(material);
        icon.editMeta(meta -> {
            meta.displayName(text(key));
            if (menu.textured) meta.setItemModel(new NamespacedKey("mandomc", "workbench/" + model));
            if (lore.length > 0) meta.lore(List.of(lore));
        });
        menu.inventory.setItem(slot, MenuItems.control(icon, "saber-workbench"));
    }

    private void rail(Menu menu, int first, int last, Material material, String key, Component... lore) {
        for (int slot = first; slot <= last; slot++) {
            button(menu, slot, material, "empty", key, lore);
            if (!menu.textured) break;
        }
    }

    private String id(ItemStack item) { return plugin.items().identify(item); }

    private SaberDesigns.Design installedSaber(Menu menu) { return designs.design(id(menu.inputs.get(SABER))); }

    private String fittedHilt(Menu menu) {
        var saber = installedSaber(menu);
        return saber == null ? id(menu.inputs.get(HILT)) : saber.hilt();
    }

    private String fittedCrystal(Menu menu) {
        String loose = id(menu.inputs.get(CRYSTAL));
        var saber = installedSaber(menu);
        return loose != null || saber == null ? loose
                : EnchantmentService.fittedKyber(menu.inputs.get(SABER), saber.crystal());
    }

    private List<SaberDesigns.Design> choices(Menu menu) {
        return EnchantmentService.isStarterSaber(menu.inputs.get(SABER)) ? List.of()
                : designs.choices(fittedHilt(menu), fittedCrystal(menu));
    }

    private void inputChanged(Menu menu) {
        saveInputs(menu);
        var options = choices(menu);
        String current = id(menu.inputs.get(SABER));
        if (options.stream().anyMatch(option -> option.id().equals(menu.selected))) {
            render(menu);
            return;
        }
        menu.selected = options.stream().filter(design -> design.id().equals(current))
                .findFirst().or(() -> options.stream().findFirst())
                .map(SaberDesigns.Design::id).orElse(null);
        menu.page = 0;
        render(menu);
    }

    private void switchView(Menu menu, boolean library) {
        if (!allowed(menu.owner, menu.station)) {
            menu.owner.closeInventory();
            return;
        }
        var old = menu.inventory;
        boolean wasLibrary = menu.library;
        menu.library = library;
        menu.switching = true;
        try {
            menu.inventory = Bukkit.createInventory(menu, SIZE, title(menu));
            render(menu);
            if (menu.owner.openInventory(menu.inventory) == null) {
                menu.inventory = old;
                menu.library = wasLibrary;
                if (menu.owner.getOpenInventory().getTopInventory() != old) release(menu);
            }
        } finally {
            menu.switching = false;
        }
    }

    private void render(Menu menu) {
        menu.inventory.clear();
        MenuItems.fill(menu.inventory);
        if (menu.textured) {
            var blank = menu.inventory.getItem(0);
            blank.editMeta(meta -> meta.setItemModel(new NamespacedKey("mandomc", "workbench/empty")));
            for (int slot = 0; slot < SIZE; slot++) menu.inventory.setItem(slot, blank);
        }
        if (menu.library) renderLibrary(menu);
        else renderBench(menu);
    }

    private void renderBench(Menu menu) {
        for (var entry : INPUT_LABELS.entrySet()) {
            int slot = entry.getKey();
            var input = menu.inputs.get(slot);
            if (input != null) {
                menu.inventory.setItem(slot, MenuItems.control(input.clone(), "saber-input"));
            } else {
                String model = slot == HILT ? "hilt" : slot == CRYSTAL ? "kyber" : "saber";
                List<Component> hints = slot == CRYSTAL && fittedHilt(menu) != null
                        ? List.of(colorHint(menu)) : List.of(text("shift-hint"));
                button(menu, slot, Material.LIGHT_GRAY_STAINED_GLASS_PANE, model, entry.getValue(),
                        hints.toArray(Component[]::new));
            }
        }
        var options = choices(menu);
        var selected = selected(menu, options);
        boolean restyling = menu.inputs.containsKey(SABER);
        var missing = showParts(menu, restyling);
        String unavailable = restyling && EnchantmentService.isStarterSaber(menu.inputs.get(SABER)) ? "training"
                : fittedHilt(menu) == null ? "waiting-hilt" : fittedCrystal(menu) == null ? "waiting-crystal" : "no-designs";
        if (selected == null) {
            var hints = fittedHilt(menu) == null ? List.<Component>of() : List.of(colorHint(menu));
            button(menu, PREVIEW, Material.PAPER, unavailable.equals("no-designs") ? "blocked" : "waiting",
                    unavailable, hints.toArray(Component[]::new));
        } else {
            var lore = List.of(text("inspect"), text("design-count", "count", Integer.toString(options.size())));
            showDesign(menu, PREVIEW, selected, lore);
        }

        boolean fitted = restyling && selected != null && sameFit(menu.inputs.get(SABER), selected);
        boolean ready = selected != null && missing.isEmpty() && !fitted;
        button(menu, STATUS, ready ? Material.LIME_DYE : Material.GRAY_DYE, ready ? "ready" : "waiting",
                ready ? "ready" : "finish", text(selected == null ? unavailable : fitted ? "fitted"
                        : missing.isEmpty() ? restyling ? "preserve" : "uses-parts" : "check-supply"));
        rail(menu, CLOSE, CLOSE + 1, Material.BARRIER, "close");
        rail(menu, ENCHANT, ENCHANT + 1, Material.ENCHANTED_BOOK, "enchant", text("enchant-description"));
        rail(menu, LIBRARY, LIBRARY + 1, Material.COMPASS, "library", selected == null
                ? text(unavailable) : text("design-count", "count", Integer.toString(options.size())));
        if (selected == null) {
            rail(menu, CONFIRM, 53, Material.GRAY_DYE, "finish", text(unavailable));
        } else if (!missing.isEmpty()) {
            rail(menu, CONFIRM, 53, Material.GRAY_DYE, "finish",
                    text("needs", "parts", String.join(", ", missing)));
        } else if (fitted) {
            rail(menu, CONFIRM, 53, Material.GRAY_DYE, "finish", text("fitted"));
        } else {
            String action = restyling ? "apply" : "assemble";
            rail(menu, CONFIRM, 53, Material.LIME_DYE, action, text(restyling ? "preserve" : "uses-parts"));
        }
    }

    private List<String> showParts(Menu menu, boolean restyling) {
        if (restyling) {
            for (int slot : PART_SLOTS) button(menu, slot, Material.GRAY_DYE, "waiting", "restyle-parts");
            return List.of();
        }
        List<String> missing = new ArrayList<>();
        var storage = menu.owner.getInventory().getStorageContents();
        for (int index = 0; index < designs.parts().size(); index++) {
            String part = designs.parts().get(index);
            var icon = plugin.items().create(part);
            boolean found = Arrays.stream(storage).anyMatch(stack -> part.equals(id(stack)));
            if (!found) missing.add(plain(icon.effectiveName()));
            icon.editMeta(meta -> {
                meta.lore(List.of(text(found ? "part-ready" : "part-missing")));
                if (menu.textured && !found) meta.setItemModel(new NamespacedKey("mandomc", "workbench/blocked"));
            });
            menu.inventory.setItem(PART_SLOTS[index], MenuItems.control(icon, "saber-material"));
        }
        return missing;
    }

    private Component colorHint(Menu menu) {
        var colors = designs.supportedCrystals(fittedHilt(menu)).stream().map(id -> {
            String color = id.substring(0, id.indexOf('_'));
            return Character.toUpperCase(color.charAt(0)) + color.substring(1);
        }).toList();
        return text("compatible-colors", "colors", String.join(", ", colors));
    }

    private static String plain(Component component) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(component);
    }

    private static SaberDesigns.Design selected(Menu menu, List<SaberDesigns.Design> options) {
        return options.stream().filter(option -> option.id().equals(menu.selected)).findFirst().orElse(null);
    }

    private void renderLibrary(Menu menu) {
        var options = choices(menu);
        int pages = Math.max(1, (options.size() + TILES.length - 1) / TILES.length);
        menu.page = Math.clamp(menu.page, 0, pages - 1);
        for (int index = 0; index < TILES.length; index++) {
            int offset = menu.page * TILES.length + index;
            if (offset >= options.size()) break;
            var design = options.get(offset);
            showDesign(menu, TILES[index], design, List.of(text(design.id().equals(menu.selected) ? "selected" : "fit")));
        }
        rail(menu, 45, 46, Material.ARROW, "previous", text("page", "index", (menu.page + 1) + " / " + pages));
        rail(menu, 47, 51, Material.BARRIER, "back");
        rail(menu, 52, 53, Material.ARROW, "next", text("page", "index", (menu.page + 1) + " / " + pages));
    }

    private void showDesign(Menu menu, int slot, SaberDesigns.Design design, List<Component> guidance) {
        var item = plugin.items().create(design.id());
        item.editMeta(meta -> {
            var lore = new ArrayList<Component>();
            lore.add(text("damage", "value", number(baseStat(meta, Attribute.ATTACK_DAMAGE, 1))));
            lore.add(text("speed", "value", number(baseStat(meta, Attribute.ATTACK_SPEED, 4))));
            lore.add(text("throw", "value", number(plugin.sabers().settings().throwCostPercent())));
            lore.add(Component.empty());
            lore.addAll(guidance);
            meta.lore(lore);
            if (menu.library) meta.setEnchantmentGlintOverride(design.id().equals(menu.selected));
        });
        menu.inventory.setItem(slot, MenuItems.control(item, "saber-preview"));
    }

    private static double baseStat(org.bukkit.inventory.meta.ItemMeta meta, Attribute attribute, double base) {
        var modifiers = meta.getAttributeModifiers(attribute);
        return modifiers == null ? base : base + modifiers.stream().mapToDouble(org.bukkit.attribute.AttributeModifier::getAmount).sum();
    }

    private static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void click(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getView().getTopInventory().getHolder() instanceof Menu menu) {
            int slot = event.getRawSlot();
            if (!allowed(player, menu.station)) {
                event.setCancelled(true);
                later(menu, player::closeInventory);
                return;
            }
            if (!menu.owner.equals(player)) {
                event.setCancelled(true);
                return;
            }
            if (event.isCancelled()) return;
            if (event.getClickedInventory() instanceof PlayerInventory) {
                if (event.isShiftClick()) {
                    event.setCancelled(true);
                    if (menu.library) return;
                    var item = event.getCurrentItem();
                    int input = inputSlot(item);
                    if (insert(menu, input, item)) {
                        event.setCurrentItem(remainder(item));
                        inputChanged(menu);
                    }
                } else if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) event.setCancelled(true);
                else if (!menu.library) later(menu, () -> render(menu));
                return;
            }
            if (slot < 0) return;
            event.setCancelled(true);
            if (menu.library) {
                if (event.getClick() == ClickType.LEFT) clickLibrary(menu, slot);
                return;
            }
            if (INPUT_LABELS.containsKey(slot)) {
                var cursor = event.getCursor();
                if (event.isShiftClick()) {
                    give(player, menu.inputs.remove(slot));
                    inputChanged(menu);
                } else if (event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT) {
                    if (cursor.isEmpty()) {
                        var item = menu.inputs.remove(slot);
                        if (item != null) player.setItemOnCursor(item);
                        inputChanged(menu);
                    } else if (inputSlot(cursor) == slot && insert(menu, slot, cursor)) {
                        player.setItemOnCursor(remainder(cursor));
                        inputChanged(menu);
                    }
                }
                return;
            }
            if (event.getClick() != ClickType.LEFT) return;
            if (slot == PREVIEW || slot >= LIBRARY && slot < CONFIRM) {
                if (!choices(menu).isEmpty()) later(menu, () -> {
                    menu.owner.playSound(menu.owner, Sound.BLOCK_AMETHYST_BLOCK_CHIME, .35f, 1.5f);
                    switchView(menu, true);
                });
            } else if (slot >= CONFIRM) confirm(menu);
            else if (slot >= ENCHANT) later(menu, () -> openAnvil(menu));
            else if (slot >= CLOSE) later(menu, player::closeInventory);
            return;
        }
        var session = anvil(event.getView());
        if (session != null && !allowed(player, session.station())) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (anvil(player.getOpenInventory()) == session) player.closeInventory();
            });
        }
    }

    private void clickLibrary(Menu menu, int slot) {
        var options = choices(menu);
        for (int index = 0; index < TILES.length; index++) {
            if (TILES[index] != slot) continue;
            int offset = menu.page * TILES.length + index;
            if (offset >= options.size()) return;
            menu.selected = options.get(offset).id();
            later(menu, () -> {
                menu.owner.playSound(menu.owner, Sound.BLOCK_AMETHYST_BLOCK_CHIME, .45f, 1.8f);
                switchView(menu, false);
            });
            return;
        }
        if (slot >= 45 && slot <= 46 && menu.page > 0) {
            menu.page--;
            render(menu);
        } else if (slot >= 52 && (menu.page + 1) * TILES.length < options.size()) {
            menu.page++;
            render(menu);
        } else if (slot >= 47 && slot <= 51) later(menu, () -> switchView(menu, false));
    }

    private void later(Menu menu, Runnable action) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (menus.get(menu.owner.getUniqueId()) == menu
                    && menu.owner.getOpenInventory().getTopInventory() == menu.inventory) action.run();
        });
    }

    private int inputSlot(ItemStack item) {
        String id = id(item);
        if (id == null) return -1;
        if (SaberDesigns.HILTS.contains(id)) return HILT;
        if (designs.crystal(id)) return CRYSTAL;
        return designs.design(id) == null ? -1 : SABER;
    }

    private boolean insert(Menu menu, int slot, ItemStack item) {
        if (slot < 0 || menu.inputs.containsKey(slot)
                || slot == SABER && menu.inputs.containsKey(HILT)
                || slot == HILT && menu.inputs.containsKey(SABER)) return false;
        menu.inputs.put(slot, item.asOne());
        return true;
    }

    private static ItemStack remainder(ItemStack item) {
        return item.getAmount() == 1 ? null : item.asQuantity(item.getAmount() - 1);
    }

    private boolean sameFit(ItemStack input, SaberDesigns.Design design) {
        return design.id().equals(id(input)) && design.crystal().equals(EnchantmentService.fittedKyber(input, design.crystal()));
    }

    private void confirm(Menu menu) {
        var choices = choices(menu);
        var design = selected(menu, choices);
        if (design == null) return;
        var original = menu.inputs.get(SABER);
        var inventory = menu.owner.getInventory();
        var storage = inventory.getStorageContents();
        var target = plugin.items().create(design.id());
        ItemStack returnedCrystal = null;
        if (original == null) {
            for (String part : designs.parts()) {
                if (!consume(storage, part)) {
                    menu.owner.sendMessage(text("missing-parts"));
                    return;
                }
            }
        } else {
            var source = designs.design(id(original));
            if (sameFit(original, design)) return;
            target = plugin.enchantments().restyleSaber(original, source.id(), design.id());
            String previousCrystal = EnchantmentService.fittedKyber(original, source.crystal());
            if (!previousCrystal.equals(design.crystal())) returnedCrystal = plugin.items().create(previousCrystal);
        }
        if (!store(storage, target) || returnedCrystal != null && !store(storage, returnedCrystal)) {
            menu.owner.sendMessage(text("no-space"));
            return;
        }
        inventory.setStorageContents(storage);
        menu.inputs.remove(SABER);
        menu.inputs.remove(HILT);
        if (original == null || returnedCrystal != null) menu.inputs.remove(CRYSTAL);
        inputChanged(menu);
        menu.owner.playSound(menu.owner, Sound.BLOCK_SMITHING_TABLE_USE, .8f, 1);
    }

    private boolean consume(ItemStack[] storage, String part) {
        for (int slot = 0; slot < storage.length; slot++) {
            var stack = storage[slot];
            if (!part.equals(id(stack))) continue;
            storage[slot] = remainder(stack);
            return true;
        }
        return false;
    }

    private static boolean store(ItemStack[] storage, ItemStack item) {
        for (int slot = 0; slot < storage.length; slot++) {
            var stack = storage[slot];
            if (stack != null && stack.isSimilar(item) && stack.getAmount() < stack.getMaxStackSize()) {
                storage[slot] = stack.asQuantity(stack.getAmount() + 1);
                return true;
            }
        }
        for (int slot = 0; slot < storage.length; slot++) {
            if (storage[slot] == null || storage[slot].isEmpty()) {
                storage[slot] = item;
                return true;
            }
        }
        return false;
    }

    private void openAnvil(Menu menu) {
        var player = menu.owner;
        if (!allowed(player, menu.station)) {
            player.closeInventory();
            return;
        }
        var view = MenuType.ANVIL.builder().location(menu.station.getLocation()).checkReachable(false)
                .title(text("enchant-title")).build(player);
        var saber = menu.inputs.remove(SABER);
        var session = new AnvilSession(menu.station, view.getTopInventory());
        anvils.put(player.getUniqueId(), session);
        try {
            view.open();
        } finally {
            if (anvil(player.getOpenInventory()) == session) view.getTopInventory().setFirstItem(saber);
            else {
                anvils.remove(player.getUniqueId(), session);
                if (saber != null && player.getOpenInventory().getTopInventory() == menu.inventory) {
                    menu.inputs.put(SABER, saber);
                    inputChanged(menu);
                } else give(player, saber);
            }
        }
    }

    private AnvilSession anvil(InventoryView view) {
        var session = anvils.get(view.getPlayer().getUniqueId());
        return session != null && session.inventory().equals(view.getTopInventory()) ? session : null;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Menu menu) {
            if (event.getRawSlots().stream().anyMatch(slot -> slot < menu.inventory.getSize())) event.setCancelled(true);
        }
        var session = anvil(event.getView());
        if (session != null && !allowed((Player) event.getWhoClicked(), session.station())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void enchant(PrepareAnvilEvent event) {
        var session = anvil(event.getView());
        if (session == null) return;
        var left = event.getInventory().getFirstItem();
        var right = event.getInventory().getSecondItem();
        boolean books = left != null && left.getType() == Material.ENCHANTED_BOOK
                && right != null && right.getType() == Material.ENCHANTED_BOOK;
        if (!allowed((Player) event.getView().getPlayer(), session.station()) || !plugin.sabers().isSaber(left) && !books) {
            event.setResult(null);
        }
    }

    private static void give(Player player, ItemStack input) {
        if (input == null) return;
        player.getInventory().addItem(input).values().forEach(item -> {
            var drop = player.getWorld().dropItemNaturally(player.getLocation(), item);
            drop.setOwner(player.getUniqueId());
        });
    }

    @EventHandler
    public void close(InventoryCloseEvent event) {
        var session = anvil(event.getView());
        if (session != null) anvils.remove(event.getPlayer().getUniqueId(), session);
        if (event.getInventory().getHolder() instanceof Menu menu && !menu.switching) release(menu);
    }

    private void release(Menu menu) {
        if (!menus.remove(menu.owner.getUniqueId(), menu)) return;
        menu.inputs.values().forEach(item -> give(menu.owner, item));
        menu.inputs.clear();
        saveInputs(menu);
    }

    // A player-data save must contain both the inventory and the escrow it funded.
    private static void saveInputs(Menu menu) {
        var data = menu.owner.getPersistentDataContainer();
        if (menu.inputs.isEmpty()) data.remove(HELD_INPUTS);
        else data.set(HELD_INPUTS, PersistentDataType.BYTE_ARRAY,
                ItemStack.serializeItemsAsBytes(menu.inputs.values().toArray(ItemStack[]::new)));
    }

    @EventHandler
    public void recover(PlayerJoinEvent event) {
        var player = event.getPlayer();
        var data = player.getPersistentDataContainer();
        var saved = data.get(HELD_INPUTS, PersistentDataType.BYTE_ARRAY);
        if (saved == null) return;
        for (var input : ItemStack.deserializeItemsFromBytes(saved)) give(player, input);
        data.remove(HELD_INPUTS);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void death(PlayerDeathEvent event) {
        var menu = menus.get(event.getEntity().getUniqueId());
        if (menu == null || event.getKeepInventory()) return;
        event.getDrops().addAll(menu.inputs.values());
        menu.inputs.clear();
        saveInputs(menu);
    }

    @Override public void close() {
        for (var menu : List.copyOf(menus.values())) menu.owner.closeInventory();
        for (var id : List.copyOf(anvils.keySet())) {
            var player = Bukkit.getPlayer(id);
            if (player != null) player.closeInventory();
        }
        HandlerList.unregisterAll(this);
    }
}
