package net.mandomc.gameplay.vehicles;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class VehicleSkinTest {
    @Test
    public void restoresTiesWithTheRetiredSkinToFactory() {
        assertEquals(VehicleSkin.FACTORY, VehicleSkin.restore("tiefighter", "mining_guild"));
        assertNull(VehicleSkin.alternate("tiefighter"));
    }
}
