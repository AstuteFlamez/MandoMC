package net.mandomc.gameplay.mobs;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

record GrenadeTrajectory(Location origin, Location destination, double height, int flightTicks) {
    private static final double MAX_AIM_LIFT = 6;

    record Step(Location position, boolean finished) {}

    static GrenadeTrajectory aim(Player player, DioxisSettings settings) {
        var eye = player.getEyeLocation();
        var direction = eye.getDirection();
        var world = eye.getWorld();
        var hit = world.rayTraceBlocks(eye, direction, DioxisSettings.PLAYER_THROW_RANGE, FluidCollisionMode.NEVER, true);
        var origin = eye.clone().add(direction.clone().multiply(0.45));
        if (hit != null) {
            var target = hit.getHitPosition().toLocation(world);
            // When flush against a wall, the usual muzzle offset can put the grenade inside it.
            if (eye.distanceSquared(target) <= eye.distanceSquared(origin)) origin = eye;
            return new GrenadeTrajectory(origin, target, settings.arcHeight(), settings.flightTicks());
        }
        double height = settings.arcHeight() + MAX_AIM_LIFT * Math.max(0, direction.getY());
        var ground = eye.clone().add(direction.multiply(DioxisSettings.PLAYER_THROW_RANGE));
        ground.setY(player.getY() + 2);
        var floor = world.rayTraceBlocks(ground, new Vector(0, -1, 0), 32, FluidCollisionMode.NEVER, true);
        var target = floor == null ? ground.add(0, -16, 0) : floor.getHitPosition().toLocation(world).add(0, 0.1, 0);
        return new GrenadeTrajectory(origin, target, height, settings.flightTicks());
    }

    static Location arc(Location origin, Location destination, double t, double height) {
        return origin.clone().add(destination.toVector().subtract(origin.toVector()).multiply(t))
                .add(0, 4 * height * t * (1 - t), 0);
    }

    Step step(Location previous, int elapsedTicks) {
        double t = Math.min(1, elapsedTicks / (double) flightTicks);
        var next = arc(origin, destination, t, height);
        var delta = next.toVector().subtract(previous.toVector());
        if (delta.lengthSquared() > 0.0001) {
            var world = previous.getWorld();
            double distance = delta.length();
            var hit = world.rayTraceBlocks(previous, delta.multiply(1 / distance), distance, FluidCollisionMode.NEVER, true);
            if (hit != null) return new Step(hit.getHitPosition().toLocation(world), true);
        }
        return new Step(next, t >= 1);
    }
}
