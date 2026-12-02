package net.mandomc.integrations.mobs;

import java.lang.reflect.Method;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;

/** Public API boundary for the pinned MythicMobs version; Mythic owns AI and entity lifecycle; encounters use configured base stats. */
public final class MythicMobAccess {
    public static final Set<String> TYPES = Set.of("TuskenRaiderSniper", "TuskenRaiderMelee", "Bantha", "Dewback", "Massiff");
    private static final Set<String> COMBAT_FACTIONS = Set.of("Hutts", "Tusken", "BeskarDefenders");
    private final Object api;
    private final Method spawn;
    private final Method active;
    private final Method type;
    private final Method faction;
    private final Method level;
    private final Method remove;
    private final Method persist;
    private final Object never;

    public MythicMobAccess() throws ReflectiveOperationException {
        var vendor = Bukkit.getPluginManager().getPlugin("MythicMobs");
        if (vendor == null || !vendor.isEnabled() || !Bukkit.getPluginManager().isPluginEnabled("ModelEngine")) {
            throw new IllegalStateException("Sandy mobs require MythicMobs and ModelEngine");
        }
        api = vendor.getClass().getMethod("getAPIHelper").invoke(vendor);
        spawn = api.getClass().getMethod("spawnMythicMob", String.class, Location.class, int.class);
        active = api.getClass().getMethod("getMythicMobInstance", Entity.class);
        var activeType = Class.forName("io.lumine.mythic.core.mobs.ActiveMob", true, vendor.getClass().getClassLoader());
        type = activeType.getMethod("getMobType");
        faction = activeType.getMethod("getFaction");
        level = activeType.getMethod("getLevel");
        remove = activeType.getMethod("remove");
        var mode=Class.forName("io.lumine.mythic.core.mobs.DespawnMode",true,vendor.getClass().getClassLoader());
        persist=activeType.getMethod("setDespawnMode",mode);never=mode.getField("NEVER").get(null);
        var definition = api.getClass().getMethod("getMythicMob", String.class);
        for (String id : TYPES) {
            if (definition.invoke(api, id) == null) throw new IllegalStateException("Missing MythicMobs definition: " + id);
        }
        var owner = org.bukkit.plugin.java.JavaPlugin.getProvidingPlugin(MythicMobAccess.class);
        if (org.bukkit.event.HandlerList.getRegisteredListeners(owner).stream()
                .noneMatch(listener -> listener.getListener() instanceof MobBaseStats)) {
            new MobBaseStats(owner, this, vendor, api, active, activeType);
            new SafezoneMobs(owner, vendor, api, active, activeType, this);
        }

    }

    public java.util.List<String> dropDefinitions(String id) throws ReflectiveOperationException {
        var definition = api.getClass().getMethod("getMythicMob", String.class);
        Object mob = definition.invoke(api, id);
        if (mob == null) return java.util.List.of();
        var getConfig = definition.getReturnType().getMethod("getConfig");
        Object rows = getConfig.getReturnType().getMethod("getStringList", String.class)
                .invoke(getConfig.invoke(mob), "Drops");
        return ((java.util.List<?>) rows).stream().map(String.class::cast).toList();
    }

    public LivingEntity spawn(String id, Location location, int mobLevel) {
        try {
            return (LivingEntity) spawn.invoke(api, id, location, MobBaseStats.TYPES.contains(id) ? 1 : mobLevel);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot spawn Mythic mob " + id, error);
        }
    }

    public String type(Entity entity) {
        try {
            Object mob = active.invoke(api, entity);
            return mob == null ? "" : (String) type.invoke(mob);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot identify Mythic mob", error);
        }
    }

    String faction(Entity entity) {
        if (entity == null) return "";
        try {
            Object mob = active.invoke(api, entity);
            return mob == null ? "" : java.util.Objects.toString(faction.invoke(mob), "");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot identify Mythic mob faction", error);
        }
    }

    public boolean rivals(Entity source, Entity target) {
        return source instanceof Mob && target instanceof Mob && rivalFactions(faction(source), faction(target));
    }

    static boolean rivalFactions(String source, String target) {
        return !source.equals(target) && COMBAT_FACTIONS.contains(source) && COMBAT_FACTIONS.contains(target);
    }

    public boolean blocksFactionHit(Entity source, Entity target) {
        if (!(source instanceof Mob) || !(target instanceof Mob) || source.equals(target)) return false;
        String attacker = faction(source);
        if (!COMBAT_FACTIONS.contains(attacker)) return false;
        String victim = faction(target);
        return !victim.isEmpty() && !rivalFactions(attacker, victim);
    }

    public int level(Entity entity) {
        try {
            Object mob = active.invoke(api, entity);
            return mob == null ? 1 : ((Number) level.invoke(mob)).intValue();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot read Mythic mob level", error);
        }
    }

    public void persist(Entity entity) {
        try {var mob=active.invoke(api,entity);if(mob!=null)persist.invoke(mob,never);}
        catch(ReflectiveOperationException error){throw new IllegalStateException("Cannot persist dungeon mob",error);}
    }

    public void remove(Entity entity) {
        try {
            Object mob = active.invoke(api, entity);
            if (mob != null) remove.invoke(mob);
            else entity.remove();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot remove Mythic mob", error);
        }
    }

    public boolean managed(Entity entity) {
        return TYPES.contains(type(entity));
    }
}
