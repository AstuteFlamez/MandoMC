package net.mandomc.integrations.weapons;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.SwingAnimation;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.GameMode;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Only the selected player's blaster may start an action. The vendor continues to own its state. */
public final class BlasterHands implements Listener {
    private static final NamespacedKey TITLE = new NamespacedKey("weaponmechanics", "weapon-title");
    private static final SwingAnimation NO_ATTACK_SWING = SwingAnimation.swingAnimation()
            .type(SwingAnimation.Animation.NONE).duration(0).build();
    private final Set<String> catalogBlasters = new HashSet<>();
    private final Object vendor;
    private final Method tryReload;
    private final Method wrapper;
    private final Method offHand;
    private final Method cancelTasks;

    public BlasterHands(JavaPlugin plugin, ConfigurationSection externalItems) throws ReflectiveOperationException {
        for (var id : externalItems.getKeys(false)) {
            if ("weapon".equals(externalItems.getString(id + ".kind"))) {
                catalogBlasters.add(externalItems.getString(id + ".vendor-id", ""));
            }
        }
        var manager = plugin.getServer().getPluginManager();
        vendor = java.util.Objects.requireNonNull(manager.getPlugin("WeaponMechanics"));
        var loader = vendor.getClass().getClassLoader();
        tryReload = loader.loadClass("me.deecaad.weaponmechanics.WeaponMechanicsAPI")
                .getMethod("tryReload", org.bukkit.entity.LivingEntity.class);
        wrapper = vendor.getClass().getMethod("getEntityWrapper", org.bukkit.entity.LivingEntity.class);
        offHand = wrapper.getReturnType().getMethod("getOffHandData");
        cancelTasks = offHand.getReturnType().getMethod("cancelTasks", boolean.class);

        String prefix = "me.deecaad.weaponmechanics.weapon.weaponevents.";
        var base = loader.loadClass(prefix + "WeaponEvent");
        var generated = loader.loadClass(prefix + "WeaponGenerateEvent").asSubclass(Event.class);
        var weaponStack = base.getMethod("getWeaponStack");
        manager.registerEvent(generated, this, EventPriority.NORMAL, (listener, event) -> {
            try {
                suppressAttackSwing((ItemStack) weaponStack.invoke(event));
            } catch (ReflectiveOperationException error) {
                throw new org.bukkit.event.EventException(error);
            }
        }, plugin);
        var shooter = base.getMethod("getShooter");
        var slot = base.getMethod("getHand");
        for (String name : new String[]{"WeaponPreShootEvent", "WeaponPreReloadEvent", "WeaponScopeEvent",
                "WeaponSelectiveFireChangeEvent"}) {
            var type = loader.loadClass(prefix + name).asSubclass(Event.class);
            Method scope = name.equals("WeaponScopeEvent") ? type.getMethod("getScopeType") : null;
            manager.registerEvent(type, this, EventPriority.LOWEST, (listener, event) -> {
                try {
                    if (slot.invoke(event) == EquipmentSlot.OFF_HAND && shooter.invoke(event) instanceof Player player
                            && bothBlasters(player) && (scope == null || !scope.invoke(event).toString().equals("OUT"))) {
                        ((Cancellable) event).setCancelled(true);
                    }
                } catch (ReflectiveOperationException error) {
                    throw new org.bukkit.event.EventException(error);
                }
            }, plugin, true);
        }
        manager.registerEvents(this, plugin);
    }

    private boolean blaster(ItemStack stack) {
        String title = stack.getPersistentDataContainer().get(TITLE, PersistentDataType.STRING);
        if (title == null) return false;
        if (catalogBlasters.contains(title)) return true;
        var model = stack.getItemMeta().getItemModel();
        return model != null && model.getNamespace().equals("mandomc") && model.getKey().startsWith("blasters/");
    }

    private boolean bothBlasters(Player player) {
        var inventory = player.getInventory();
        return blaster(inventory.getItemInMainHand()) && blaster(inventory.getItemInOffHand());
    }

    public boolean suppressAttackSwing(ItemStack stack) {
        if (!blaster(stack) || NO_ATTACK_SWING.equals(stack.getData(DataComponentTypes.ATTACK_ANIMATION))) return false;
        stack.setData(DataComponentTypes.ATTACK_ANIMATION, NO_ATTACK_SWING);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void useOnBlock(PlayerInteractEvent event) {
        // WeaponMechanics handles aiming at NORMAL. Suppress only the clicked hand's vanilla tool action.
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getItem() != null && blaster(event.getItem())) {
            event.setUseItemInHand(Event.Result.DENY);
        }
    }

    /** Paper raises no item-drop event when the selected slot is empty. */
    public void reloadWithEmptyMain(Player player) {
        var inventory = player.getInventory();
        if (player.isDead() || player.getGameMode() == GameMode.SPECTATOR || !inventory.getItemInMainHand().isEmpty()
                || !blaster(inventory.getItemInOffHand())) return;
        try {
            tryReload.invoke(null, player);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot reload the offhand blaster", error);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void equipment(EntityEquipmentChangedEvent event) throws ReflectiveOperationException {
        if (!(event.getEntity() instanceof Player player)) return;
        // A saved blaster may predate the component. Update the equipped stack in place to preserve its magazine.
        var inventory = player.getInventory();
        for (var slot : event.getEquipmentChanges().keySet()) {
            if (slot != EquipmentSlot.HAND && slot != EquipmentSlot.OFF_HAND) continue;
            var item = inventory.getItem(slot);
            if (suppressAttackSwing(item)) inventory.setItem(slot, item);
        }
        var change = event.getEquipmentChanges().get(EquipmentSlot.HAND);
        if (change != null && !blaster(change.oldItem()) && bothBlasters(player)) {
            // Refresh the equipped skin as well as cancelling its burst, reload and zoom.
            cancelTasks.invoke(offHand.invoke(wrapper.invoke(vendor, player)), true);
        }
    }
}
