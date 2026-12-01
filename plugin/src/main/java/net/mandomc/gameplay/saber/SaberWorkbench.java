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
    private static final int HILT = 10, CRYSTAL = 11, SABER = 12;
    private static final int PREVIOUS = 21, PREVIEW = 22, NEXT = 23;
    private static final int CONFIRM = 31, ENCHANT = 34, CLOSE = 35;
    private static final NamespacedKey HELD_INPUTS = new NamespacedKey("mandomc", "workbench_inputs");
    private static final Map<Integer, String> INPUT_LABELS = Map.of(
            HILT, "hilt-input", CRYSTAL, "crystal-input", SABER, "saber-input");

    private final MandoPlugin plugin;
    private final YamlConfiguration config;
    private final SaberDesigns designs;
    private final Map<UUID, Menu> menus = new HashMap<>();
    private final Map<UUID, AnvilSession> anvils = new HashMap<>();

    private record AnvilSession(Block station, Inventory inventory) { }

    private static final class Menu implements InventoryHolder {
        final Player owner;
        final Block station;
        final Inventory inventory;
        final Map<Integer, ItemStack> inputs = new HashMap<>();
        int selected;

        Menu(Player owner, Block station, Component title) {
            this.owner = owner;
            this.station = station;
            this.inventory = Bukkit.createInventory(this, 36, title);
            MenuItems.fill(inventory);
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
        var menu = new Menu(player, block, text("title"));
        render(menu);
        if (player.openInventory(menu.inventory) != null) menus.put(player.getUniqueId(), menu);
    }

    private void button(Menu menu, int slot, Material material, String key, Component... lore) {
        var icon = new ItemStack(material);
        icon.editMeta(meta -> {
            meta.displayName(text(key));
            if (lore.length > 0) meta.lore(List.of(lore));
        });
        menu.inventory.setItem(slot, MenuItems.control(icon, "saber-workbench"));
    }

    private String id(ItemStack item) { return plugin.items().identify(item); }

    private List<SaberDesigns.Design> choices(Menu menu) {
        var saber = designs.design(id(menu.inputs.get(SABER)));
        if (saber == null) return designs.choices(id(menu.inputs.get(HILT)), id(menu.inputs.get(CRYSTAL)));
        if (EnchantmentService.isStarterSaber(menu.inputs.get(SABER))) return List.of();
        return designs.choices(saber.hilt(), menu.inputs.containsKey(CRYSTAL)
                ? id(menu.inputs.get(CRYSTAL)) : saber.crystal());
    }

    private void inputChanged(Menu menu) {
        saveInputs(menu);
        var available = choices(menu);
        menu.selected = 0;
        String current = id(menu.inputs.get(SABER));
        for (int index = 0; index < available.size(); index++) {
            if (available.get(index).id().equals(current)) menu.selected = index;
        }
        render(menu);
    }

    private void render(Menu menu) {
        for (var entry : INPUT_LABELS.entrySet()) {
            var input = menu.inputs.get(entry.getKey());
            if (input == null) button(menu, entry.getKey(), Material.LIGHT_GRAY_STAINED_GLASS_PANE, entry.getValue());
            else menu.inventory.setItem(entry.getKey(), MenuItems.control(input.clone(), "saber-input"));
        }
        for (int slot = 14; slot <= 16; slot++) menu.inventory.clear(slot);
        MenuItems.fill(menu.inventory);
        var choices = choices(menu);
        button(menu, PREVIOUS, Material.ARROW, "previous");
        button(menu, NEXT, Material.ARROW, "next");
        button(menu, ENCHANT, Material.ENCHANTED_BOOK, "enchant", text("enchant-description"));
        button(menu, CLOSE, Material.BARRIER, "close");
        if (choices.isEmpty()) {
            button(menu, PREVIEW, Material.PAPER, menu.inputs.containsKey(SABER) ? "training" : "insert");
            button(menu, CONFIRM, Material.GRAY_DYE, "waiting");
            return;
        }
        var design = choices.get(menu.selected);
        var preview = plugin.items().create(design.id());
        preview.editMeta(meta -> {
            double damage = baseStat(meta, Attribute.ATTACK_DAMAGE, 1);
            double speed = baseStat(meta, Attribute.ATTACK_SPEED, 4);
            double percent = plugin.sabers().settings().throwCostPercent();
            var lore = new ArrayList<>(meta.lore() == null ? List.<Component>of() : meta.lore());
            lore.add(Component.empty());
            lore.add(text("damage", "value", number(damage)));
            lore.add(text("speed", "value", number(speed)));
            lore.add(text("throw", "value", number(percent)));
            lore.add(text("position", "current", Integer.toString(menu.selected + 1), "total", Integer.toString(choices.size())));
            meta.lore(lore);
        });
        menu.inventory.setItem(PREVIEW, MenuItems.control(preview, "saber-preview"));
        if (!menu.inputs.containsKey(SABER)) {
            var storage = menu.owner.getInventory().getStorageContents();
            int slot = 14;
            for (String part : designs.parts()) {
                var icon = plugin.items().create(part);
                boolean found = Arrays.stream(storage).anyMatch(item -> part.equals(id(item)));
                icon.editMeta(meta -> meta.lore(List.of(text(found ? "part-ready" : "part-missing"))));
                menu.inventory.setItem(slot++, MenuItems.control(icon, "saber-material"));
            }
        }
        button(menu, CONFIRM, Material.LIME_DYE, menu.inputs.containsKey(SABER) ? "apply" : "assemble");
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
                    var item = event.getCurrentItem();
                    int input = inputSlot(item);
                    if (insert(menu, input, item)) {
                        event.setCurrentItem(remainder(item));
                        inputChanged(menu);
                    }
                } else if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) event.setCancelled(true);
                return;
            }
            if (slot < 0) return;
            event.setCancelled(true);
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
            if (slot == PREVIOUS || slot == NEXT) {
                var choices = choices(menu);
                if (!choices.isEmpty()) {
                    menu.selected = Math.floorMod(menu.selected + (slot == NEXT ? 1 : -1), choices.size());
                    render(menu);
                }
            } else if (slot == CONFIRM) confirm(menu);
            else if (slot == ENCHANT) later(menu, () -> openAnvil(menu));
            else if (slot == CLOSE) later(menu, player::closeInventory);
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

    private void later(Menu menu, Runnable action) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (menu.owner.getOpenInventory().getTopInventory() == menu.inventory) action.run();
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

    private void confirm(Menu menu) {
        var choices = choices(menu);
        if (choices.isEmpty()) return;
        var design = choices.get(menu.selected);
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
            if (source.id().equals(design.id())) return;
            target = plugin.enchantments().restyleSaber(original, source.id(), design.id());
            if (!source.crystal().equals(design.crystal())) returnedCrystal = plugin.items().create(source.crystal());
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
        if (event.getInventory().getHolder() instanceof Menu menu
                && menus.remove(menu.owner.getUniqueId(), menu)) {
            menu.inputs.values().forEach(item -> give(menu.owner, item));
            menu.inputs.clear();
            saveInputs(menu);
        }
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
