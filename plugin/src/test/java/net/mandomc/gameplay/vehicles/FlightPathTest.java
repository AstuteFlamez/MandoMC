package net.mandomc.gameplay.vehicles;

import static net.mandomc.gameplay.vehicles.FlightPath.*;
import static org.junit.Assert.*;
import org.junit.Test;

public class FlightPathTest {
    @Test public void verticalLiftMeetsTheForwardArcWithTheSameVelocityAndAcceleration() {
        double dt = .01;
        for (double rise : new double[]{0, 3, 6, 9, 18, 48}) {
            assertEquals(0, takeoffHeight(0,rise), 0);
            assertEquals(Math.min(rise,6), takeoffHeight(LIFT,rise), 1e-9);
            assertEquals(rise, takeoffHeight(TAKEOFF,rise), 1e-9);
            double y = takeoffHeight(LIFT,rise);
            double before = (y-takeoffHeight(LIFT-dt,rise))/dt;
            double after = (takeoffHeight(LIFT+dt,rise)-y)/dt;
            assertEquals(before,after,1e-5);
            assertEquals(0,(after-before)/dt,1e-3);
            double previous = 0;
            for (int tick = 1; tick <= TAKEOFF; tick++) {
                double next = takeoffHeight(tick,rise);
                assertTrue(next >= previous-1e-9 && next <= rise+1e-9);
                previous = next;
            }
        }
    }

    @Test public void starStretchOverlapsTheReturnToTheSeatAndThePlanetOverlapsBraking() {
        assertEquals(0,ramp(0,0,42),0);
        assertEquals(1,ramp(TAKEOFF,48,TAKEOFF-48),0);
        assertTrue(ramp(TAKEOFF,STRETCH_START,STRETCH) > .1);
        assertTrue(PLANET >= CRUISE && PLANET + 12 < CRUISE + BRAKE);
        assertEquals(1,ramp(TRANSFER,STRETCH_START,STRETCH),0);
        assertEquals(0,ease(-1),0);
        assertEquals(1,ease(2),0);
        assertEquals(.5,ease(.5),0);
        assertTrue(ease(.01)<.00002 && 1-ease(.99)<.00002);
    }

    @Test public void wipeMovesRightAndStaysClosedAcrossTheTerrainCut() {
        assertEquals(-3, wipeLeft(WIPE_START), 0);
        assertEquals(1, wipeLeft(WIPE_END), 0);
        assertTrue(PLANET_PASS < TERRAIN_CUT && TERRAIN_CUT < WIPE_REVEAL && WIPE_END < APPROACH);
        for (int tick = PLANET_PASS; tick <= WIPE_REVEAL; tick++) {
            assertEquals(-1, wipeLeft(tick), 0);
        }
        for (int tick = WIPE_START; tick < WIPE_END; tick++) {
            assertTrue(wipeLeft(tick) <= wipeLeft(tick + 1));
        }
        int center = WIPE_START + WIPE_TRAVEL / 2;
        double step = wipeLeft(center + 1) - wipeLeft(center);
        assertEquals(step, wipeLeft(center + 2) - wipeLeft(center + 1), 1e-9);
        center = WIPE_REVEAL + WIPE_TRAVEL / 2;
        assertEquals(step, wipeLeft(center + 1) - wipeLeft(center), 1e-9);
    }
}
