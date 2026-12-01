package net.mandomc.gameplay.vehicles;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

public class VehicleSkinTest {
    @Test
    public void restoresTiesWithTheRetiredSkinToFactory() {
        assertEquals(VehicleSkin.FACTORY, VehicleSkin.restore("tiefighter", "mining_guild"));
        assertEquals(List.of(VehicleSkin.SABINE_WREN), VehicleSkin.alternates("tiefighter"));
        assertEquals(VehicleSkin.SABINE_WREN, VehicleSkin.restore("tiefighter", "sabine_wren"));
        assertEquals(VehicleSkin.FACTORY, VehicleSkin.restore("xwing", "sabine_wren"));
    }

    @Test
    public void restoresXwingSkinsAndKeepsSkinIdsVehicleSpecific() {
        assertEquals(List.of(VehicleSkin.BLUE_SQUADRON, VehicleSkin.PARTISAN_XWING, VehicleSkin.CARSON_TEVA),
                VehicleSkin.alternates("xwing"));
        assertEquals(List.of(VehicleSkin.PARTISAN_UWING), VehicleSkin.alternates("uwing"));
        assertEquals(VehicleSkin.BLUE_SQUADRON, VehicleSkin.restore("xwing", "blue_squadron"));
        assertEquals(VehicleSkin.PARTISAN_XWING, VehicleSkin.restore("xwing", "partisan_xwing"));
        assertEquals(VehicleSkin.PARTISAN_UWING, VehicleSkin.restore("uwing", "partisan_uwing"));
        assertEquals(VehicleSkin.CARSON_TEVA, VehicleSkin.restore("xwing", "carson_teva"));
        assertEquals(VehicleSkin.FACTORY, VehicleSkin.restore("xwing", "partisan_uwing"));
        assertEquals(VehicleSkin.FACTORY, VehicleSkin.restore("uwing", "partisan_xwing"));
        assertEquals(VehicleSkin.FACTORY, VehicleSkin.restore("uwing", "carson_teva"));
    }
}
