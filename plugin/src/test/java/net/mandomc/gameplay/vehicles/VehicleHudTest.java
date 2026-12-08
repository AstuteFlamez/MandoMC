package net.mandomc.gameplay.vehicles;

import static org.junit.Assert.*;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.junit.Test;

public class VehicleHudTest {
    @Test public void freshNoticesExtendOnlyTheirRecipientsWindow() {
        var hud = new VehicleHud();
        var pilot = UUID.randomUUID();
        var gunner = UUID.randomUUID();
        var stats = Component.text("stats").insertion(VehicleHud.STATS);
        assertTrue(hud.allow(pilot, stats, 0));
        assertTrue(hud.allow(pilot, Component.text("Need torpedoes"), 10));
        assertFalse(hud.allow(pilot, stats, 250_000_000L));
        assertTrue(hud.allow(gunner, stats, 250_000_000L));
        assertTrue(hud.allow(pilot, Component.text("Reloading"), 1_900_000_000L));
        assertFalse(hud.allow(pilot, stats, 3_899_999_999L));
        assertTrue(hud.allow(pilot, stats, 3_900_000_000L));
        assertTrue(hud.allow(pilot, stats, 4_000_000_000L));
        hud.notice(pilot, 4_000_000_001L);
        hud.forget(pilot);
        assertTrue(hud.allow(pilot, stats, 4_000_000_002L));
    }
}
