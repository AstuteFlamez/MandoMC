package net.mandomc.gameplay.trophies;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class EWebHeatTest {
    private final EWebHeat.Rules rules = new EWebHeat.Rules(YamlConfiguration.loadConfiguration(new InputStreamReader(
            getClass().getResourceAsStream("/combat/e-web.yml"), StandardCharsets.UTF_8)));

    @Test public void eightSuccessfulShotsLockTheTurretForFortyTicks() {
        var burst = EWebHeat.COLD;
        for (int shot = 0; shot < 8; shot++) {
            long now = 900 + 20L * shot;
            assertEquals(0, burst.lockedTicks(rules, now));
            burst = burst.fired(rules, now);
            assertEquals((shot + 1) / 8.0, (double) burst.remaining(rules, now) / rules.capacity(), 0);
        }
        long last = burst.lastShot();
        assertEquals(40, burst.lockedTicks(rules, last));
        assertEquals(rules.capacity() / 2, burst.remaining(rules, last + 20));
        assertSame(burst, burst.fired(rules, last + 20));
        assertEquals(1, burst.lockedTicks(rules, last + 39));
        assertEquals(0, burst.lockedTicks(rules, last + 40));
        assertEquals(0, burst.remaining(rules, last + 40));
        assertEquals(rules.capacity() / 8, burst.fired(rules, last + 40).stored());
    }

    @Test public void aBreakCoolsOnlyAfterTheDelayAndPreservesPartialHeat() {
        var burst = EWebHeat.COLD.fired(rules, 100).fired(rules, 120).fired(rules, 140);
        assertEquals(3 * rules.capacity() / 8, burst.remaining(rules, 170));
        assertEquals(rules.capacity() / 4, burst.remaining(rules, 175));
        assertEquals(0, burst.remaining(rules, 185));
        var refired = burst.fired(rules, 172);
        assertEquals(burst.remaining(rules, 172) + rules.capacity() / 8, refired.stored());
        assertEquals(refired.stored(), refired.remaining(rules, 202));
    }

    @Test public void existingConfigsUseTheShippedDefaultsAndInvalidValuesFailEarly() {
        assertEquals(rules, new EWebHeat.Rules(new YamlConfiguration()));
        assertThrows(IllegalArgumentException.class, () -> new EWebHeat.Rules(0, 30, 40));
        assertThrows(IllegalArgumentException.class, () -> new EWebHeat.Rules(8, -1, 40));
        assertThrows(IllegalArgumentException.class, () -> new EWebHeat.Rules(8, 30, 0));
    }
}
