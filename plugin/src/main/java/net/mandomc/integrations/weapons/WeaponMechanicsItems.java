package net.mandomc.integrations.weapons;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import static io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_NAME;

/** Optional bridge to the pinned vendor's public API. No vendor implementation or weapon state is copied. */
public final class WeaponMechanicsItems {
    private Method weapon;
    private Method ammo;

    private static final org.bukkit.NamespacedKey TITLE = new org.bukkit.NamespacedKey("weaponmechanics", "weapon-title");
    private static final org.bukkit.NamespacedKey FIRE_MODE = new org.bukkit.NamespacedKey("weaponmechanics", "selective-fire");
    private static final Set<Component> LEGACY_CYCLER_NAMES = Set.of(
            Component.text("Cycler Rifle", NamedTextColor.GREEN, TextDecoration.BOLD, TextDecoration.ITALIC),
            Component.text("Cycler Rifle", NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD, TextDecoration.ITALIC));
    private record BadgeChange(String catalogId, String previousTier) { }
    private static final java.util.Map<String, BadgeChange> BADGE_CHANGES = java.util.Map.of(
            "Westar35", new BadgeChange("westar35", "uncommon"),
            "Galaar15", new BadgeChange("galaar15", "uncommon"),
            "IB94", new BadgeChange("ib94", "uncommon"),
            "AmbanRifle", new BadgeChange("amban", "uncommon"),
            "A280", new BadgeChange("a280", "epic"),
            "TwilekA280", new BadgeChange("a280", "epic"),
            "RelbyV10", new BadgeChange("relby_v10", "rare"),
            "CyclerRifle", new BadgeChange("cycler_rifle", "rare"));

    /** Refresh changed vendor presentation and retired fire modes without regenerating loaded weapons. */
    public static boolean refreshPresentation(net.mandomc.gameplay.items.ItemCatalog items, ItemStack stack) {
        if (stack == null || stack.getType() != org.bukkit.Material.DIAMOND_HOE) return false;
        var title = stack.getPersistentDataContainer().get(TITLE, org.bukkit.persistence.PersistentDataType.STRING);
        boolean changed = refreshHeatLore(stack, title);
        if ("CyclerRifle".equals(title)
                && LEGACY_CYCLER_NAMES.contains(stack.getDataOrDefault(CUSTOM_NAME, Component.empty()).compact())) {
            stack.copyDataFrom(items.create("cycler_rifle"), CUSTOM_NAME::equals);
            changed = true;
        }
        if ("EE3".equals(title)) {
            var mode = stack.getPersistentDataContainer().get(FIRE_MODE, org.bukkit.persistence.PersistentDataType.INTEGER);
            if (!Integer.valueOf(2).equals(mode)) return changed;
            return stack.editPersistentDataContainer(data -> data.set(FIRE_MODE, org.bukkit.persistence.PersistentDataType.INTEGER, 1));
        }
        var change = title == null ? null : BADGE_CHANGES.get(title);
        if (change == null) return changed;
        var meta = stack.getItemMeta();
        var original = meta.lore();
        if (original == null || original.isEmpty()) return changed;
        var updated = new java.util.ArrayList<>(original);
        if (change.catalogId().equals("a280")) {
            updated.replaceAll(line -> line.replaceText(replacement -> replacement
                    .matchLiteral("Capable of semi and fully-automatic fire.").replacement("Fires a three-shot burst.")));
        }
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        if (!plain.serialize(original.getFirst()).equals(plain.serialize(items.badges(change.previousTier(), "weapons")))) {
            if (updated.equals(original)) return changed;
            meta.lore(updated);
            stack.setItemMeta(meta);
            return true;
        }
        var template = items.create(change.catalogId()).getItemMeta();
        updated.set(0, template.lore().getFirst());
        meta.lore(updated);
        if (meta.hasDisplayName() && template.hasDisplayName()
                && plain.serialize(meta.displayName()).equals(plain.serialize(template.displayName()))) {
            meta.displayName(template.displayName());
        }
        if (meta.hasItemName() && template.hasItemName()
                && plain.serialize(meta.itemName()).equals(plain.serialize(template.itemName()))) {
            meta.itemName(template.itemName());
        }
        stack.setItemMeta(meta);
        return true;
    }

