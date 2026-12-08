package net.mandomc.gameplay.trophies;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.util.Vector;
import org.junit.Test;
import static org.junit.Assert.*;

public class EWebWeaponTest {
    private YamlConfiguration config() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                getClass().getResourceAsStream("/combat/e-web.yml"), StandardCharsets.UTF_8));
    }

    @Test public void damageFallsFromDirectHitToBlastEdgeAndStopsAtTheRadius() {
        var balance = new EWebWeapon.Balance(config());
        assertEquals(80, balance.range(), 0);
        assertEquals(4.5, balance.speed(), 0);
        assertEquals(20, balance.cooldown());
        assertEquals(18, balance.damage(0), 0);
        assertEquals(12, balance.damage(2.5), 0);
        assertEquals(6, balance.damage(5), 0);
        assertEquals(0, balance.damage(5.01), 0);
    }

    @Test public void invalidTuningCannotProduceUnboundedShots() {
        var yaml = config();
        yaml.set("range", Double.POSITIVE_INFINITY);
        assertThrows(IllegalArgumentException.class, () -> new EWebWeapon.Balance(yaml));
        yaml.set("range", 80);
        yaml.set("edge-damage", 1000);
        assertThrows(IllegalArgumentException.class, () -> new EWebWeapon.Balance(yaml));
        yaml.set("edge-damage", 6);
        yaml.set("cooldown-ticks", 0);
        assertThrows(IllegalArgumentException.class, () -> new EWebWeapon.Balance(yaml));
    }

    @Test public void existingConfigsGetNormalBoltSpeedAndRejectNonfiniteOrUnboundedSpeeds() {
        var yaml = config();
        yaml.set("bolt-speed-blocks-per-tick", null);
        assertEquals(4.5, new EWebWeapon.Balance(yaml).speed(), 0);
        for (double speed : new double[] { 0, Double.NaN, Double.POSITIVE_INFINITY, 17 }) {
            yaml.set("bolt-speed-blocks-per-tick", speed);
            assertThrows(IllegalArgumentException.class, () -> new EWebWeapon.Balance(yaml));
        }
    }

    @Test public void firstProtectedOrUnloadedVoxelClipsRightAtItsFace() {
        var start = new Location(null, -1.25, 280.5, 0);
        assertEquals(1.25, EWebWeapon.safeDistance(start, new Vector(1, 0, 0), 80,
                cell -> cell.getBlockX() < 0), .0001);
        assertEquals(14.75, EWebWeapon.safeDistance(start, new Vector(-1, 0, 0), 80,
                cell -> cell.getBlockX() >= -16), .0001);
        assertEquals(0, EWebWeapon.safeDistance(start, new Vector(1, 0, 0), 80, cell -> false), 0);
        assertEquals(80, EWebWeapon.safeDistance(start, new Vector(0, -1, 0), 80, cell -> true), 0);
        assertEquals(-1.25, start.getX(), 0);
    }

    @Test public void diagonalRayCannotSkipAThinProtectedCorner() {
        var start = new Location(null, .999, 80, .996);
        double safe = EWebWeapon.safeDistance(start, new Vector(1, 0, 1).normalize(), 80,
                cell -> cell.getBlockX() != 1 || cell.getBlockZ() != 0);
        assertTrue(safe > 0 && safe < .002);
    }
}
