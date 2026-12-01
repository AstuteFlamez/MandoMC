package net.mandomc.gameplay.tactical;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;

public class TacticalCatalogTest {
    private static YamlConfiguration defaults() throws Exception {
        try (var reader = new InputStreamReader(Objects.requireNonNull(
                TacticalCatalogTest.class.getResourceAsStream("/mobs/tactical-guide.yml")), StandardCharsets.UTF_8)) {
            var config = new YamlConfiguration();
            config.load(reader);
            return config;
        }
    }

    @Test
    public void ordersByRarityAndFiltersByPlanetAndGroup() throws Exception {
        var catalog = TacticalCatalog.read(defaults());
        var batuu = catalog.planets().getFirst();
        var tatooine = catalog.planets().get(1);
        var mandalore = catalog.planets().getLast();
        var jawas = catalog.groups().stream().filter(group -> group.id().equals("jawas")).findFirst().orElseThrow();
        assertEquals(16, catalog.entries().size());
        assertEquals(catalog.entries().stream().map(TacticalCatalog.Entry::rarity).sorted().toList(),
                catalog.entries().stream().map(TacticalCatalog.Entry::rarity).toList());
        assertEquals(List.of("JawaGray"), catalog.entries(batuu, jawas).stream().map(TacticalCatalog.Entry::mob).toList());
        assertEquals(List.of("JawaBrown"), catalog.entries(tatooine, jawas).stream()
                .map(TacticalCatalog.Entry::mob).toList());
        assertEquals(List.of("BeskarGunslinger", "BeskarSentry", "DinDjarin"),
                catalog.entries(mandalore, null).stream().map(TacticalCatalog.Entry::mob).toList());
        assertEquals("tusken_sniper", catalog.byMob().get("TuskenRaiderSniper").id());
        assertEquals("tusken_melee", catalog.byMob().get("TuskenRaiderMelee").id());
    }

    @Test
    public void rejectsDuplicateMythicIds() throws Exception {
        var config = defaults();
        config.set("entries.dewback.mythic-mob", "Bantha");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> TacticalCatalog.read(config))
                .getMessage().contains("duplicate Bantha"));
    }

    @Test
    public void rejectsMissingLocationAndUnknownGroup() throws Exception {
        var config = defaults();
        config.set("entries.bantha.location", null);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> TacticalCatalog.read(config))
                .getMessage().contains("entries.bantha.location"));
        config.set("entries.bantha.location", "Wilderness");
        config.set("entries.bantha.group", "unknown");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> TacticalCatalog.read(config))
                .getMessage().contains("entries.bantha.group"));
    }
}
