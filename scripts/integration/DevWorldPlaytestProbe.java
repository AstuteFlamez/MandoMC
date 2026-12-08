package net.mandomc.verification;

import com.ticxo.modelengine.api.ModelEngineAPI;
import java.util.HashSet;
import io.lumine.mythic.bukkit.MythicBukkit;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponShootEvent;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.admin.StaffMode;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Exercise the actual spawn command and world item transfers in a disposable DevWorld. */
public final class DevWorldPlaytestProbe extends JavaPlugin implements Listener {
    private final Map<UUID, String> guards = new HashMap<>();
    private final Map<String, Integer> shots = new HashMap<>();
    private NativeProbePlayers actors;
    private MandoPlugin mando;
    private Player player;
    private World world;
    private int checks, observedTicks, flameHits;
    private final Map<String, Integer> aligned = new HashMap<>();
    private final Map<String, Set<String>> clips = new HashMap<>();
    private final Map<String, Integer> shotsByClip = new HashMap<>();
    private Mob gunslinger;
    private boolean testingGuards;

    @Override public void onEnable() {
        if (Bukkit.getPort() != 25586) throw new IllegalStateException("Disposable test server required");
        Bukkit.getPluginManager().registerEvents(this, this);
        later(160, this::start);
    }
    private interface Step { void run() throws Exception; }
    private void later(int ticks, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { step.run(); }
            catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE, "DEVWORLD FAILED", error);
                Bukkit.shutdown();
            }
        }, ticks);
    }
    private void check(boolean pass, String reason) {
        if (!pass) throw new IllegalStateException(reason);
        checks++;
    }
    private void start() throws Exception {
        mando = (MandoPlugin)Bukkit.getPluginManager().getPlugin("MandoMC");
        mando.events().stop(false);
        world = Bukkit.getWorld(NamespacedKey.minecraft("devworld"));
        actors = new NativeProbePlayers("GuardStaff");
        Location start = new Location(world, 40.5, 80, 40.5);
        for (int cx = 1; cx <= 3; cx++) for (int cz = 1; cz <= 3; cz++)
            world.getChunkAt(cx, cz).addPluginChunkTicket(this);
        for (int x = 37; x <= 44; x++)
            for (int z = 30; z <= 43; z++) world.getBlockAt(x, 79, z).setType(Material.STONE);
        // Previous interrupted runs can leave manual guards in this disposable arena.
        for (Villager prior : world.getNearbyEntitiesByType(Villager.class, start, 25)) {
            var active = MythicBukkit.inst().getAPIHelper().getMythicMobInstance(prior);
            if (active != null && Set.of("BeskarGunslinger", "BeskarSentry", "DinDjarin").contains(active.getMobType()))
                prior.remove();
        }
        player = actors.createTracked(start);
        player.setOp(true);
        mando.ranks().apply(player);
        player.setGameMode(GameMode.SURVIVAL);
        player.getInventory().setItem(5, new ItemStack(Material.DIAMOND, 7));
        check(Bukkit.dispatchCommand(player, "staff on") && StaffMode.active(player), "staff entered");
        checkItemTransfer(GameMode.CREATIVE);
        check(Bukkit.dispatchCommand(player, "gms"), "staff switches to survival");
        checkItemTransfer(GameMode.SURVIVAL);
        for (String type : Set.of("BeskarGunslinger", "BeskarSentry")) {
            var prior = world.getEntitiesByClass(Villager.class).stream().map(Entity::getUniqueId).collect(java.util.stream.Collectors.toSet());
            check(Bukkit.dispatchCommand(player, "spawnmob " + type), "actual /spawnmob " + type);
            var mob = world.getEntitiesByClass(Villager.class).stream().filter(entity -> {
                var active = MythicBukkit.inst().getAPIHelper().getMythicMobInstance(entity);
                return active != null && active.getMobType().equals(type) && !prior.contains(entity.getUniqueId());
            }).findFirst().orElseThrow();
            guards.put(mob.getUniqueId(), type);
            check(mob.teleport(start.clone().add(guards.size() * 2 - 3, 0, -8)), "relocates guard to clear lane");
            mob.setAI(false);
        }
        check(Bukkit.dispatchCommand(player, "staff off") && !StaffMode.active(player), "staff exited");
        check(player.getInventory().contains(Material.DIAMOND, 7) && !player.getInventory().contains(Material.COAL),
                "original inventory restored");
        check(mando.events().activeId() == null, "no active event");
        later(140, () -> {
            checkShots();
            shots.clear();
            mando.events().reload();
            later(120, this::duringEvent);
        });
    }
    private void checkItemTransfer(GameMode mode) throws Exception {
        check(StaffMode.active(player) && player.getGameMode() == mode, "active staff in " + mode);
        player.getInventory().setHeldItemSlot(0);
        var ground = world.dropItem(player.getLocation(), new ItemStack(Material.COAL, 5));
        ground.setPickupDelay(0);
        Object nativeItem = ground.getClass().getMethod("getHandle").invoke(ground);
        Object nativePlayer = player.getClass().getMethod("getHandle").invoke(player);
        nativeItem.getClass().getMethod("playerTouch", Class.forName("net.minecraft.world.entity.player.Player"))
                .invoke(nativeItem, nativePlayer);
        check(!ground.isValid() && player.getInventory().getItemInMainHand().getAmount() == 5, "staff pickup " + mode);
        check(player.dropItem(true), "staff drops stack " + mode);
        check(player.getInventory().getItemInMainHand().isEmpty(), "dropped stack leaves hand " + mode);
        var dropped = world.getNearbyEntitiesByType(Item.class, player.getLocation(), 4).stream()
                .filter(item -> item.getItemStack().isSimilar(new ItemStack(Material.COAL)) && item.getItemStack().getAmount() == 5)
                .findFirst().orElseThrow();
        dropped.remove();
    }
    private void duringEvent() {
        checkShots();
        check(mando.events().start("beskar"), "event starts with manual guards present");
        later(80, () -> {
            var mine = Bukkit.getWorld(NamespacedKey.minecraft("mandalore_review"));
            check(mine.getEntities().stream().filter(e -> e.getScoreboardTags().contains("mandomc_beskar_defender")).count() == 11,
                    "eleven owned defenders spawned");
            mando.events().stop(false);
            check(mine.getEntities().stream().noneMatch(e -> e.getScoreboardTags().contains("mandomc_beskar_defender")),
                    "event defenders cleared");
            for (var id : guards.keySet()) check(world.getEntity(id) != null, "manual guard survived event stop");
            shots.clear();
            later(140, () -> {
                checkShots();
                rehearseCombat();
            });
        });
    }
    private void rehearseCombat() throws Exception {
        for (int x = 27; x <= 53; x++) for (int z = 24; z <= 52; z++) {
            world.getBlockAt(x, 79, z).setType(Material.STONE);
            for (int y = 80; y < 85; y++) world.getBlockAt(x, y, z).setType(Material.AIR);
        }
        Location center = new Location(world, 40.5, 80, 38.5);
        for (var entry : guards.entrySet()) {
            Mob mob = (Mob)world.getEntity(entry.getKey());
            boolean westar = entry.getValue().equals("BeskarGunslinger");
            if (westar) gunslinger = mob;
            mob.teleport(center.clone().add(westar ? -1.5 : 1.5, 0, 0));
            mob.setAI(true);
        }
        Mob din = (Mob)MythicBukkit.inst().getAPIHelper().spawnMythicMob("DinDjarin", center.clone().add(0, 0, -1));
        guards.put(din.getUniqueId(), "DinDjarin");
        testingGuards = true;
        observe(0, center);
    }
    private static String rig(String type) {
        return switch (type) {
            case "BeskarGunslinger" -> "mandalorian_j";
            case "BeskarSentry" -> "mandalorian_c";
            default -> "din_djarin";
        };
    }
    private void observe(int tick, Location center) {
        if (tick == 600) {
            getLogger().info("Guard clips " + clips + ", shots by clip " + shotsByClip + ", facing " + aligned
                    + "/" + observedTicks + ", flame hits " + flameHits);
            check(clips.get("BeskarGunslinger").containsAll(Set.of("attack1","attack2","attack3","dodge_left","dodge_right")),
                    "all five gunslinger combat poses " + clips);
            check(clips.get("BeskarSentry").containsAll(Set.of("attack1","attack2")), "both sentry combat poses");
            for (String id : Set.of("Westar35/attack1","Westar35/attack2","Galaar15/attack1","Galaar15/attack2"))
                check(shotsByClip.getOrDefault(id,0)>0, "live projectile during " + id);
            check(!shotsByClip.containsKey("Westar35/attack3") && flameHits > 0, "gauntlet flame hits without a pistol shot");
            for (String type : guards.values())
                check(aligned.getOrDefault(type,0) >= observedTicks * 0.99, "rendered head and body track while moving and cooling down " + type);
            checkCoverAndPursuit(center);
            return;
        }
        if (tick == 65 || tick == 315) gunslinger.damage(1, player);
        if (tick >= 10) observedTicks++;
        for (var entry : guards.entrySet()) {
            Mob mob = (Mob)world.getEntity(entry.getKey());
            var model = ModelEngineAPI.getModeledEntity(mob);
            if (model == null) continue;
            String type = entry.getValue();
            var handler = model.getModel(rig(type)).orElseThrow().getAnimationHandler();
            for (String name : Set.of("attack1","attack2","attack3","dodge_left","dodge_right"))
                if (handler.isPlayingAnimation(name)) clips.computeIfAbsent(type, ignored -> new HashSet<>()).add(name);
            float yaw = mob.getLocation().setDirection(player.getLocation().toVector().subtract(mob.getLocation().toVector())).getYaw();
            if (tick >= 10 && Math.abs(Math.IEEEremainder(model.getYHeadRot() - yaw, 360)) < 12
                    && Math.abs(Math.IEEEremainder(model.getYBodyRot() - yaw, 360)) < 12
                    && Math.abs(Math.IEEEremainder(model.getBase().getYBodyRot() - yaw, 360)) < 12)
                aligned.merge(type, 1, Integer::sum);
        }
        double angle = tick * 0.017;
        player.teleport(center.clone().add(5.2 * Math.sin(angle), 0, 5.2 * Math.cos(angle)));
        later(1, () -> observe(tick + 1, center));
    }
    private void checkCoverAndPursuit(Location center) {
        int x = center.getBlockX();
        for (int z = 24; z <= 52; z++) for (int y = 80; y <= 84; y++)
            world.getBlockAt(x, y, z).setType(Material.STONE);
        var far = center.clone().add(11, 0, 0);
        player.teleport(far);
        int lane = -2;
        for (var id : guards.keySet()) {
            Mob mob = (Mob)world.getEntity(id);
            mob.teleport(center.clone().add(-5, 0, lane));
            lane += 2;
        }
        later(35, () -> {
            int before = flameHits;
            shots.clear();
            later(100, () -> {
                check(shots.isEmpty() && flameHits == before, "solid cover blocks fire");
                for (int z = 24; z <= 52; z++) for (int y = 80; y <= 84; y++)
                    world.getBlockAt(x, y, z).setType(Material.AIR);
                later(140, () -> {
                    checkShots();
                    for (var entry : guards.entrySet()) {
                        Mob mob = (Mob)world.getEntity(entry.getKey());
                        double separation = mob.getLocation().distance(player.getLocation());
                        getLogger().info(entry.getValue() + " closed to " + separation + " blocks after cover opened.");
                        check(separation < 13, entry.getValue()+" approaches the visible miner: " + separation);
                    }
                    int lastHits = flameHits;
                    player.setGameMode(GameMode.SPECTATOR);
                    shots.clear();
                    later(100, () -> {
                        check(shots.isEmpty() && flameHits == lastHits, "lost targets do not receive attacks");
                        for (var id : guards.keySet()) world.getEntity(id).remove();
                        actors.close();
                        getLogger().info("DEVWORLD PASSED " + checks + " checks");
                        Bukkit.shutdown();
                    });
                });
            });
        });
    }

    private void checkShots() {
        check(shots.getOrDefault("Westar35", 0) > 0, "manual Gunslinger fired WESTAR in DevWorld " + shots);
        check(shots.getOrDefault("Galaar15", 0) > 0, "manual Sentry fired GALAAR in DevWorld " + shots);
    }
    @EventHandler public void shot(WeaponShootEvent event) {
        String type = guards.get(event.getShooter().getUniqueId());
        if (testingGuards && type != null) {
            var handler = ModelEngineAPI.getModeledEntity(event.getShooter()).getModel(rig(type)).orElseThrow().getAnimationHandler();
            for (String clip : Set.of("attack1", "attack2", "attack3"))
                if (handler.isPlayingAnimation(clip)) shotsByClip.merge(event.getWeaponTitle()+"/"+clip,1,Integer::sum);
        }
        if (guards.containsKey(event.getShooter().getUniqueId())) shots.merge(event.getWeaponTitle(), 1, Integer::sum);
    }
    @EventHandler public void damage(org.bukkit.event.entity.EntityDamageEvent event) {
        if (event.getEntity() == player) {
            if (testingGuards && event.getDamageSource().getDirectEntity() == gunslinger
                    && event.getDamageSource().getDamageType() == org.bukkit.damage.DamageType.IN_FIRE) flameHits++;
            event.setCancelled(true);
        }
    }
}
