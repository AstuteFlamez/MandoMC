package net.mandomc.integrations.mobs;

import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.mobs.HerdAge;
import net.mandomc.gameplay.mobs.SandySpawns;
import net.mandomc.gameplay.spawners.MobSpawners;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Tameable;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/** Adds one matching cage to Mythic's death loot on a successful wild encounter roll. */
public final class WildSpawnerDrops {
    private static final NamespacedKey ROLLED = new NamespacedKey("mandomc", "wild_spawner_drop_rolled");

    private WildSpawnerDrops() { }

    public static double chance(ConfigurationSection config) {
        Object value = config.get("wild-drop-chance", 0.01);
        if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())
                || number.doubleValue() < 0 || number.doubleValue() > 1) {
            throw new IllegalArgumentException("mobs/spawners.yml: wild-drop-chance must be between 0 and 1");
        }
        return number.doubleValue();
    }

    @SuppressWarnings("unchecked")
    public static void register(MandoPlugin plugin, Listener owner, ConfigurationSection config)
            throws ReflectiveOperationException {
        double chance = chance(config);
        var itemsByMob = new HashMap<String, String>();
        MobSpawners.TYPES.forEach((item, mob) -> itemsByMob.put(mob, item));
        var vendor = Bukkit.getPluginManager().getPlugin("MythicMobs");
        var death = Class.forName("io.lumine.mythic.bukkit.events.MythicMobDeathEvent", true,
                vendor.getClass().getClassLoader()).asSubclass(Event.class);
        var getEntity = death.getMethod("getEntity");
        var getMobType = death.getMethod("getMobType");
        var getName = getMobType.getReturnType().getMethod("getInternalName");
        var getDrops = death.getMethod("getDrops");
        Bukkit.getPluginManager().registerEvent(death, owner, EventPriority.HIGH, (listener, event) -> {
            try {
                var entity = (LivingEntity) getEntity.invoke(event);
                if (!SandySpawns.isWildEncounter(entity) || (!entity.isDead() && entity.getHealth() > 0)
                        || (entity instanceof Tameable animal && animal.isTamed())) return;
                String mob = (String) getName.invoke(getMobType.invoke(event));
                String item = itemsByMob.get(JawaMobs.lootType(mob));
                var data = entity.getPersistentDataContainer();
                if (item == null || (HerdAge.herd(mob) && HerdAge.baby(entity)) || data.has(ROLLED)) return;
                data.set(ROLLED, PersistentDataType.BYTE, (byte) 1);
                if (ThreadLocalRandom.current().nextDouble() < chance) {
                    ((List<ItemStack>) getDrops.invoke(event)).add(plugin.items().create(item));
                }
            } catch (ReflectiveOperationException error) {
                throw new EventException(error, "Could not add wild spawner death loot");
            }
        }, plugin);
    }
}
