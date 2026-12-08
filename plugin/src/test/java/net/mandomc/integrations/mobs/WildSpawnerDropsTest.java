package net.mandomc.integrations.mobs;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class WildSpawnerDropsTest {
    @Test public void shippedAndLegacyConfigsBothAwardOnePercent() throws Exception {
        var legacy = new YamlConfiguration();
        assertEquals(0.01, WildSpawnerDrops.chance(legacy), 0);
        try (var in = Objects.requireNonNull(getClass().getResourceAsStream("/mobs/spawners.yml"))) {
            var shipped = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            assertEquals(0.01, shipped.getDouble("wild-drop-chance", -1), 0);
            assertEquals(0.01, WildSpawnerDrops.chance(shipped), 0);
        }
    }

    @Test public void rejectsInvalidRatesAndAcceptsExactEndpoints() {
        var config = new YamlConfiguration();
        for (var invalid : List.of(-0.01, 1.01, Double.NaN, Double.POSITIVE_INFINITY, "1%")) {
            config.set("wild-drop-chance", invalid);
            assertThrows(IllegalArgumentException.class, () -> WildSpawnerDrops.chance(config));
        }
        for (int valid : List.of(0, 1)) {
            config.set("wild-drop-chance", valid);
            assertEquals(valid, WildSpawnerDrops.chance(config), 0);
        }
    }
}
