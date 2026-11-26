package net.mandomc.gameplay.blasters;

/** Times use 50 ms units. Saving an absolute start lets a holstered or stored gun cool normally. */
public record BlasterHeat(Phase phase, long since, int stored) {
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

    public static long now() { return System.currentTimeMillis() / 50; }

    public int remaining(long now) {
        int elapsed = (int)Math.clamp(now - since, 0, 10000);
        return switch (phase) {
            case FIRING -> Math.max(0, stored - Math.max(0, elapsed - PASSIVE_DELAY) * MAX / COOL_TIME);
            case OVERHEATED, MISSED -> Math.max(0, MAX - elapsed * MAX / COOL_TIME);
            case GOLD -> Math.max(0, MAX - elapsed * MAX / GOLD_TIME);
            case MANUAL -> Math.ceilDiv(stored * Math.max(0, MANUAL_TIME - elapsed), MANUAL_TIME);
        };
    }

    public boolean canFire(long now) {
        return phase == Phase.FIRING || phase == Phase.GOLD || remaining(now) == 0;
    }

    public BlasterHeat fire(long now, int shotsToOverheat) {
        if (!canFire(now) || (phase == Phase.GOLD && remaining(now) > 0)) return this;
        int heat = (phase == Phase.FIRING ? remaining(now) : 0) + Math.ceilDiv(MAX, shotsToOverheat);
        return heat >= MAX ? new BlasterHeat(Phase.OVERHEATED, now, MAX) : new BlasterHeat(Phase.FIRING, now, heat);
    }

    public Window window(long now) {
        if (phase != Phase.OVERHEATED) return Window.NONE;
        long elapsed = now - since;
        if (elapsed >= BLUE_START && elapsed < BLUE_END) return Window.BLUE;
        if (elapsed >= GOLD_START && elapsed < GOLD_END) return Window.GOLD;
        return Window.NONE;
    }

    public BlasterHeat vent(long now) {
        int heat = remaining(now);
        if (heat == 0) return COLD;
        if (phase == Phase.FIRING) return new BlasterHeat(Phase.MANUAL, now, heat);
        if (phase != Phase.OVERHEATED) return this;
        return switch (window(now)) {
            case BLUE -> COLD;
            case GOLD -> new BlasterHeat(Phase.GOLD, now, MAX);
            case NONE -> new BlasterHeat(Phase.MISSED, now, MAX);
        };
    }
}
