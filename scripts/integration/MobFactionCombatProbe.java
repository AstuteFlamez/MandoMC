package net.mandomc.verification;

import io.lumine.mythic.bukkit.MythicBukkit;
import io.lumine.mythic.core.mobs.DespawnMode;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.mandomc.integrations.mobs.MythicMobAccess;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Runs on disposable Paper with the deployed MythicMobs definitions. */
public final class MobFactionCombatProbe extends JavaPlugin implements Listener {
    private final List<Entity> entities = new ArrayList<>();
    private final Map<Mob, Mob> matchups = new LinkedHashMap<>();
    private final Map<Mob, String> names = new LinkedHashMap<>();
    private final Map<Mob, List<Entity>> hits = new LinkedHashMap<>();
    private World world;
    private int checks;
    private int failures;

    @Override
    public void onEnable() {
        Bukkit.getPluginManager().registerEvents(this, this);
        later(160, this::begin);
    }

    private void begin() throws Exception {
        world = Bukkit.getWorld(NamespacedKey.minecraft("overworld"));
        var mythic = new MythicMobAccess();
        var beskar = beskarCombat(mythic);
        var addGuard = beskar.getClass().getDeclaredMethod("add", Mob.class, String.class);
        addGuard.setAccessible(true);
        var tickGuard = beskar.getClass().getDeclaredMethod("tick");
        tickGuard.setAccessible(true);
        int arena = 0;
        for (String type : List.of("BobaFett", "Bossk", "Rancor", "GamorreanGuard", "QuarrenGuard", "TwilekGuard",
                                   "TuskenRaiderMelee", "TuskenRaiderSniper", "Massiff",
                                   "DinDjarin", "BeskarSentry", "BeskarGunslinger")) {
            boolean tusken = type.startsWith("Tusken") || type.equals("Massiff");
            boolean defender = type.startsWith("Beskar") || type.equals("DinDjarin");
            var at = arena(arena++);
            var source = spawn(type, at, true);
            var rival = spawn(tusken ? "GamorreanGuard" : "TuskenRaiderMelee", at.clone().add(0, 0, 5), false);
            matchups.put(source, rival);
            check(mythic.rivals(source, rival) && mythic.rivals(rival, source), type + " faction hostility is mutual");
            if (defender) addGuard.invoke(beskar, source, type);
        }

        var at = arena(arena);
        var boba = spawn("BobaFett", at, true);
        var bossk = spawn("Bossk", at.clone().add(0, 0, 3), true);
        var guard = spawn("GamorreanGuard", at.clone().add(3, 0, 0), true);
        var jawa = spawn("JawaBrown", at.clone().add(3, 0, 3), true);
        var bantha = spawn("Bantha", at.clone().add(3, 0, 5), true);
        for (var ally : List.of(bossk, guard)) {
            check(!mythic.rivals(boba, ally) && !mythic.rivals(ally, boba), "Boba and " + names.get(ally) + " are allies");
            ally.damage(15, boba);
            boba.damage(15, ally);
        }
        jawa.damage(15, bossk);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            try {
                tickGuard.invoke(beskar);
            } catch (ReflectiveOperationException error) {
                fail(error);
            }
        }, 1, 1);

        later(520, () -> {
            for (var pair : matchups.entrySet()) {
                var attacker = pair.getKey();
                var target = pair.getValue();
                var damage = hits.getOrDefault(attacker, List.of());
                verify(damage.contains(target), names.get(attacker) + " damages a rival unprompted"
                        + " (target " + attacker.getTarget() + ", recorded hits " + damage.size() + ")");
            }
            for (var mob : List.of(boba, bossk, guard, jawa, bantha)) {
                verify(mob.getTarget() == null && hits.getOrDefault(mob, List.of()).isEmpty()
                        && mob.getHealth() == 1000, names.get(mob) + " stays out of friendly combat");
            }
            check(failures == 0, "All " + (checks + failures) + " faction combat checks passed");
            getLogger().info("MOB FACTION COMBAT PASSED: " + checks + " assertions");
            Bukkit.shutdown();
        });
    }

    private Object beskarCombat(MythicMobAccess mythic) throws ReflectiveOperationException {
        var type = Class.forName("net.mandomc.gameplay.events.beskar.BeskarCombat");
        var constructor = type.getDeclaredConstructor(ConfigurationSection.class, Predicate.class, BiPredicate.class);
        constructor.setAccessible(true);
        return constructor.newInstance(new YamlConfiguration(), (Predicate<Location>) location -> true,
                (BiPredicate<Mob, LivingEntity>) mythic::rivals);
    }

    private Location arena(int index) {
        int x = 720 + index % 4 * 48;
        int y = 300 - index / 4 * 48;
        int z = 720;
        int size = 11;
        for (int cx = (x - size) >> 4; cx <= (x + size) >> 4; cx++) {
            for (int cz = (z - size) >> 4; cz <= (z + size) >> 4; cz++) {
                world.addPluginChunkTicket(cx, cz, this);
            }
        }
        for (int dx = -size; dx <= size; dx++) {
            for (int dz = -size; dz <= size; dz++) {
                world.getBlockAt(x + dx, y, z + dz).setType(Material.SANDSTONE, false);
            }
        }
        return new Location(world, x + .5, y + 1, z + .5);
    }

    private Mob spawn(String type, Location at, boolean ai) throws Exception {
        var api = MythicBukkit.inst().getAPIHelper();
        var mob = (Mob) api.spawnMythicMob(type, at, 1);
        api.getMythicMobInstance(mob).setDespawnMode(DespawnMode.NEVER);
        mob.setRemoveWhenFarAway(false);
        mob.setAI(ai);
        mob.getAttribute(Attribute.MAX_HEALTH).setBaseValue(1000);
        mob.setHealth(1000);
        entities.add(mob);
        names.put(mob, type);
        return mob;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void damage(EntityDamageByEntityEvent event) {
        var actor = event.getDamageSource().getCausingEntity();
        if ((actor == null ? event.getDamager() : actor) instanceof Mob mob && names.containsKey(mob)
                && event.getFinalDamage() > 0) {
            hits.computeIfAbsent(mob, ignored -> new ArrayList<>()).add(event.getEntity());
        }
    }

    private void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        checks++;
        getLogger().info("PASS " + description);
    }

    private void verify(boolean condition, String description) {
        if (condition) check(true, description);
        else {
            failures++;
            getLogger().severe("FAIL " + description);
        }
    }

    private void later(long delay, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                step.run();
            } catch (Exception | AssertionError error) {
                fail(error);
            }
        }, delay);
    }

    private void fail(Throwable error) {
        getLogger().log(java.util.logging.Level.SEVERE, "MOB FACTION COMBAT FAILED", error);
        Bukkit.shutdown();
    }

    @Override
    public void onDisable() {
        entities.forEach(Entity::remove);
        if (world != null) world.removePluginChunkTickets(this);
    }

    @FunctionalInterface
    private interface Step {
        void run() throws Exception;
    }
}
