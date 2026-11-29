package net.mandomc.verification;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.entity.CullType;
import com.ticxo.modelengine.api.model.render.DisplayRenderer;
import io.lumine.mythic.bukkit.MythicBukkit;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.*;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.joml.Quaternionf;

/** Sample what the display renderer sends while a real Din walks and fights in DevWorld. */
public final class DinMotionProbe extends JavaPlugin implements Listener {
    private NativeProbePlayers actors;
    private Player miner;
    private Mob din;
    private World world;
    private final List<String> frames = new ArrayList<>();
    private Quaternionf rest, previousLeg;
    private Location previous;
    private int tick, moving, movingInCombat, missingWalk, frozen, longestFrozen, stopped, draws;
    private double slingDrift;
    private boolean finished;

    @Override public void onEnable() {
        if (Bukkit.getPort() != 25586) throw new IllegalStateException("Disposable server only");
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { start(); } catch (Throwable e) { finish(e); }
        }, 120);
    }

    private void start() throws Exception {
        world = Bukkit.getWorld(NamespacedKey.minecraft("devworld"));
        for (int x = 1; x <= 5; x++) world.getChunkAt(x,2).addPluginChunkTicket(this);
        for (int x = 20; x <= 90; x++) for (int z = 34; z <= 42; z++) {
            world.getBlockAt(x,79,z).setType(Material.STONE);
            for (int y = 80; y <= 84; y++) world.getBlockAt(x,y,z).setType(Material.AIR);
        }
        Location start = new Location(world,40.5,80,38.5,-90,0);
        actors = new NativeProbePlayers("DinMotion");
        miner = actors.createTracked(start.clone().add(17,0,0));
        miner.setGameMode(GameMode.SPECTATOR);
        din = (Mob)MythicBukkit.inst().getAPIHelper().spawnMythicMob("DinDjarin",start);
        din.setAI(false);
        getLogger().info("Tracking " + din.getUniqueId() + " in " + din.getWorld().getName());
        frames.add("tick,x,z,speed,walk,attacks,legStep,slingFromRest");
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            try { if (!finished) sample(); } catch (Throwable e) { finish(e); }
        }, 1, 1);
    }

    private static Quaternionf rotation(DisplayRenderer renderer, String bone) {
        var part = renderer.getRendered().get(bone);
        return new Quaternionf(part.getLeftRotation().get()).mul(part.getRightRotation().get()).normalize();
    }
    private static double angle(Quaternionf a, Quaternionf b) {
        return Math.toDegrees(2 * Math.acos(Math.min(1, Math.abs(a.dot(b)))));
    }
    private void sample() throws Exception {
        tick++;
        var modeled = ModelEngineAPI.getModeledEntity(din);
        if (tick < 8) return;
        if (modeled == null) {
            if (tick > 40) throw new AssertionError("Missing Din model, native body valid=" + din.isValid());
            return;
        }
        var data = modeled.getBase().getData();
        data.setCullExempt(miner.getUniqueId(),true);
        data.getMutableTracking().put(miner.getUniqueId(),CullType.NO_CULL);
        var active = modeled.getModel("din_djarin").orElseThrow();
        var renderer = (DisplayRenderer)active.getModelRenderer();
        if (!renderer.getRendered().containsKey("rifle")) {
            if (tick > 40) throw new AssertionError("Rifle display never initialized");
            return;
        }
        var handler = active.getAnimationHandler();
        var walk = handler.getAnimation("walk");
        boolean walking = walk != null && !walk.isEnded();
        var attacks = new ArrayList<String>();
        for (String clip : List.of("pistol","rifle","whistling_birds","grappling_hook","melee"))
            if (handler.isPlayingAnimation(clip)) attacks.add(clip);
        boolean drawing = attacks.contains("rifle");
        var leg = rotation(renderer,"torso").invert().mul(rotation(renderer,"left_leg")).normalize();
        var rifle = rotation(renderer,"torso").invert().mul(rotation(renderer,"rifle")).normalize();
        var pos = din.getLocation();
        if (rest == null || tick == 30) rest = new Quaternionf(rifle);
        double speed = previous == null ? 0 : Math.hypot(pos.getX()-previous.getX(), pos.getZ()-previous.getZ());
        double legStep = previousLeg == null ? 0 : angle(previousLeg,leg);
        double drift = angle(rest,rifle);
        var rifleClip = handler.getAnimation("rifle");
        if (tick == 30 || (rifleClip != null && Math.abs(rifleClip.getTime()-1.25)<0.015)) {
            getLogger().info("Amban orientation " + (tick==30 ? "slung" : "aimed") + " "
                    + rifle.x + "," + rifle.y + "," + rifle.z + "," + rifle.w);
        }
        if (tick >= 40) {
            if (!Double.isFinite(drift) || !Double.isFinite(legStep)) throw new AssertionError("Invalid display rotation at tick " + tick);
            if (speed > 0.045) {
                moving++;
                if (tick >= 140 && tick <= 610) movingInCombat++;
                if (!walking) missingWalk++;
                frozen = legStep < 0.25 ? frozen + 1 : 0;
                longestFrozen = Math.max(longestFrozen, frozen);
            } else frozen = 0;
            if (!drawing) slingDrift = Math.max(slingDrift, drift);
            if (drawing && drift > 45) draws++;
            if (tick > 670 && speed < 0.005 && !walking) stopped++;
        }
        frames.add(String.format(Locale.ROOT,"%d,%.3f,%.3f,%.4f,%s,%s,%.3f,%.3f",
                tick,pos.getX(),pos.getZ(),speed,walking,String.join("+",attacks),legStep,drift));
        previous = pos;
        previousLeg = leg;
        if (tick == 35) din.setAI(true);
        if (tick >= 35 && tick < 125 && tick % 10 == 5)
            din.getPathfinder().moveTo(new Location(world,67.5,80,38.5),1);
        if (tick == 135) miner.setGameMode(GameMode.SURVIVAL);
        if (tick >= 135 && tick <= 610 && tick % 8 == 0) {
            int forward = (tick / 160 % 2 == 0) ? 1 : -1;
            double x = Math.clamp(pos.getX() + 17 * forward,23,87);
            miner.teleport(new Location(world,x,80,38.5));
        }
        if (tick == 612) { miner.setGameMode(GameMode.SPECTATOR); din.setAI(false); }
        if (tick >= 710) {
            getLogger().info("DIN MOTION moving="+moving+" movingInCombat="+movingInCombat+" missingWalk="+missingWalk+" longestFrozen="+longestFrozen
                    +" slingDrift="+slingDrift+" drawnFrames="+draws+" stoppedIdle="+stopped);
            if (!Boolean.getBoolean("din.baseline") && (moving < 65 || movingInCombat < 20 || missingWalk > moving*.04 || longestFrozen > 4
                    || slingDrift > 3 || draws < 10 || stopped < 25))
                throw new AssertionError("Rendered pursuit, sling, draw or idle regressed");
            finish(null);
        }
    }

    private void finish(Throwable error) {
        finished = true;
        try {
            Files.createDirectories(getDataFolder().toPath());
            Files.write(getDataFolder().toPath().resolve("frames.csv"),frames);
        } catch (Exception e) { if (error == null) error = e; else error.addSuppressed(e); }
        if (error == null) getLogger().info(Boolean.getBoolean("din.baseline") ? "DIN MOTION BASELINE" : "DIN MOTION PASSED");
        else getLogger().log(java.util.logging.Level.SEVERE,"DIN MOTION FAILED",error);
        if (din != null) din.remove();
        if (actors != null) actors.close();
        Bukkit.shutdown();
    }
    @EventHandler public void hit(EntityDamageEvent event) {
        if (event.getEntity() == miner) event.setCancelled(true);
    }
}