    /** Replace retired vendor control lines, retaining player-added text, badges and the rest of the stack. */
    private static boolean refreshHeatLore(ItemStack stack, String title) {
        if (title == null) return false;
        var meta = stack.getItemMeta();
        var model = meta.getItemModel();
        if (model == null || !model.getNamespace().equals("mandomc") || !model.getKey().startsWith("blasters/")) return false;
        var original = meta.lore();
        if (original == null) return false;
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        if (original.stream().map(plain::serialize).noneMatch(line -> line.endsWith("] Reload") || line.startsWith("Takes "))) return false;
        var template = new WeaponMechanicsItems().generate("weapon", title).getItemMeta().lore();
        if (template == null) return false;
        int first = 0;
        while (first < template.size() && !plain.serialize(template.get(first)).startsWith("Damage ")) first++;
        if (first == template.size()) return false;
        var updated = new java.util.ArrayList<>(original);
        updated.removeIf(line -> {
            var text = plain.serialize(line);
            return text.endsWith("] Reload") || text.startsWith("Takes ");
        });
        while (!updated.isEmpty() && plain.serialize(updated.getLast()).isBlank()) updated.removeLast();
        updated.add(net.kyori.adventure.text.Component.empty());
        updated.addAll(template.subList(first, template.size()));
        meta.lore(updated);
        stack.setItemMeta(meta);
        return true;
    }

    /** Reload callbacks may mutate inventory; do not swap inventories while one is running. */
    public static boolean reloading(org.bukkit.entity.LivingEntity player) {
        var plugin = Bukkit.getPluginManager().getPlugin("WeaponMechanics");
        if (plugin == null || !plugin.isEnabled()) return false;
        try {
            var api = Class.forName("me.deecaad.weaponmechanics.WeaponMechanicsAPI", true, plugin.getClass().getClassLoader());
            return (boolean) api.getMethod("isReloading", org.bukkit.entity.LivingEntity.class).invoke(null, player);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot check active weapon reload", error); }
    }
    /** Cancel both vendor hand tasks before restoring an unrelated inventory. */
    public static void stopActions(org.bukkit.entity.LivingEntity player) {
        var plugin = Bukkit.getPluginManager().getPlugin("WeaponMechanics");
        if (plugin == null || !plugin.isEnabled()) return;
        try {
            var wrapper = plugin.getClass().getMethod("getEntityWrapper", org.bukkit.entity.LivingEntity.class).invoke(plugin, player);
            if (wrapper == null) return;
            for (String hand : java.util.List.of("getMainHandData", "getOffHandData")) {
                var data = wrapper.getClass().getMethod(hand).invoke(wrapper);
                data.getClass().getMethod("cancelTasks").invoke(data);
            }
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot stop tutorial weapon tasks", error); }
    }
    public ItemStack generate(String kind, String id) {
        var plugin = Bukkit.getPluginManager().getPlugin("WeaponMechanics");
        if (plugin == null || !plugin.isEnabled()) throw new IllegalStateException("WeaponMechanics is unavailable");
        try {
            if (weapon == null) {
                var api = Class.forName("me.deecaad.weaponmechanics.WeaponMechanicsAPI", true,
                        plugin.getClass().getClassLoader());
                weapon = api.getMethod("generateWeapon", String.class);
                ammo = api.getMethod("generateAmmo", String.class, boolean.class);
            }
            var result = (ItemStack) (kind.equals("weapon") ? weapon.invoke(null, id) : ammo.invoke(null, id, false));
            if (result == null || result.getType().isAir()) throw new IllegalStateException("Unknown vendor item " + id);
            return result;
        } catch (ReflectiveOperationException error) {
            Throwable cause = error instanceof InvocationTargetException invocation ? invocation.getCause() : error;
            throw new IllegalStateException("Cannot generate WeaponMechanics " + kind + " " + id, cause);
        }
    }
}
