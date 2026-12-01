package net.mandomc.gameplay.tactical;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
        var tatooine = catalog.planets().getFirst();
        var mandalore = catalog.planets().getLast();
        assertEquals(16, catalog.entries().size());
        assertEquals(catalog.entries().stream().map(TacticalCatalog.Entry::rarity).sorted().toList(),
                catalog.entries().stream().map(TacticalCatalog.Entry::rarity).toList());
        assertEquals(List.of("Bantha", "Massiff", "Dewback", "Rancor"), mobs(catalog, tatooine, "Creatures"));
        assertEquals(List.of("JawaBrown"), mobs(catalog, tatooine, "Wanderers"));
        assertFalse(catalog.byMob().containsKey("JawaGray"));
        assertEquals(List.of("JawaGrayWanderer"), mobs(catalog, mandalore, "Wanderers"));
        assertEquals("mandalore:wastelands", catalog.byMob().get("JawaGrayWanderer").biomes().getFirst().key().toString());
        assertEquals("tatooine:jundland_canyons", catalog.byMob().get("GamorreanGuard").biomes().getFirst().key().toString());
        assertEquals("tatooine:mesa_outliers", catalog.byMob().get("TwilekGuard").biomes().getFirst().key().toString());
        assertEquals("tatooine:red_sand_basin", catalog.byMob().get("QuarrenGuard").biomes().getFirst().key().toString());
        assertEquals(List.of("GamorreanGuard", "QuarrenGuard", "TwilekGuard"),
                mobs(catalog, tatooine, "Hutt Clan"));
        assertEquals(List.of("BobaFett", "Bossk"), mobs(catalog, tatooine, "Bounty Hunters"));
        assertEquals(List.of("BeskarGunslinger", "BeskarSentry", "DinDjarin"),
                mobs(catalog, mandalore, "Mandalorians"));
        assertEquals("tusken_sniper", catalog.byMob().get("TuskenRaiderSniper").id());
        assertEquals("tusken_melee", catalog.byMob().get("TuskenRaiderMelee").id());
    }

    private static List<String> mobs(TacticalCatalog catalog, TacticalCatalog.Planet planet, String groupName) {
        var group = catalog.groups().stream().filter(value -> value.name().equals(groupName)).findFirst()
                .orElseThrow();
        return catalog.entries(planet, group).stream().map(TacticalCatalog.Entry::mob).toList();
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
