package net.mandomc.gameplay.tactical;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.mandomc.gameplay.mobs.JabbaDropsSettings;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;

public class TacticalDropsTest {
    private static YamlConfiguration config(String path) throws Exception {
        try (var in = new InputStreamReader(TacticalDropsTest.class.getResourceAsStream("/mobs/" + path),
                StandardCharsets.UTF_8)) {
            var cfg = new YamlConfiguration();
            cfg.load(in);
            return cfg;
        }
    }

    @Test
    public void reportsEffectiveChancesAndSharesBothWildernessJawaLootTables() throws Exception {
        var drops = new TacticalDrops(config("spawning.yml"), config("drops/bantha.yml").getConfigurationSection("drops"),
                config("drops/dewback.yml"), config("drops/massiff.yml"), config("spawners.yml"),
                JabbaDropsSettings.read(config("drops/jabba.yml")),
                List.of("weaponMechanicsWeapon{weapon=RelbyV10} 1 0.5"), true);
        assertEquals(.8825, row(drops, "BobaFett", "ee3").chance(), .00001);
        assertEquals(.85, row(drops, "DinDjarin", "ib94").chance(), .00001);
        assertEquals(.28, row(drops, "JawaBrown", "wiring_coil").chance(), .00001);
        assertEquals(2, row(drops, "JawaBrown", "wiring_coil").max());
        assertEquals(drops.forMob("JawaBrown"), drops.forMob("JawaGrayWanderer"));
        assertTrue(drops.forMob("JawaGray").isEmpty());
        assertEquals("wild", row(drops, "JawaGrayWanderer", "jawa_spawner").condition());
        assertEquals(.5, row(drops, "Bossk", "relby_v10").chance(), .00001);
        assertEquals(12, row(drops, "Bossk", "dioxis_grenade").min());
        assertEquals(20, row(drops, "Bossk", "dioxis_grenade").max());
    }

    private static TacticalDrops.Drop row(TacticalDrops drops, String mob, String item) {
        return drops.forMob(mob).stream().filter(row -> row.item().equals(item)).findFirst().orElseThrow();
    }
}
