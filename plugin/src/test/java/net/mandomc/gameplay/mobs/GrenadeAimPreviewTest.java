package net.mandomc.gameplay.mobs;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.Test;
import static org.junit.Assert.*;

public class GrenadeAimPreviewTest {
    private static final DioxisSettings SETTINGS = new DioxisSettings(16, 120, 2, 30, 100, 100, 0, 5, 0.65);
    private final List<Particle.Trail> dots = new ArrayList<>();

    private Player holder(boolean overhang, float pitch) {
        // A flat floor at Y=64, with an optional overhang above the direct sightline at Z=4.
        var world = (World) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {World.class},
                (proxy, method, args) -> {
                    if (!method.getName().equals("rayTraceBlocks")) throw new AssertionError(method);
                    var start = ((Location) args[0]).toVector();
                    var ray = (Vector) args[1];
                    double length = (double) args[2];
                    if (overhang && ray.getZ() > 0) {
                        double t = (4 - start.getZ()) / ray.getZ();
                        var hit = start.clone().add(ray.clone().multiply(t));
                        if (t >= 0 && t <= length && hit.getY() > 65.65) return new RayTraceResult(hit);
                    }
                    if (ray.getY() < 0) {
                        double t = (64 - start.getY()) / ray.getY();
                        if (t >= 0 && t <= length) return new RayTraceResult(start.add(ray.clone().multiply(t)));
                    }
                    return null;
                });
        return (Player) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getEyeLocation" -> new Location(world, 0, 65.62, 0, 0, pitch);
                    case "getY" -> 64.0;
                    case "spawnParticle" -> {
                        assertSame(Particle.TRAIL, args[0]);
                        var dot = (Particle.Trail) args[7];
                        assertEquals(GrenadeAimPreview.REFRESH_TICKS, dot.getDuration());
                        dots.add(dot);
                        yield null;
                    }
                    default -> throw new AssertionError(method);
                });
    }

    @Test public void hologramEndsWhereTheSpinningGrenadeHitsAnOverhang() {
        var player = holder(true, 0);
        var aim = GrenadeTrajectory.aim(player, SETTINGS);
        assertEquals(16, aim.destination().getZ(), 0.0001);
        var previous = aim.origin();
        for (int tick = 1; tick <= SETTINGS.flightTicks(); tick++) {
            var step = aim.step(previous, tick);
            previous = step.position();
            if (step.finished()) break;
        }
        GrenadeAimPreview.render(player, SETTINGS, location -> true);
        assertEquals(4, previous.getZ(), 0.0001);
        assertEquals(previous.toVector(), dots.getLast().getTarget().toVector());
        assertTrue(dots.stream().allMatch(dot -> dot.getTarget().getZ() <= 4));
    }

    @Test public void openSkyLoftsTheThrownAndPreviewedArcAboveTheHand() {
        var level = GrenadeTrajectory.aim(holder(false, 0), SETTINGS);
        assertEquals(SETTINGS.arcHeight(), level.height(), 0);
        var tilted = GrenadeTrajectory.aim(holder(false, -30), SETTINGS);
        var straightUp = holder(false, -90);
        var vertical = GrenadeTrajectory.aim(straightUp, SETTINGS);
        assertTrue(tilted.height() > level.height() && tilted.height() < vertical.height());
        assertEquals(0, vertical.destination().getZ(), 0.001);
        var previous = vertical.origin();
        double highest = previous.getY();
        for (int tick = 1; tick <= vertical.flightTicks(); tick++) {
            previous = vertical.step(previous, tick).position();
            highest = Math.max(highest, previous.getY());
        }
        assertTrue(highest > vertical.origin().getY() + 5);
        GrenadeAimPreview.render(straightUp, SETTINGS, location -> true);
        double previewTop = dots.stream().mapToDouble(dot -> dot.getTarget().getY()).max().orElseThrow();
        assertEquals(highest, previewTop, 0.5);
        assertEquals(previous.toVector(), dots.getLast().getTarget().toVector());
    }

    @Test public void aimingDownMovesTheLandingMarkerCloserAndForbiddenThrowsDrawNothing() {
        var level = holder(false, 0);
        GrenadeAimPreview.render(level, SETTINGS, location -> true);
        assertEquals(16, dots.getLast().getTarget().getZ(), 0.0001);
        assertTrue(dots.size() <= 16);
        dots.clear();
        var downward = holder(false, 45);
        GrenadeAimPreview.render(downward, SETTINGS, location -> true);
        assertEquals(1.62, dots.getLast().getTarget().getZ(), 0.001);
        dots.clear();
        GrenadeAimPreview.render(level, SETTINGS, location -> location.getZ() < 10);
        assertTrue(dots.isEmpty());
    }
}
