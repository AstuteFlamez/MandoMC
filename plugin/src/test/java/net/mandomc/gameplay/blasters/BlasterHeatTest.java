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
}
