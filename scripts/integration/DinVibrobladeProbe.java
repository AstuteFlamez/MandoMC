package net.mandomc.verification;

import com.ticxo.modelengine.api.ModelEngineAPI;
import io.lumine.mythic.bukkit.MythicBukkit;
import java.lang.reflect.Method;
import java.util.logging.Level;
import org.bukkit.*;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/** Exercises normal Mythic spawns and the native combat scheduler on peaceful Mandalore. */
public final class DinVibrobladeProbe extends JavaPlugin implements Listener {
    private enum Trial { CLOSE, EVADE, COVER, SPECTATOR, CANCEL, GRAPPLE }
    private Trial trial;
    private NativeProbePlayers players;
    private Location center;
    private Mob boss;
    private Player miner;
    private Method setPos;
    private Object nativePlayer;
    private int age, swing, hit, hits, pullSteps;
    private boolean finished, hook;

    @Override public void onEnable() {
        if (Bukkit.getPort() != 25763 || !"127.0.0.1".equals(Bukkit.getIp()))
            throw new IllegalStateException("Disposable loopback fixture required");
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (finished) return;
            try {
                if (trial == null) setup();
                else sample();
            } catch (Throwable failure) {
                getLogger().log(Level.SEVERE, "VIBROBLADE COMBAT FAILED", failure);
                finish();
            }
        }, 100, 1);
    }

    private void setup() throws Exception {
        World world = Bukkit.getWorld(NamespacedKey.minecraft("mandalore_review"));
        world.setDifficulty(Difficulty.PEACEFUL);
        center = new Location(world, 11.5, 150, 0.5);
        for (int x = 9; x <= 45; x++) for (int z = -2; z <= 2; z++) {
            world.getChunkAt(x >> 4, z >> 4).addPluginChunkTicket(this);
            for (int y = 149; y <= 153; y++)
                world.getBlockAt(x, y, z).setType(y == 149 ? Material.STONE : Material.AIR, false);
        }
        players = new NativeProbePlayers("BladeMiner");
        miner = players.createTracked(center.clone().add(2.5, 0, 0));
        nativePlayer = miner.getClass().getMethod("getHandle").invoke(miner);
        setPos = nativePlayer.getClass().getMethod("setPos", double.class, double.class, double.class);
        start(Trial.CLOSE);
    }

    private void start(Trial next) throws Exception {
        if (boss != null) boss.remove();
        trial = next;
        age = swing = hit = hits = pullSteps = 0;
        hook = false;
        wall(Material.AIR);
        miner.setGameMode(GameMode.SURVIVAL);
        miner.setHealth(20);
        miner.setFoodLevel(10);
        miner.setNoDamageTicks(0);
        miner.setVelocity(new Vector());
        move(center.clone().add(trial == Trial.GRAPPLE ? 32 : 2.5, 0, 0));
        boss = (Mob) MythicBukkit.inst().getAPIHelper().spawnMythicMob("DinDjarin", center);
        boss.setAI(false);
        getLogger().info("Starting " + trial);
    }

    private void wall(Material material) {
        for (int y = 150; y <= 152; y++) for (int z = -1; z <= 1; z++)
            center.getWorld().getBlockAt(12, y, z).setType(material, false);
    }

    private void move(Location location) throws Exception {
        // A connected, socket-free player needs the fixture to apply client movement packets.
        setPos.invoke(nativePlayer, location.getX(), location.getY(), location.getZ());
    }

    private void sample() throws Exception {
        if (++age > 145) throw new AssertionError("No result for " + trial + ", swing=" + swing + ", hits=" + hits
                + ", pullSteps=" + pullSteps + ", distance=" + miner.getLocation().distance(center));
        var modeled = ModelEngineAPI.getModeledEntity(boss);
        if (modeled == null) return;
        var animation = modeled.getModel("din_djarin").orElseThrow().getAnimationHandler();
        if (animation.isPlayingAnimation("grappling_hook")) hook = true;
        if (swing == 0 && animation.isPlayingAnimation("melee")) {
            swing = age;
            if (trial == Trial.GRAPPLE) {
                require(hook && pullSteps > 10 && miner.getLocation().distance(center) <= 2, "successful 32-block reel");
                require(age < 82, "melee chained before normal hook recovery");
            }
        }
        if (swing == 0) {
            if (trial == Trial.GRAPPLE && hook) {
                var velocity = miner.getVelocity();
                if (velocity.getX() < -0.01) {
                    move(miner.getLocation().add(velocity));
                    miner.setVelocity(new Vector());
                    pullSteps++;
                }
            }
            return;
        }
        int elapsed = age - swing;
        if (elapsed == 4) {
            if (trial == Trial.EVADE) move(center.clone().add(5, 0, 0));
            if (trial == Trial.COVER) wall(Material.STONE);
            if (trial == Trial.SPECTATOR) miner.setGameMode(GameMode.SPECTATOR);
        }
        if (elapsed < 46) return;
        boolean contact = trial == Trial.CLOSE || trial == Trial.CANCEL || trial == Trial.GRAPPLE;
        require(hits == (contact ? 1 : 0), "one event per in-range contact, observed " + hits);
        if (contact) require(Math.abs((hit - swing) - 21) <= 1, "contact at keyframe, observed " + (hit - swing));
        double expectedHealth = contact && trial != Trial.CANCEL ? 13 : 20;
        require(Math.abs(miner.getHealth() - expectedHealth) < 0.001, "miner health " + miner.getHealth());
        getLogger().info("Passed " + trial + " with swing tick=" + swing + ", hit tick=" + hit + ", hp="
                + miner.getHealth() + ", pull steps=" + pullSteps);
        if (trial == Trial.GRAPPLE) {
            getLogger().info("VIBROBLADE COMBAT PASSED");
            finish();
        } else start(Trial.values()[trial.ordinal() + 1]);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void contact(EntityDamageByEntityEvent event) {
        if (event.getEntity() != miner || event.getDamager() != boss) return;
        if (event.getDamageSource().getDamageType() != DamageType.MOB_ATTACK || event.getDamage() != 7) return;
        hits++;
        hit = age;
        if (trial == Trial.CANCEL) event.setCancelled(true);
    }

    private void require(boolean result, String fact) {
        if (!result) throw new AssertionError(trial + " failed: " + fact);
    }

    private void finish() {
        finished = true;
        if (boss != null) boss.remove();
        try { if (players != null) players.close(); }
        finally { Bukkit.shutdown(); }
    }
}
