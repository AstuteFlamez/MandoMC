package net.mandomc.verification;

import io.lumine.mythic.bukkit.MythicBukkit;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import org.bukkit.*;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

/** Run with one stationary vanilla GrappleViewer client in the disposable DevWorld fixture. */
public final class DinGrappleProbe extends JavaPlugin implements Listener {
    private record Trial(String name, int distance, int height, boolean addWall) {}
    private final List<Trial> trials = List.of(new Trial("short", 6, 0, false),
            new Trial("medium", 18, 0, false), new Trial("long", 32, 0, false),
            new Trial("ledge", 32, 2, false), new Trial("cover", 32, 0, true));
    private Player player;
    private World world;
    private Location center;
    private Mob din;
    private int index, waiting, age, settled, wallAt;
    private boolean finished;

    @Override public void onEnable() {
        if (Bukkit.getPort() != 25586) throw new IllegalStateException("Disposable DevWorld server required");
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (finished) return;
            try { advance(); }
            catch (Throwable error) {
                getLogger().log(Level.SEVERE, "GRAPPLE FAILED", error);
                finish();
            }
        }, 120, 1);
    }

    private void advance() throws Exception {
        if (center == null) {
            player = Bukkit.getPlayerExact("GrappleViewer");
            if (++waiting > 3600) throw new IllegalStateException("Waiting for vanilla client");
            if (player == null || player.getTicksLived() < 40) return;
            world = Bukkit.getWorld(NamespacedKey.minecraft("devworld"));
            center = new Location(world, 40.5, 80, 38.5);
            for (int cx = 2; cx <= 4; cx++) world.getChunkAt(cx, 2).addPluginChunkTicket(this);
            for (Villager mob : world.getNearbyEntitiesByType(Villager.class, center, 50)) {
                var active = MythicBukkit.inst().getAPIHelper().getMythicMobInstance(mob);
                if (active != null && List.of("DinDjarin", "BeskarGunslinger", "BeskarSentry").contains(active.getMobType()))
                    mob.remove();
            }
            for (int x = 37; x <= 75; x++)
                for (int z = 35; z <= 41; z++)
                    for (int y = 79; y <= 85; y++)
                        world.getBlockAt(x, y, z).setType(y == 79 ? Material.STONE : Material.AIR, false);
            player.setGameMode(GameMode.SURVIVAL);
            begin();
            return;
        }
        if (!player.isOnline() || !din.isValid()) throw new IllegalStateException("Lost grapple participant");
        Trial trial = trials.get(index);
        double distance = player.getLocation().distance(din.getLocation());
        if (++age > 400) throw new IllegalStateException(trial.name() + " timed out at " + distance + " blocks");
        if (trial.addWall()) {
            if (wallAt == 0 && distance < trial.distance() - 3) {
                for (int z = 36; z <= 40; z++) world.getBlockAt(56, 80, z).setType(Material.STONE, false);
                wallAt = age;
            }
            if (wallAt == 0 || age - wallAt < 50) return;
            if (player.getX() < 57.29 || distance > trial.distance() - 4)
                throw new IllegalStateException("Failed to stop at low cover, distance " + distance);
        } else {
            if (distance > 2 && settled == 0) return;
            if (distance < 1 || distance > 2) throw new IllegalStateException(trial.name() + " overshot at " + distance);
            if (++settled < 18) return;
            if (!player.isOnGround()) throw new IllegalStateException("Failed to settle on cave floor");
        }
        getLogger().info(String.format(Locale.ROOT, "%s from %d blocks settled at %.3f blocks", trial.name(), trial.distance(), distance));
        din.remove();
        if (++index == trials.size()) {
            getLogger().info("GRAPPLE PASSED");
            finish();
        } else begin();
    }

    private void begin() throws Exception {
        age = settled = wallAt = 0;
        Trial trial = trials.get(index);
        Location start = center.clone().add(trial.distance(), trial.height(), 0);
        for (int y = 80; y <= 81; y++)
            world.getBlockAt(72, y, 38).setType(trial.height() > 0 ? Material.STONE : Material.AIR, false);
        if (!player.teleport(start)) throw new IllegalStateException("Trial teleport failed");
        player.setVelocity(new Vector());
        din = (Mob) MythicBukkit.inst().getAPIHelper().spawnMythicMob("DinDjarin", center);
        din.setAI(false);
        getLogger().info("Starting " + trial.name());
    }

    @EventHandler public void damage(EntityDamageEvent event) {
        if (event.getEntity() == player) event.setCancelled(true);
    }

    private void finish() {
        finished = true;
        if (din != null && din.isValid()) din.remove();
        Bukkit.shutdown();
    }
}
