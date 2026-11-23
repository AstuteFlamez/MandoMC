package net.mandomc.gameplay.vehicles;

/** Flight timing in server ticks. Positions and their first two derivatives meet at each join. */
final class FlightPath {
    static final int LIFT = 24, TAKEOFF = 96, STARS = 30, STRETCH = 26, FULL_SPEED = 12;
    static final int TRANSFER = TAKEOFF + STARS + STRETCH + FULL_SPEED;
    static final int CRUISE = 20, BRAKE = 26, EXIT_STARS = 20, APPROACH = 82, REVEAL = 18;
    static final int PLANET = CRUISE + BRAKE + EXIT_STARS;
    static final int LANDING = 90, HANDOFF = 24, CAMERA_BLEND = 3;

    // A linear three-tick blend retargeted each tick trails steady motion by two ticks.
    static final int CAMERA_LEAD = CAMERA_BLEND - 1;

    static final int DESERT_PASS = 64, CHASE_DISTANCE = 24;
    static final int DESERT_SKY_CENTER = 24;
    static double planetDistance(double advance) { return 32 - 4*advance; }

    private FlightPath() {}

    static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * t * (10 + t * (-15 + 6 * t));
    }

    static double ramp(int tick, int start, int duration) { return ease((tick - start) / (double)duration); }

    static double takeoffHeight(double tick, double rise) {
        double clearance = Math.min(6, rise);
        double joinSpeed = Math.min(clearance / LIFT, (rise - clearance) / (TAKEOFF - LIFT)) * 1.5;
        // Quintic Hermite segments share vertical velocity and zero acceleration at gear clearance.
        if (tick <= LIFT) {
            double t = Math.clamp(tick / LIFT, 0, 1);
            return clearance * ease(t) + joinSpeed * LIFT * t*t*t * (-4 + t * (7 - 3*t));
        }
        double t = Math.clamp((tick - LIFT) / (TAKEOFF - LIFT), 0, 1);
        return clearance + (rise - clearance) * ease(t)
                + joinSpeed * (TAKEOFF - LIFT) * t * (1 + t*t * (-6 + t * (8 - 3*t)));
    }
}
