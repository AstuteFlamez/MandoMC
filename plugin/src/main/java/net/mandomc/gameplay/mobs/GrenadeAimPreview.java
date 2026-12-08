package net.mandomc.gameplay.mobs;

import java.util.function.Predicate;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;

final class GrenadeAimPreview {
    static final int REFRESH_TICKS = 4;
    private static final int MAX_POINTS = 16;
    private static final Color PATH_COLOR = Color.fromRGB(40, 165, 255);
    private static final Color IMPACT_COLOR = Color.fromRGB(125, 230, 255);

    static void render(Player player, DioxisSettings settings, Predicate<Location> allowed) {
        var aim = GrenadeTrajectory.aim(player, settings);
        var previous = aim.origin();
        if (!allowed.test(previous) || !allowed.test(aim.destination())) return;
        var lastDot = previous;
        int stride = Math.ceilDiv(aim.flightTicks(), MAX_POINTS);
        for (int tick = 1; tick <= aim.flightTicks(); tick++) {
            var step = aim.step(previous, tick);
            previous = step.position();
            if (!allowed.test(previous)) return;
            if (step.finished() || (tick % stride == 0 && lastDot.distanceSquared(previous) >= 0.25)) {
                var color = step.finished() ? IMPACT_COLOR : PATH_COLOR;
                // A stationary trail gives each dot an explicit lifetime when the holder turns or switches items.
                var dot = new Particle.Trail(previous, color, REFRESH_TICKS);
                player.spawnParticle(Particle.TRAIL, previous, 1, 0, 0, 0, 0, dot);
                lastDot = previous;
            }
            if (step.finished()) return;
        }
    }
}
