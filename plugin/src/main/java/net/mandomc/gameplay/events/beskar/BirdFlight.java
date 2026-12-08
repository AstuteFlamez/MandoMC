package net.mandomc.gameplay.events.beskar;

import org.bukkit.util.Vector;

/** A whistling bird's trail fans out from the wrist, winds around its lane, then meets the target. */
final class BirdFlight {
    static final int COUNT = 3;
    private final Vector start;
    private final Vector side;
    private final double phase;
    private final int winding;
    private final int lane;
    private final int ticks;
    private final double radius;

    BirdFlight(Vector start, Vector target, int lane, double phase, int winding) {
        this.start = start.clone();
        this.lane = lane;
        this.phase = phase + lane * Math.TAU / COUNT;
        this.winding = winding;
        Vector chord = target.clone().subtract(start);
        double distance = chord.length();
        Vector horizontal = new Vector(chord.getZ(), 0, -chord.getX());
        this.side = horizontal.lengthSquared() < 0.001 ? new Vector(1, 0, 0) : horizontal.normalize();
        this.ticks = Math.max(8, (int) Math.ceil(distance / 0.72)) + lane;
        this.radius = Math.min(1.65, distance * 0.16) * (0.85 + lane * 0.12);
    }

    Vector point(int age, Vector target) {
        double t = Math.min(1.0, (double) age / ticks);
        Vector chord = target.clone().subtract(start);
        Vector center = start.clone().add(chord.clone().multiply(t));
        if (t == 1 || chord.lengthSquared() < 0.0001) return center;
        Vector up = chord.crossProduct(side);
        if (up.lengthSquared() < 0.0001) return center;
        up.normalize();
        double angle = phase + winding * (Math.TAU * t + 0.38 * Math.sin(Math.TAU * t + lane));
        double width = radius * Math.sin(Math.PI * t);
        return center.add(side.clone().multiply(width * Math.cos(angle)))
                .add(up.multiply(width * 0.75 * Math.sin(angle)));
    }

    /** A small lateral correction keeps crossing trails apart until their shared impact. */
    void separate(Vector next, Vector neighbor, Vector forward) {
        Vector gap = next.clone().subtract(neighbor);
        double distance = gap.length();
        if (distance >= 0.85) return;
        gap.subtract(forward.clone().multiply(gap.dot(forward)));
        if (gap.lengthSquared() < 0.0001) {
            // For a head-on crossing, use this bird’s lane instead of an arbitrary shared direction.
            gap = side.clone().multiply(Math.cos(phase))
                    .add(forward.clone().crossProduct(side).multiply(Math.sin(phase)));
            gap.subtract(forward.clone().multiply(gap.dot(forward)));
        }
        if (gap.lengthSquared() > 0.0001) next.add(gap.normalize().multiply((0.85 - distance) * 0.55));
    }
}
