package net.mandomc.integrations.weapons;

import java.lang.reflect.Method;
import java.util.*;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.blasters.BlasterHeat;
import net.mandomc.gameplay.blasters.HeatGauge;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public final class BlasterCooling implements Listener {
    private static final NamespacedKey TITLE = new NamespacedKey("weaponmechanics", "weapon-title");
    private static final NamespacedKey HEAT = new NamespacedKey("mandomc", "blaster_heat");
    private final Map<String, Integer> capacities = new HashMap<>();
    private final Set<UUID> displaying = new HashSet<>();
    private final MandoPlugin plugin;

    private final HeatGauge gauge;

    @FunctionalInterface
    public interface ShotView { void fired(Player player, boolean mainHand, ItemStack stack); }

    public BlasterCooling(MandoPlugin plugin, HeatGauge gauge, ConfigurationSection config, ShotView view) throws ReflectiveOperationException {
        this.plugin = plugin;
        this.gauge = gauge;
        for (var id : config.getKeys(false)) {
            int shots = config.getInt(id);
            if (shots < 1 || shots > 100) throw new IllegalArgumentException("Invalid shots-to-overheat for " + id);
            capacities.put(id, shots);
        }
        var manager = plugin.getServer().getPluginManager();
        var loader = Objects.requireNonNull(manager.getPlugin("WeaponMechanics")).getClass().getClassLoader();
        String prefix = "me.deecaad.weaponmechanics.weapon.weaponevents.";
        var weapon = loader.loadClass(prefix + "WeaponEvent");
        Method shooter = weapon.getMethod("getShooter");
        Method mainHand = weapon.getMethod("isMainHand");
        Method stack = weapon.getMethod("getWeaponStack");
        Method title = weapon.getMethod("getWeaponTitle");
        for (String name : List.of("WeaponPreShootEvent", "PrepareWeaponShootEvent", "WeaponPostShootEvent")) {
            boolean fired = name.equals("WeaponPostShootEvent");
            var type = loader.loadClass(prefix + name).asSubclass(Event.class);
            manager.registerEvent(type, this, fired ? EventPriority.MONITOR : EventPriority.HIGHEST, (listener, event) -> {
                try {
                    if (!(shooter.invoke(event) instanceof Player player)) return;
                    var capacity = capacities.get((String) title.invoke(event));
                    if (capacity == null) return;
                    var item = (ItemStack) stack.invoke(event);
                    long now = BlasterHeat.now();
                    var heat = read(item);
                    if (fired) {
                        write(item, heat.fire(now, capacity));
                        displaying.add(player.getUniqueId());
                        if (item != null) view.fired(player, (boolean) mainHand.invoke(event), item);
                    } else if (!heat.canFire(now)) {
                        ((Cancellable) event).setCancelled(true);
                    }
                } catch (ReflectiveOperationException error) {
                    throw new EventException(error);
                }
            }, plugin, true);
        }
        manager.registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::draw, 1, 1);
    }

    private boolean blaster(ItemStack item) {
        return !item.isEmpty() && capacities.containsKey(item.getPersistentDataContainer().get(TITLE, PersistentDataType.STRING));
    }

    private ItemStack selected(Player player) {
        var inventory = player.getInventory();
        var main = inventory.getItemInMainHand();
        if (blaster(main)) return main;
        var off = inventory.getItemInOffHand();
        return blaster(off) ? off : null;
    }

    private static BlasterHeat read(ItemStack item) {
        var data = item.getPersistentDataContainer().get(HEAT, PersistentDataType.LONG_ARRAY);
        var phases = BlasterHeat.Phase.values();
        if (data == null || data.length != 3 || data[0] < 0 || data[0] >= phases.length
                || data[2] < 0 || data[2] > BlasterHeat.MAX) return BlasterHeat.COLD;
        return new BlasterHeat(phases[(int)data[0]], data[1], (int)data[2]);
    }

    private static void write(ItemStack item, BlasterHeat state) {
        item.editPersistentDataContainer(data -> {
            if (state.equals(BlasterHeat.COLD)) data.remove(HEAT);
            else data.set(HEAT, PersistentDataType.LONG_ARRAY, new long[]{state.phase().ordinal(), state.since(), state.stored()});
        });
    }

    @EventHandler public void equipped(io.papermc.paper.event.entity.EntityEquipmentChangedEvent event) {
        if (event.getEntity() instanceof Player p && event.getEquipmentChanges().values().stream()
                .anyMatch(change -> change.newItem().getPersistentDataContainer().has(HEAT))) displaying.add(p.getUniqueId());
    }

    private void draw() {
        long now = BlasterHeat.now();
        displaying.removeIf(id -> {
            var player = Bukkit.getPlayer(id);
            if (player == null || (plugin.vehicles() != null && !plugin.vehicles().mayShoot(player))) return true;
            var item = selected(player);
            if (item == null) {
                player.sendActionBar(net.kyori.adventure.text.Component.empty());
                return true;
            }
            var heat = read(item);
            player.sendActionBar(gauge.display(heat, now));
            return heat.remaining(now) == 0;
        });
    }

    public void vent(Player player) {
        if (player.isDead() || player.getGameMode() == org.bukkit.GameMode.SPECTATOR) return;
        if (plugin.vehicleCannons() != null && plugin.vehicleCannons().vent(player)) return;
        if (plugin.vehicles() != null && !plugin.vehicles().mayShoot(player)) return;
        var item = selected(player);
        if (item == null) return;
        var heat = read(item);
        var next = heat.vent(BlasterHeat.now());
        if (!heat.equals(next)) {
            write(item, next);
            displaying.add(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void drop(PlayerDropItemEvent event) {
        var player = event.getPlayer();
        if (blaster(event.getItemDrop().getItemStack()) || blaster(player.getInventory().getItemInOffHand())
                || (plugin.vehicleCannons() != null && plugin.vehicleCannons().hasHotCannon(player))) {
            event.setCancelled(true);
            // Paper restores the cancelled drop after event dispatch.
            Bukkit.getScheduler().runTask(plugin, () -> vent(player));
        }
    }

    @EventHandler public void quit(PlayerQuitEvent event) { displaying.remove(event.getPlayer().getUniqueId()); }
}
