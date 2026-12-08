package net.mandomc.gameplay.items;

import java.util.Set;
import net.mandomc.gameplay.tutorial.TutorialHandbook;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Refresh known presentation fields on older catalog stacks without replacing their other metadata. */
public final class ItemPresentationRefresh implements Listener {
    private final ItemCatalog items;
    private final TutorialHandbook handbook;

    public ItemPresentationRefresh(JavaPlugin plugin, ItemCatalog items) {
        this.items = items;
        handbook = new TutorialHandbook(plugin);
        new BanthaHideMaterials(plugin, items);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getServer().getOnlinePlayers().forEach(player -> refresh(player.getInventory()));
    }

    public static boolean refresh(ItemCatalog items, ItemStack item) {
        if (net.mandomc.integrations.weapons.WeaponMechanicsItems.refreshPresentation(items, item)) return true;
        if (BanthaHideMaterials.refresh(items, item)) return true;
        if (net.mandomc.gameplay.spawners.SpawnerItems.refresh(items,item)) return true;
        String id = items.identify(item);
        if ("bantha_hide".equals(id)) return false;
        if (items.refreshMaterialBadge(item)) return true;
        if (LegacyFacilityLore.affected(id)) {
            var meta = item.getItemMeta();
            var before = meta.lore();
            var after = LegacyFacilityLore.clean(before);
            if (after == before) return false;
            meta.lore(after);
            item.setItemMeta(meta);
            return true;
        }
        if (id != null && Set.of("speederbike", "xwing", "tiefighter", "uwing").contains(id)) {
            var meta = item.getItemMeta();
            var lore = meta.lore();
            if (lore == null || lore.isEmpty()) return false;
            var template = items.create(id).getItemMeta().lore();
            var updated = new java.util.ArrayList<>(lore);
            updated.set(0, template.getFirst());
            // Catalog lore starts with a badge, a blank line and the vehicle description.
            if (lore.size() > 2 && template.size() > 2) {
                var description = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                        .plainText().serialize(lore.get(2));
                if (description.equals("Aerial transport.") || description.equals("Surface transport.")) {
                    updated.set(2, template.get(2));
                }
            }
            if (updated.equals(lore)) return false;
            meta.lore(updated);
            item.setItemMeta(meta);
            return true;
        }
        if (id == null || !Set.of("massiff_ribs", "dewback_leg", "durasteel_wrench").contains(id)) return false;
        var template = items.create(id);
        var current = template.getItemMeta();
        var food = template.getData(io.papermc.paper.datacomponent.DataComponentTypes.FOOD);
        var meta = item.getItemMeta();
        if (java.util.Objects.equals(meta.lore(), current.lore())
                && java.util.Objects.equals(meta.getItemModel(), current.getItemModel())
                && java.util.Objects.equals(item.getData(io.papermc.paper.datacomponent.DataComponentTypes.FOOD), food)) return false;
        meta.lore(current.lore());
        meta.setItemModel(current.getItemModel());
        item.setItemMeta(meta);
        if (food != null) item.setData(io.papermc.paper.datacomponent.DataComponentTypes.FOOD, food);
        return true;
    }

    private void refresh(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            var item = inventory.getItem(slot);
            if (item != null && (handbook.refreshPages(item) || refresh(items, item))) inventory.setItem(slot, item);
        }
    }

    @EventHandler public void join(PlayerJoinEvent event) { refresh(event.getPlayer().getInventory()); }
    @EventHandler public void open(InventoryOpenEvent event) {
        if (!RecipeGuide.isMenu(event.getInventory())) refresh(event.getInventory());
        refresh(event.getPlayer().getInventory());
    }
    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void pickup(org.bukkit.event.entity.EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.Player)) return;
        var stack = event.getItem().getItemStack();
        if (handbook.refreshPages(stack) || net.mandomc.integrations.weapons.WeaponMechanicsItems.refreshPresentation(items, stack)
                || (LegacyFacilityLore.affected(items.identify(stack)) || items.material(stack) || net.mandomc.gameplay.spawners.SpawnerItems.known(items.identify(stack))) && refresh(items, stack))
            event.getItem().setItemStack(stack);
    }

}
