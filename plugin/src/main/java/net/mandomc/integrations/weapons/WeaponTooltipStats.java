package net.mandomc.integrations.weapons;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.items.ItemTooltip;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Read a new snapshot when WeaponMechanics publishes its loaded weapon registry, including after reload. */
public final class WeaponTooltipStats {
    public record Profile(double damage, int reloadTicks, List<String> ammo, boolean selectFire,
                          List<Component> authoredStats, List<Component> authoredActions) {}
    private final Plugin vendor;
    private Object registry;
    private volatile Map<String, Profile> profiles = Map.of();

    public WeaponTooltipStats(Plugin vendor) { this.vendor = vendor; }
    public Profile get(String title) { return title == null ? null : profiles.get(title); }

    public void onReload(org.bukkit.plugin.java.JavaPlugin plugin, org.bukkit.event.Listener listener, Runnable update) {
        if (vendor == null) return;
        try {
            var event = vendor.getClass().getClassLoader().loadClass("me.deecaad.core.events.QueueSerializerEvent")
                    .asSubclass(org.bukkit.event.Event.class);
            plugin.getServer().getPluginManager().registerEvent(event, listener, org.bukkit.event.EventPriority.MONITOR,
                    (ignored, queued) -> plugin.getServer().getScheduler().runTask(plugin, update), plugin);
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException("Missing WeaponMechanics configuration event", error);
        }
    }

    public void refresh() {
        if (vendor == null) return;
        try {
            Object config = vendor.getClass().getMethod("getWeaponConfigurations").invoke(vendor);
            if (config == registry) return;
            var loader = vendor.getClass().getClassLoader();
            var api = loader.loadClass("me.deecaad.core.file.Configuration");
            var ammoType = loader.loadClass("me.deecaad.weaponmechanics.weapon.reload.ammo.AmmoConfig");
            var ammoTitle = loader.loadClass("me.deecaad.weaponmechanics.weapon.reload.ammo.Ammo").getMethod("getAmmoTitle");
            var ammoList = ammoType.getMethod("getAmmunitions");
            var getObject = api.getMethod("getObject", String.class, Class.class);
            var getInt = api.getMethod("getInt", String.class);
            var getDouble = api.getMethod("getDouble", String.class);
            var has = api.getMethod("hasObject", String.class);
            var handler = vendor.getClass().getMethod("getWeaponHandler").invoke(vendor);
            if (handler == null) return;
            var info = handler.getClass().getMethod("getInfoHandler").invoke(handler);
            var titles = (List<?>) info.getClass().getMethod("getSortedWeaponList").invoke(info);
            var snapshot = new HashMap<String, Profile>();
            for (Object name : titles) {
                String title = (String) name;
                var ammo = getObject.invoke(config, title + ".Reload.Ammo", ammoType);
                var names = new ArrayList<String>();
                var stats = new ArrayList<Component>();
                var actions = new ArrayList<Component>();
                if (ammo != null) {
                    for (var type : (List<?>) ammoList.invoke(ammo))
                        names.add(((String) ammoTitle.invoke(type)).replace('_', ' '));
                } else {
                    var template = (ItemStack) getObject.invoke(config, title + ".Info.Weapon_Item", ItemStack.class);
                    var lore = template == null ? null : template.getItemMeta().lore();
                    if (lore != null) for (var line : lore) {
                        String value = PlainTextComponentSerializer.plainText().serialize(line).strip();
                        if (value.endsWith("] Vent")) actions.add(line);
                        else if (ItemTooltip.weaponStat(value)) stats.add(line);
                    }
                }
                snapshot.put(title, new Profile((double) getDouble.invoke(config, title + ".Damage.Base_Damage"),
                        (int) getInt.invoke(config, title + ".Reload.Reload_Duration"), List.copyOf(names),
                        (boolean) has.invoke(config, title + ".Shoot.Selective_Fire.Trigger"), List.copyOf(stats),
                        List.copyOf(actions)));
            }
            profiles = Map.copyOf(snapshot);
            registry = config;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot read WeaponMechanics tooltip values", error);
        }
    }
}
