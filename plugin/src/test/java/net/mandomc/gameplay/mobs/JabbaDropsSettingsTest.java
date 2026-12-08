package net.mandomc.gameplay.mobs;

import java.io.InputStreamReader;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class JabbaDropsSettingsTest {
    private YamlConfiguration config() {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/mobs/drops/jabba.yml"))));
    }

    @Test public void preservesIndependentRollsAndBounds() {
        var settings = JabbaDropsSettings.read(config());
        var random = new Random(36);
        for (String name : settings.mobs().keySet().stream().sorted().toList()) {
            var rule = settings.mobs().get(name);
            int weapons = 0, ammo = 0;
            for (int i = 0; i < 10000; i++) {
                var drops = rule.roll(random);
                assertTrue(drops.size() <= 1 + rule.ammoRolls() + rule.salvage().maximum() + rule.extras().size());
                long parts=drops.stream().filter(rule.salvage().pool()::contains).count();
                assertTrue(parts>=rule.salvage().minimum() && parts<=rule.salvage().maximum());
                assertTrue(drops.stream().filter(rule.weapon()::equals).count() <= 1);
                if (rule.guaranteeEquipment()) {
                    assertTrue(drops.contains(rule.weapon())
                            || rule.extras().stream().filter(JabbaDropsSettings.Extra::countsAsEquipment)
                                    .anyMatch(extra -> drops.contains(extra.item())));
                }
                weapons += drops.stream().filter(rule.weapon()::equals).count();
                ammo += drops.stream().filter(rule.ammo()::equals).count();
            }
            double rate = rule.weaponChance();
            if (rule.guaranteeEquipment()) {
                rate += (1 - rate) * rule.extras().stream().filter(JabbaDropsSettings.Extra::countsAsEquipment)
                        .mapToDouble(extra -> 1 - extra.chance())
                        .reduce(1.0, (a, b) -> a * b);
            }
            assertEquals(10000 * rate, weapons, Math.max(1, 6 * Math.sqrt(10000 * rate * (1 - rate))));
            assertEquals(10000 * rule.ammoRolls() * rule.ammoChance(), ammo,
                    Math.max(1, 6 * Math.sqrt(10000 * rule.ammoRolls() * rule.ammoChance() * (1 - rule.ammoChance()))));
        }
    }

    @Test public void dinsBladeIsAnIndependentBonusAlongsideHisGuaranteedFirearm() {
        var config = config();
        assertEquals(0.25, config.getDouble("drops.DinDjarin.bonus-drops.vibroblade"), 0);
        config.set("drops.DinDjarin.bonus-drops.vibroblade", 1.0);
        config.set("drops.DinDjarin.weapon-chance", 0.0);
        config.set("drops.DinDjarin.equipment.amban", 0.0);
        var rule = JabbaDropsSettings.read(config).mobs().get("DinDjarin");
        assertEquals(List.of("vibroblade", "ib94"), rule.roll(new Random(1)));
        config.set("drops.DinDjarin.bonus-drops.vibroblade", 0.0);
        assertEquals(List.of("ib94"), JabbaDropsSettings.read(config).mobs().get("DinDjarin").roll(new Random(1)));
    }

    @Test public void noMobAwardsRetiredBlasterCells() {
        JabbaDropsSettings.read(config()).mobs().forEach((name, rule) -> assertEquals(name, 0, rule.ammoRolls()));
    }

    @Test public void equipmentRollsAreIndependentAndDoNotReplaceOriginalLoot() {
        var config=config();config.set("drops.BobaFett.equipment.boba_jetpack",1.0);
        config.set("drops.BobaFett.equipment.boba_flamethrower",1.0);
        var rule=JabbaDropsSettings.read(config).mobs().get("BobaFett");
        var random=new Random(2);
        for(int i=0;i<100;i++) {
            var drops=rule.roll(random);assertEquals(1,drops.stream().filter("boba_jetpack"::equals).count());
            assertEquals(1,drops.stream().filter("boba_flamethrower"::equals).count());
        }
        config.set("drops.BobaFett.equipment.boba_jetpack",0.0);
        assertFalse(JabbaDropsSettings.read(config).mobs().get("BobaFett").roll(random).contains("boba_jetpack"));
        config.set("drops.BobaFett.equipment.boba_jetpack",Double.NaN);
        assertThrows(IllegalArgumentException.class,()->JabbaDropsSettings.read(config));
    }

    @Test public void deployedJawaSalvageSurvivesEquipmentExtension() {
        var live = YamlConfiguration.loadConfiguration(new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/mobs/drops/jabba.yml"))));
        var settings = JabbaDropsSettings.read(live);
        var jawa = settings.mobs().get("JawaBrown");
        assertEquals("jawa_ionization_blaster", jawa.weapon());
        var random = new Random(17);
        for (int i = 0; i < 1000; i++) {
            long parts = jawa.roll(random).stream().filter(jawa.salvage().pool()::contains).count();
            assertTrue(parts >= 1 && parts <= 2);
        }
        var original = new JabbaDropsSettings.Drop(jawa.weapon(), jawa.weaponChance(), jawa.ammo(),
                jawa.ammoChance(), jawa.ammoRolls(), jawa.salvage());
        assertEquals(original.roll(new Random(9)), jawa.roll(new Random(9)));
        live.set("drops.JawaBrown.salvage.maximum", 9);
        assertThrows(IllegalArgumentException.class, () -> JabbaDropsSettings.read(live));
    }

    @Test public void zeroAndFullChancesAreExact() {
        assertEquals(List.of(), new JabbaDropsSettings.Drop("axe", 0, "cell", 0, 3).roll(new Random(1)));
        assertEquals(List.of("axe", "cell", "cell", "cell"),
                new JabbaDropsSettings.Drop("axe", 1, "cell", 1, 3).roll(new Random(1)));
    }

    @Test public void salvagePoolAndCountsAreValidated() {
        for(Object invalid:List.of(0,9,"two",1.5)) {
            var config=config();config.set("drops.JawaBrown.salvage.maximum",invalid);
            assertThrows(IllegalArgumentException.class,()->JabbaDropsSettings.read(config));
        }
        var config=config();config.set("drops.JawaBrown.salvage.pool",List.of());
        assertThrows(IllegalArgumentException.class,()->JabbaDropsSettings.read(config));
    }
    @Test public void rejectsInvalidConfigurationBeforeRegisteringDrops() {
        for (Object value : List.of(-0.1, 1.1, Double.NaN, Double.POSITIVE_INFINITY)) {
            var config = config(); config.set("drops.QuarrenGuard.weapon-chance", value);
            assertThrows(IllegalArgumentException.class, () -> JabbaDropsSettings.read(config));
        }
        for (Object value : List.of(-1, 65, 1.5, "three")) {
            var config = config(); config.set("drops.QuarrenGuard.ammo-rolls", value);
            assertThrows(IllegalArgumentException.class, () -> JabbaDropsSettings.read(config));
        }
        var config = config(); config.set("drops.QuarrenGuard.ammo-rolls", 1); config.set("drops.QuarrenGuard.ammo", "");
        assertThrows(IllegalArgumentException.class, () -> JabbaDropsSettings.read(config));
        config.set("drops.QuarrenGuard", null);
        assertThrows(IllegalArgumentException.class, () -> JabbaDropsSettings.read(config));
    }
}
