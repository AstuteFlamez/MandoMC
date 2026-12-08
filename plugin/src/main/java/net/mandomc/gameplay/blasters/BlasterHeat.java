package net.mandomc.gameplay.blasters;

/** Times use 50 ms units. Saving an absolute start lets a holstered or stored gun cool normally. */
public record BlasterHeat(Phase phase, long since, int stored, int ventTimeMultiplier) {
    public enum Phase { FIRING, OVERHEATED, MISSED, MANUAL, GOLD }
    public enum Window { NONE, BLUE, GOLD }
    public static final BlasterHeat COLD = new BlasterHeat(Phase.FIRING, 0, 0);
    public static final int MAX = 10_000;
    public static final int PASSIVE_DELAY = 36;
    public static final int COOL_TIME = 60;
    public static final int GOLD_TIME = 60;
    // Longer than the slowest handheld shot interval, even when venting a single shot.
    public static final int MANUAL_TIME = 40;
    public static final int BLUE_START = 18, BLUE_END = 26;
    public static final int GOLD_START = 39, GOLD_END = 45;

    public BlasterHeat(Phase phase, long since, int stored) {
        this(phase, since, stored, 1);
    }

    public static BlasterHeat cold(int ventTimeMultiplier) {
        return ventTimeMultiplier == 1 ? COLD : new BlasterHeat(Phase.FIRING, 0, 0, ventTimeMultiplier);
    }

    public static long now() { return System.currentTimeMillis() / 50; }

    int coolingTicks(int ticks) { return ticks * ventTimeMultiplier; }

    public int remaining(long now) {
        int elapsed = (int)Math.clamp(now - since, 0, 10000);
        int cooldown = coolingTicks(COOL_TIME);
        int manual = coolingTicks(MANUAL_TIME);
        return switch (phase) {
            case FIRING -> Math.max(0, stored - Math.max(0, elapsed - coolingTicks(PASSIVE_DELAY)) * MAX / cooldown);
            case OVERHEATED, MISSED -> Math.max(0, MAX - elapsed * MAX / cooldown);
            case GOLD -> Math.max(0, MAX - elapsed * MAX / GOLD_TIME);
            case MANUAL -> Math.ceilDiv(stored * Math.max(0, manual - elapsed), manual);
        };
    }

    public boolean canFire(long now) {
        return phase == Phase.FIRING || phase == Phase.GOLD || remaining(now) == 0;
    }

    public BlasterHeat fire(long now, int shotsToOverheat) {
        if (!canFire(now) || (phase == Phase.GOLD && remaining(now) > 0)) return this;
        int heat = (phase == Phase.FIRING ? remaining(now) : 0) + Math.ceilDiv(MAX, shotsToOverheat);
        return heat >= MAX ? new BlasterHeat(Phase.OVERHEATED, now, MAX, ventTimeMultiplier)
                : new BlasterHeat(Phase.FIRING, now, heat, ventTimeMultiplier);
    }

    public Window window(long now) {
        if (phase != Phase.OVERHEATED) return Window.NONE;
        long elapsed = now - since;
        if (elapsed >= coolingTicks(BLUE_START) && elapsed < coolingTicks(BLUE_END)) return Window.BLUE;
        if (elapsed >= coolingTicks(GOLD_START) && elapsed < coolingTicks(GOLD_END)) return Window.GOLD;
        return Window.NONE;
    }

    public BlasterHeat vent(long now) {
        int heat = remaining(now);
        if (heat == 0) return cold(ventTimeMultiplier);
        if (phase == Phase.FIRING) return new BlasterHeat(Phase.MANUAL, now, heat, ventTimeMultiplier);
        if (phase != Phase.OVERHEATED) return this;
        return switch (window(now)) {
            case BLUE -> cold(ventTimeMultiplier);
            case GOLD -> new BlasterHeat(Phase.GOLD, now, MAX, ventTimeMultiplier);
            case NONE -> new BlasterHeat(Phase.MISSED, now, MAX, ventTimeMultiplier);
        };
    }
}
