package net.mandomc.gameplay.blasters;

/** Owner-clock trajectories shared with the 26.3 resource pack's blaster_motion.glsl. */
public record BlasterMotion(int startQuarter, int target, long poseTick, int velocityHalf,
                            int kickStart, long shotTick, boolean falling) {
    public static final int AIM = 6, SPRINT = -8;
    // Allow for the native client hand cache before the first visible frame.
    private static final int LEAD = 2;
    public static final BlasterMotion IDLE = new BlasterMotion(0, 0, 0, 0, -1, 0, false);

    private static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2*t);
    }

    public double position(double now) {
        double start = startQuarter / 4.0, age = now - poseTick;
        double duration = Math.max(1, Math.abs(target - start));
        double u = Math.clamp(age / duration, 0, 1);
        double travel = (target - start) * ease(u);
        double carry = velocityHalf * .5 * (age < 0 ? age : duration*u*(1-u)*(1-u));
        return Math.clamp(start + travel + carry, SPRINT, AIM);
    }

    private double kickVelocity() {
        return kickStart <= 0 || kickStart >= 5 ? 0 : falling ? -1 : 1;
    }

    public double kick(double now) {
        if (kickStart < 0) return 0;
        double age = now - shotTick, rise = kickStart >= 2 ? 1 : 2;
        double peak = Math.min(5, kickStart + 4);
        if (age >= rise) return peak * (1 - ease((age-rise)/4));
        double u = Math.max(0, age/rise);
        double carry = kickVelocity() * (age < 0 ? age : rise*u*(1-u)*(1-u));
        return Math.clamp(kickStart + (peak-kickStart)*ease(u) + carry, 0, 5);
    }

    public BlasterMotion advance(int goal, long now) {
        int start = startQuarter, speed = velocityHalf;
        long tick = poseTick;
        if (goal != target) {
            tick = now + LEAD;
            start = (int)Math.round(position(tick)*4);
            speed = Math.clamp((int)Math.round((position(tick+.01)-position(tick-.01))*100), -3, 3);
        } else if (now-tick > Math.abs(target-start/4.0)+3) {
            start = target*4;
            speed = 0;
        }
        return new BlasterMotion(start, goal, tick, speed, now-shotTick > 9 ? -1 : kickStart, shotTick, falling);
    }

    public BlasterMotion fire(long now) {
        long tick = now + LEAD;
        return new BlasterMotion(startQuarter, target, poseTick, velocityHalf, (int)Math.round(kick(tick)), tick,
                kick(tick+.01) < kick(tick-.01));
    }

    public boolean moving() { return startQuarter != target*4 || velocityHalf != 0 || kickStart >= 0; }

    /** The second arm uses the reserved kick value 6 to ease in when an occupied hand becomes free. */
    public int supportColor(long freeSince) {
        return (color() & ~(127 << 13)) | (6 << 13) | (((int)freeSince & 15) << 16);
    }

    public int color() {
        int goal = target == AIM ? 1 : target == SPRINT ? 2 : 0;
        // 6 position bits, 2 goal, 5 pose clock, 3 kick, 4 shot clock, 3 velocity, 1 kick direction.
        return (startQuarter+32) | goal<<6 | ((int)poseTick & 31)<<8 | (kickStart<0 ? 7 : kickStart)<<13
                | ((int)shotTick & 15)<<16 | (velocityHalf+3)<<20 | (falling ? 1<<23 : 0);
    }
}
