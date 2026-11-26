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
    @Test public void earlyManualVentBlocksFireAndCannotEarnGold() {
        var partial = BlasterHeat.COLD.fire(100, 2).vent(102);
        assertFalse(partial.canFire(103));
        assertEquals(partial, partial.vent(107));
        assertTrue(partial.canFire(111));
    }
}
