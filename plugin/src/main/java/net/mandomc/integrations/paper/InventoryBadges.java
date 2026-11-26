package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemLore;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemRarity;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCreativeInventoryAction;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetCursorItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.items.ItemCatalog;
import org.bukkit.Material;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.mandomc.gameplay.items.ItemTooltip;
import net.mandomc.gameplay.saber.SaberSettings;
import net.mandomc.integrations.weapons.WeaponTooltipStats;

/** Projects lore into each inventory view. Inspection state belongs to the viewer and never to the stack. */
public final class InventoryBadges extends PacketListenerAbstract implements Listener, AutoCloseable {
    private static final String GENERATED = "mandomc:inventory-badge";
    private static final String GENERATED_WITHOUT_LORE = "mandomc:inventory-badge/no-original-lore";
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private final Map<String, String> materialCategories;
    private final Map<ItemRarity, Map<String, Component>> vanillaBadges;
    private final ItemCatalog catalog;
    private final JavaPlugin plugin;
    private final InventoryItemTooltips tooltips;
    private final WeaponTooltipStats weapons;
    private final BlasterPoseView poses = new BlasterPoseView();
    private final Set<UUID> survivalViews = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Inspection> open = new ConcurrentHashMap<>();
    private record Inspection(int rawSlot, String identity) {}

