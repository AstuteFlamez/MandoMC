package net.mandomc.verification;

import com.ticxo.modelengine.api.ModelEngineAPI;
import io.lumine.mythic.bukkit.MythicBukkit;
import java.util.*;
import me.deecaad.weaponmechanics.weapon.weaponevents.WeaponShootEvent;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.events.beskar.BeskarEvent;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** End-to-end encounter rehearsal in a disposable copy of the Mandalore mine. */
public final class BreakoutProbe extends JavaPlugin implements Listener {
    private MandoPlugin mando;
    private BeskarEvent event;
    private World world;
    private final Map<String, Integer> shots = new HashMap<>();
    private final Map<String, Mob> enemies = new HashMap<>();
    private NativeProbePlayers actors;
    private final Set<Player> miners = new HashSet<>();
    private Player bossTarget;
    private boolean pulled, struck, blasterHit;
    private int checks;

    public void onEnable() {
        if (Bukkit.getPort() != 25588) throw new IllegalStateException("Disposable rehearsal port required");
        Bukkit.getPluginManager().registerEvents(this, this);
        later(120, this::start);
    }
    private interface Step { void run() throws Exception; }
    private void later(long ticks, Step action) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { action.run(); }
            catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE, "BREAKOUT FAILED", error);
                Bukkit.shutdown();
            }
        }, ticks);
    }
    private void check(boolean ok, String fact) {
        if (!ok) throw new IllegalStateException(fact);
        checks++;
    }
    private void start() throws Exception {
        mando = (MandoPlugin)Bukkit.getPluginManager().getPlugin("MandoMC");
        world = Bukkit.getWorld(NamespacedKey.minecraft("mandalore_review"));
        event = (BeskarEvent)mando.events().event("beskar");
        mando.events().stop(false);
        check(event.displayName().equals("Beskar Breakout"), "display name");
        for (String id : List.of("westar35","galaar15","ib94","amban","precision_power_cells")) {
            var stack = mando.items().create(id);
            check(stack != null && stack.getItemMeta().getItemModel().getKey().endsWith(id), "vendor item " + id);
        }
        check(mando.events().start("beskar"), "normal event entry point");
        later(45, this::inspect);
    }
    private List<Entity> defenders() {
        return world.getEntities().stream().filter(e -> e.getScoreboardTags().contains("mandomc_beskar_defender")).toList();
    }
    private void inspect() throws Exception {
        check(event.miningActive() && event.remainingCount() == 10, "ten exposed seams");
        var counts = new HashMap<String,Integer>();
        for (var entity : defenders()) {
            var mob = (Mob)entity;
            String type = MythicBukkit.inst().getAPIHelper().getMythicMobInstance(mob).getMobType();
            counts.merge(type, 1, Integer::sum);
            enemies.put(type, mob);
            check(ModelEngineAPI.getModeledEntity(mob) != null, "rendered " + type);
            if (!type.equals("DinDjarin")) check(event.hosts().stream().anyMatch(host ->
                    Math.hypot(host.stand().x() + 0.5 - mob.getX(), host.stand().z() + 0.5 - mob.getZ()) < 6), "guard at a seam");
        }
        check(counts.equals(Map.of("DinDjarin",1,"BeskarSentry",5,"BeskarGunslinger",5)), "roster " + counts);
        var boss = enemies.get("DinDjarin");
        check(Math.hypot(boss.getX() - 11.5, boss.getZ() - 0.5) < 6, "center boss");
        actors = new NativeProbePlayers("Breakout");
        for (String type : List.of("DinDjarin", "BeskarGunslinger", "BeskarSentry")) {
            var mob = enemies.get(type);
            mob.setAI(false);
            var position = clearLane(mob);
            Player miner = actors.createTracked(position);
            miner.setGameMode(GameMode.SURVIVAL);
            miners.add(miner);
            if (type.equals("DinDjarin")) bossTarget = miner;
        }
        checkCells(bossTarget);
        later(340, () -> {
            getLogger().info("Observed shots " + shots + ", bird=" + struck + ", hook=" + pulled + ", bolt hit=" + blasterHit);
            for (String id : List.of("Westar35","Galaar15","IB94","AmbanRifle"))
                check(shots.containsKey(id), "live weapon projectile " + id + " " + shots);
            check(struck, "homing bird damages a survival player");
            check(pulled, "hook impact pulls a survival player");
            check(blasterHit, "enemy blaster damages a survival player");
            mando.events().stop(false);
            check(defenders().isEmpty(), "stop removes all defenders");
            check(!event.miningActive(), "mine closes");
            getLogger().info("BREAKOUT PASSED " + checks + " assertions, shots " + shots);
            actors.close();
            Bukkit.shutdown();
        });
    }
    private void checkCells(Player miner) {
        var matrix = new org.bukkit.inventory.ItemStack[9];
        matrix[1] = mando.items().create("agrinium");
        matrix[3] = mando.items().create("electrum");
        matrix[4] = mando.items().create("basic_power_cell");
        matrix[5] = mando.items().create("electrum");
        var made = Bukkit.craftItemResult(matrix, world, miner).getResult();
        check(made.getAmount() == 32 && made.isSimilar(mando.items().create("precision_power_cells")), "32 crafted yellow cells");
        var wm = me.deecaad.weaponmechanics.WeaponMechanics.getInstance();
        for (String id : List.of("Westar35", "Galaar15")) {
            var gun = me.deecaad.weaponmechanics.WeaponMechanicsAPI.generateWeapon(id);
            var ammo = wm.getWeaponConfigurations().getObject(id + ".Reload.Ammo", me.deecaad.weaponmechanics.weapon.reload.ammo.AmmoConfig.class);
            miner.getInventory().clear();
            miner.getInventory().setItemInMainHand(gun);
            miner.getInventory().addItem(mando.items().create("standard_plasma_cells").asQuantity(32));
            var wrapper = wm.getPlayerWrapper(miner);
            check(!ammo.hasAmmo(id, gun, wrapper), id + " rejects red cells");
            miner.getInventory().addItem(made.clone());
            check(ammo.hasAmmo(id, gun, wrapper) && ammo.removeAmmo(gun, wrapper, 8, 8) == 8, id + " consumes crafted yellow cells");
        }
    }
    private Location clearLane(Mob mob) {
        for (int distance = 6; distance >= 3; distance--)
            for (int angle = 0; angle < 360; angle += 15) {
                double dx = Math.cos(Math.toRadians(angle)), dz = Math.sin(Math.toRadians(angle));
                var delta = new org.bukkit.util.Vector(dx, 0, dz);
                if (world.rayTraceBlocks(mob.getEyeLocation(),delta,distance + 0.5, FluidCollisionMode.NEVER,true) != null)
                    continue;
                Location feet = mob.getLocation().add(dx * distance,0,dz * distance);
                if (feet.getBlock().isPassable() && feet.clone().add(0,1,0).getBlock().isPassable()) return feet;
            }
        throw new IllegalStateException("No clear lane at " + mob.getLocation());
    }
    @EventHandler public void shot(WeaponShootEvent e) {
        if (e.getShooter().getScoreboardTags().contains("mandomc_beskar_defender"))
            shots.merge(e.getWeaponTitle(), 1, Integer::sum);
    }
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void hit(EntityDamageEvent e) {
        if (miners.contains(e.getEntity()) && e.getFinalDamage() > 0) {
            if (e.getDamageSource().getDamageType() == org.bukkit.damage.DamageType.MAGIC) struck = true;
            else blasterHit = true;
            e.setCancelled(true);
        }
    }
    @EventHandler public void pull(PlayerVelocityEvent e) {
        if (e.getPlayer() == bossTarget && e.getVelocity().lengthSquared() > 0.7) {
            var towardBoss = enemies.get("DinDjarin").getLocation().subtract(bossTarget.getLocation()).toVector();
            if (e.getVelocity().dot(towardBoss) > 0) pulled = true;
        }
    }
}
