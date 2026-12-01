package net.mandomc.gameplay.mobs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;

public class BiomeEncountersTest {
    @Test
    public void eachGuardHasItsOwnBiomeAndGamorreansAreRarer() throws Exception {
        var config = new YamlConfiguration();
        try (var in = new InputStreamReader(getClass().getResourceAsStream("/mobs/biome-encounters.yml"),
                StandardCharsets.UTF_8)) {
            config.load(in);
        }
        var rules = BiomeEncounters.read(config).rules();
        var tatooine = rules.stream().filter(rule -> rule.world().getKey().equals("tatooine_review")).toList();
        assertEquals(Set.of("jundland_canyons", "mesa_outliers", "red_sand_basin"),
                tatooine.stream().map(rule -> rule.biome().getKey()).collect(Collectors.toSet()));
        assertTrue(tatooine.stream().allMatch(rule -> rule.min() == 2));
        var gamorrean = tatooine.stream().filter(rule -> rule.mob().equals("GamorreanGuard")).findFirst().orElseThrow();
        assertEquals(4, gamorrean.max());
        assertTrue(tatooine.stream().filter(rule -> !rule.equals(gamorrean))
                .allMatch(rule -> rule.max() == 3 && rule.chance() > gamorrean.chance()));
    }
}