    public InventoryBadges(JavaPlugin plugin, ItemCatalog items, ItemTooltip style, SaberSettings sabers,
                           Map<String, Integer> seats) {
        super(PacketListenerPriority.NORMAL);
        var categories = new HashMap<String, String>();
        for (Material material : Material.values()) {
            if (!material.isLegacy() && material.isItem()) categories.put(material.getKey().toString(), category(material));
        }
        materialCategories = Map.copyOf(categories);
        var byRarity = new EnumMap<ItemRarity, Map<String, Component>>(ItemRarity.class);
        var usedCategories = Set.copyOf(categories.values());
        for (ItemRarity rarity : ItemRarity.values()) {
            var rows = new HashMap<String, Component>();
            for (String category : usedCategories) {
                rows.put(category, items.badges(rarity.name().toLowerCase(Locale.ROOT), category));
            }
            byRarity.put(rarity, Map.copyOf(rows));
        }
        vanillaBadges = Map.copyOf(byRarity);
        this.plugin = plugin;
        catalog = items;
        weapons = new WeaponTooltipStats(plugin.getServer().getPluginManager().getPlugin("WeaponMechanics"));
        tooltips = new InventoryItemTooltips(style, weapons, sabers, seats);
        plugin.getServer().getScheduler().runTaskTimer(plugin, () ->
                plugin.getServer().getOnlinePlayers().forEach(poses::tick), 1, 1);
        weapons.onReload(plugin, this, () -> {
            weapons.refresh();
            plugin.getServer().getOnlinePlayers().forEach(Player::updateInventory);
        });
        plugin.getServer().getScheduler().runTask(plugin, weapons::refresh);
        plugin.getServer().getOnlinePlayers().forEach(p -> mode(p, p.getGameMode()));
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    public void fired(Player player, boolean mainHand, org.bukkit.inventory.ItemStack stack) {
        poses.fired(player, mainHand, stack);
    }

    private static String category(Material material) {
        String name = material.name();
        if (material == Material.ENCHANTED_BOOK) return "enchantment";
        if (name.endsWith("_SWORD") || name.endsWith("_SPEAR") || switch (material) {
            case BOW, CROSSBOW, TRIDENT, MACE -> true;
            default -> false;
        }) return "weapons";
        if (name.endsWith("_ARROW") || material == Material.ARROW) return "ammo";
        if (net.mandomc.gameplay.rules.SurvivalRules.armorMaterial(material) || switch (material) {
            case SHIELD, ELYTRA, TURTLE_HELMET -> true;
            default -> false;
        }) return "armor";
        if (name.endsWith("_BOAT") || name.endsWith("_RAFT") || name.endsWith("MINECART")) return "vehicles";
        if (name.endsWith("_INGOT") || name.endsWith("_NUGGET") || name.startsWith("RAW_") && !material.isBlock()) return "metals";
        if (material.isEdible() || name.endsWith("POTION") || name.endsWith("STEW")) return "consumables";
        if (material.getMaxDurability() > 0) return "tools";
        if (name.endsWith("_KEY")) return "keys";
        if (material.isBlock()) return "blocks";
        return "materials";
    }

    private static boolean hidden(ItemStack stack) {
        return stack.isEmpty() || stack.getComponent(ComponentTypes.TOOLTIP_DISPLAY)
                .filter(d -> d.isHideTooltip() || d.getHiddenComponents().contains(ComponentTypes.LORE)).isPresent();
    }

    private record Header(Component badge, boolean existing, String id,
                          com.github.retrooper.packetevents.protocol.nbt.NBTCompound tags) {}

    private Header header(ItemStack stack, List<Component> lore) {
        var tags = stack.getComponent(ComponentTypes.CUSTOM_DATA)
                .map(data -> data.getCompoundTagOrNull("PublicBukkitValues")).orElse(null);
        if (tags != null && tags.getStringTagValueOrNull("mandomc:menu_control") != null) return null;
        var snapshot = catalog.tooltipCatalog();
        String id = tags == null ? null : tags.getStringTagValueOrNull("mandomc:item_id");
        if (!lore.isEmpty() && snapshot.rows().contains(PLAIN.serialize(lore.getFirst())))
            return new Header(lore.getFirst(), true, id, tags);
        Component badge = id == null ? null : snapshot.badges().get(id);
        if (badge == null) {
            var rarity = stack.getComponentOr(ComponentTypes.RARITY, ItemRarity.COMMON);
            String category = materialCategories.getOrDefault(stack.getType().getName().toString(), "materials");
            badge = vanillaBadges.get(rarity).get(category);
        }
        return new Header(badge, false, id, tags);
    }

    private InventoryItemTooltips.Layout layout(ItemStack stack, Header header, List<Component> lore, boolean personal) {
        return tooltips.describe(stack, header.id(), header.tags(), header.badge(),
                header.existing() ? lore.subList(1, lore.size()) : lore, personal);
    }

    private ItemStack present(ItemStack stack, UUID player, int rawSlot) {
        return poses.present(player, rawSlot, tooltip(stack, player, rawSlot));
    }

    private ItemStack tooltip(ItemStack stack, UUID player, int rawSlot) {
        if (hidden(stack)) return stack;
        var original = stack.getComponent(ComponentTypes.LORE);
        var lore = original.orElse(ItemLore.EMPTY).getLines();
        if (!lore.isEmpty() && generated(lore.getFirst())) return stack;
        Header header = header(stack, lore);
        if (header == null) return stack;
        if (player != null && survivalViews.contains(player)) {
            boolean personal = rawSlot >= 5 && rawSlot <= 45;
            var details = layout(stack, header, lore, personal);
            if (details != null) {
                var inspected = open.get(player);
                boolean full = !personal || (inspected != null && inspected.rawSlot() == rawSlot
                        && inspected.identity().equals(details.identity()));
                return details.apply(stack, full);
            }
        }
        if (header.existing()) return stack;
        var lines = new ArrayList<Component>(lore.size() + 1);
        lines.add(header.badge().insertion(original.isPresent() ? GENERATED : GENERATED_WITHOUT_LORE));
        lines.addAll(lore);
        var decorated = stack.copy();
        decorated.setComponent(ComponentTypes.LORE, new ItemLore(lines));
        return decorated;
    }

    private void mode(Player player, GameMode mode) {
        var id = player.getUniqueId();
        open.remove(id);
        if (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE) survivalViews.add(id);
        else survivalViews.remove(id);
    }

    @EventHandler public void join(PlayerJoinEvent event) {
        weapons.refresh();
        mode(event.getPlayer(), event.getPlayer().getGameMode());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void gameMode(PlayerGameModeChangeEvent event) {
        mode(event.getPlayer(), event.getNewGameMode());
        sync(event.getPlayer());
    }
    @EventHandler public void quit(PlayerQuitEvent event) {
        var id = event.getPlayer().getUniqueId();
        open.remove(id);
        survivalViews.remove(id);
        poses.forget(id);
    }

    // Consume the read-only gesture before MechanicsCore's normal crafting-transfer and reload handlers.
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void inspect(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !survivalViews.contains(player.getUniqueId())) return;
        if (event.getClick() != ClickType.SHIFT_RIGHT || event.getView().getType() != InventoryType.CRAFTING
                || !player.getInventory().equals(event.getClickedInventory()) || !event.getCursor().isEmpty()) {
            reset(player);
            return;
        }
        var item = event.getCurrentItem();
        if (item == null || item.isEmpty()) return;
        var stack = SpigotConversionUtil.fromBukkitItemStack(item);
        if (hidden(stack)) return;
        var lore = stack.getComponentOr(ComponentTypes.LORE, ItemLore.EMPTY).getLines();
        Header header = header(stack, lore);
        if (header == null) return;
        var details = layout(stack, header, lore, true);
        if (details == null || !details.view().hasDetails()) { reset(player); return; }
        event.setCancelled(true);
        var selection = new Inspection(event.getRawSlot(), details.identity());
        var id = player.getUniqueId();
        if (!open.remove(id, selection)) open.put(id, selection);
        sync(player);
    }

    private void sync(Player p) {
        plugin.getServer().getScheduler().runTask(plugin, () -> { if (p.isOnline()) p.updateInventory(); });
    }
    private void reset(Player p) { if (open.remove(p.getUniqueId()) != null) sync(p); }
    @EventHandler public void closeInventory(InventoryCloseEvent e) { if (e.getPlayer() instanceof Player p) reset(p); }
    @EventHandler public void drag(InventoryDragEvent e) { if (e.getWhoClicked() instanceof Player p) reset(p); }
    @EventHandler public void openInventory(InventoryOpenEvent e) { open.remove(e.getPlayer().getUniqueId()); }

    static int rawInventorySlot(int slot) {
        if (slot >= 0 && slot <= 8) return 36 + slot;
        if (slot >= 9 && slot <= 35) return slot;
        if (slot >= 36 && slot <= 39) return 44 - slot;
        return slot == 40 ? 45 : -1;
    }

    @Override public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled()) return;
        var type = event.getPacketType();
        UUID player = event.getUser().getUUID();
        if (type == PacketType.Play.Server.SET_SLOT) {
            var packet = new WrapperPlayServerSetSlot(event);
            var view = present(packet.getItem(), player, packet.getWindowId() == 0 ? packet.getSlot() : -1);
            if (view != packet.getItem()) { packet.setItem(view); event.markForReEncode(true); }
        } else if (type == PacketType.Play.Server.WINDOW_ITEMS) {
            var packet = new WrapperPlayServerWindowItems(event);
            var view = new ArrayList<ItemStack>(packet.getItems().size());
            boolean changed = false;
            for (var stack : packet.getItems()) {
                var decorated = present(stack, player, packet.getWindowId() == 0 ? view.size() : -1);
                view.add(decorated);
                changed |= decorated != stack;
            }
            var carried = packet.getCarriedItem().orElse(ItemStack.EMPTY);
            var decoratedCursor = present(carried, player, -1);
            if (changed || decoratedCursor != carried) {
                packet.setItems(view);
                if (decoratedCursor != carried) packet.setCarriedItem(decoratedCursor);
                event.markForReEncode(true);
            }
        } else if (type == PacketType.Play.Server.SET_PLAYER_INVENTORY) {
            var packet = new WrapperPlayServerSetPlayerInventory(event);
            var view = present(packet.getStack(), player, rawInventorySlot(packet.getSlot()));
            if (view != packet.getStack()) { packet.setStack(view); event.markForReEncode(true); }
        } else if (type == PacketType.Play.Server.SET_CURSOR_ITEM) {
            var packet = new WrapperPlayServerSetCursorItem(event);
            var view = present(packet.getStack(), player, -1);
            if (view != packet.getStack()) { packet.setStack(view); event.markForReEncode(true); }
        }
    }

    private static boolean generated(Component line) {
        return GENERATED.equals(line.insertion()) || GENERATED_WITHOUT_LORE.equals(line.insertion());
    }

    @Override public void onPacketReceive(PacketReceiveEvent event) {
        if (event.isCancelled() || event.getPacketType() != PacketType.Play.Client.CREATIVE_INVENTORY_ACTION) return;
        var packet = new WrapperPlayClientCreativeInventoryAction(event);
        var stack = poses.restore(packet.getItemStack());
        if (stack != packet.getItemStack()) { packet.setItemStack(stack); event.markForReEncode(true); }
        List<Component> lore = stack.getComponentOr(ComponentTypes.LORE, ItemLore.EMPTY).getLines();
        if (lore.isEmpty() || !generated(lore.getFirst())) return;
        var original = stack.copy();
        if (GENERATED_WITHOUT_LORE.equals(lore.getFirst().insertion())) original.unsetComponent(ComponentTypes.LORE);
        else original.setComponent(ComponentTypes.LORE, new ItemLore(List.copyOf(lore.subList(1, lore.size()))));
        packet.setItemStack(original);
        event.markForReEncode(true);
    }

    @Override public void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
    }
}
