package net.mandomc.integrations.weapons;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

/** Optional bridge to the pinned vendor's public API. No vendor implementation or weapon state is copied. */
public final class WeaponMechanicsItems {
    private Method weapon;
    private Method ammo;

    private static final org.bukkit.NamespacedKey TITLE = new org.bukkit.NamespacedKey("weaponmechanics", "weapon-title");
    private static final org.bukkit.NamespacedKey FIRE_MODE = new org.bukkit.NamespacedKey("weaponmechanics", "selective-fire");
    private static final java.util.Map<String, String> BREAKOUT_GUNS = java.util.Map.of(
            "Westar35", "westar35", "Galaar15", "galaar15", "IB94", "ib94", "AmbanRifle", "amban");

    /** Refresh changed vendor presentation and retired fire modes without regenerating loaded weapons. */
    public static boolean refreshPresentation(net.mandomc.gameplay.items.ItemCatalog items, ItemStack stack) {
        if (stack == null || stack.getType() != org.bukkit.Material.DIAMOND_HOE) return false;
        var title = stack.getPersistentDataContainer().get(TITLE, org.bukkit.persistence.PersistentDataType.STRING);
        if ("EE3".equals(title)) {
            var mode = stack.getPersistentDataContainer().get(FIRE_MODE, org.bukkit.persistence.PersistentDataType.INTEGER);
            if (!Integer.valueOf(2).equals(mode)) return false;
            return stack.editPersistentDataContainer(data -> data.set(FIRE_MODE, org.bukkit.persistence.PersistentDataType.INTEGER, 1));
        }
        if ("A280".equals(title) || "TwilekA280".equals(title)) {
            var meta = stack.getItemMeta();
            if (meta.lore() == null) return false;
            var updated = meta.lore().stream().map(line -> line.replaceText(replacement -> replacement
                    .matchLiteral("Capable of semi and fully-automatic fire.").replacement("Fires a three-shot burst."))).toList();
            if (updated.equals(meta.lore())) return false;
            meta.lore(updated);
            stack.setItemMeta(meta);
            return true;
        }
        String id = title == null ? null : BREAKOUT_GUNS.get(title);
        if (id == null) return false;
        var meta = stack.getItemMeta();
        var lore = meta.lore();
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        if (lore == null || lore.isEmpty() || !plain.serialize(lore.getFirst()).equals(
                plain.serialize(items.badges("uncommon", "weapons")))) return false;
        var template = items.create(id).getItemMeta();
        var updated = new java.util.ArrayList<>(lore);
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
