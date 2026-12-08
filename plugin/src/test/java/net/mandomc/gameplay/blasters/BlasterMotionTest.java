package net.mandomc.gameplay.blasters;

import org.junit.Test;
import static org.junit.Assert.*;

public class BlasterMotionTest {
    @Test public void uninterruptedMotionAcrossTheIdlePoseAndClockWrap() {
        var sprint = BlasterMotion.IDLE.advance(BlasterMotion.SPRINT, 23980);
        var aim = sprint.advance(BlasterMotion.AIM, 23997);
        double prior = aim.position(23999);
        for (int i = 1; i <= 56; i++) {
            double value = aim.position(23999 + i*.25);
            assertTrue(value > prior);
            prior = value;
        }
        assertEquals(BlasterMotion.AIM, prior, .0001);
        assertFalse(aim.advance(BlasterMotion.AIM, 24018).moving());
    }

    @Test public void freeingTheOtherHandPreservesTheGunTrajectoryAcrossClockWrap() {
        var gun = BlasterMotion.IDLE.advance(BlasterMotion.SPRINT, 23997).fire(23998);
        for (long tick = 23998; tick <= 24003; tick++) {
            int arm = gun.supportColor(tick);
            assertEquals(6, (arm >> 13) & 7);
            assertEquals(tick & 15, (arm >> 16) & 15);
            assertEquals(gun.color() & ~(127 << 13), arm & ~(127 << 13));
        }
    }

    @Test public void reversalAndBurstCarryTheCurrentPoseAndKick() {
        var raising = BlasterMotion.IDLE.advance(BlasterMotion.AIM, 100);
        var reversing = raising.advance(0, 103);
        assertEquals(raising.position(105), reversing.position(105), .125);
        assertTrue(reversing.position(105.1) > reversing.position(105));
        assertEquals(0, reversing.position(113), .0001);
        var first = raising.fire(100);
        var second = first.fire(102);
        assertEquals(first.kick(104), second.kick(104), .5);
        assertTrue(second.kick(105) > second.kick(104));
        assertEquals(0, second.kick(110), .0001);
        assertEquals(raising.position(105), second.position(105), .0001);
    }
}
