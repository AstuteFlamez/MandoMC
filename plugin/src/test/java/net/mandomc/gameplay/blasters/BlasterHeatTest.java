package net.mandomc.gameplay.blasters;

import org.junit.Test;
import static org.junit.Assert.*;

public class BlasterHeatTest {
    private final BlasterHeat hot = BlasterHeat.COLD.fire(100, 2).fire(104, 2);
    @Test public void onlyCompletedShotsBuildHeatAndStoredWeaponsCool() {
        assertFalse(hot.canFire(105));
        assertEquals(hot, hot.fire(105, 2));
        assertTrue(hot.canFire(164));
        assertEquals(0, BlasterHeat.COLD.fire(10, 7).remaining(2000));
    }
    @Test public void blueGoldAndMissUseExactlyOneAttempt() {
        assertSame(BlasterHeat.COLD, hot.vent(122));
        assertSame(BlasterHeat.COLD, hot.vent(129));
        var missed = hot.vent(130);
        assertEquals(BlasterHeat.Phase.MISSED, missed.phase());
        assertEquals(missed, missed.vent(143));
        var gold = hot.vent(143);
        assertEquals(BlasterHeat.Phase.GOLD, gold.phase());
        assertEquals(gold, gold.fire(202, 5));
        assertEquals(2000, gold.fire(203, 5).stored());
        assertEquals(BlasterHeat.Phase.MISSED, hot.vent(149).phase());
    }
    @Test public void missedVentStartsOneFullLockoutFromThePress() {
        // An unattended overheat would clear at 164. Miss just before that deadline.
        var missed = hot.vent(163);
        assertEquals(BlasterHeat.MAX, missed.remaining(163));
        assertFalse(missed.canFire(164));
        assertEquals(missed, missed.vent(184));
        for (long tick = 163; tick < 223; tick++) {
            assertFalse(missed.canFire(tick));
            assertSame(missed, missed.vent(tick).fire(tick, 5));
        }
        assertTrue(missed.canFire(223));
        assertTrue(hot.canFire(164));
    }
    @Test public void earlyManualVentBlocksFireAndCannotEarnGold() {
        var partial = BlasterHeat.COLD.fire(100, 2).vent(102);
        assertFalse(partial.canFire(103));
        assertEquals(partial, partial.vent(107));
        assertTrue(partial.canFire(142));
        for (int capacity : new int[]{4, 20, 100}) {
            var single = BlasterHeat.COLD.fire(100, capacity).vent(101);
            for (long tick = 101; tick < 141; tick++) {
                assertFalse(single.canFire(tick));
                assertSame(single, single.vent(tick).fire(tick, capacity));
            }
            assertTrue(single.canFire(141));
        }
    }

    @Test public void xwingVentScalesCoolingAndTimingWindowsButKeepsTheShortGoldBonus() {
        var warm = BlasterHeat.cold(5).fire(100, 2);
        var manual = warm.vent(140);
        assertFalse(manual.canFire(339));
        assertTrue(manual.canFire(340));
        var overheated = warm.fire(140, 2);
        assertFalse(overheated.canFire(439));
        assertTrue(overheated.canFire(440));
        assertEquals(BlasterHeat.Window.NONE, overheated.window(229));
        assertEquals(BlasterHeat.Window.BLUE, overheated.window(230));
        assertEquals(warm.stored(), overheated.vent(230).fire(231, 2).stored());
        assertEquals(5, overheated.vent(230).ventTimeMultiplier());
        var gold = overheated.vent(335);
        assertEquals(BlasterHeat.Phase.GOLD, gold.phase());
        assertSame(gold, gold.fire(394, 2));
        assertEquals(warm.stored(), gold.fire(395, 2).stored());
        var missed = overheated.vent(439);
        assertFalse(missed.canFire(738));
        assertTrue(missed.canFire(739));
    }
}
