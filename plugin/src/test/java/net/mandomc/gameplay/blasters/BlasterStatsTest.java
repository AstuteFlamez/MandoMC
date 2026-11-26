package net.mandomc.gameplay.blasters;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.HashSet;
import java.util.Locale;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

/** WeaponMechanics serializes the tooltip separately from the values it uses for firing. */
public class BlasterStatsTest {
    @Test public void catalogRarityMatchesEveryIssuedPlayerBadge() throws Exception {
        var common = Path.of("../server/config/common");
        var catalog = YamlConfiguration.loadConfiguration(common.resolve("mandomc/items/catalog.yml").toFile());
        var tiers = new java.util.HashMap<String, String>();
        var entries = catalog.getConfigurationSection("external-items");
        for (String key : entries.getKeys(false)) {
            if (entries.getString(key + ".kind").equals("weapon")) {
                tiers.put(entries.getString(key + ".vendor-id"), entries.getString(key + ".rarity", "common"));
            }
        }
        assertEquals(11, tiers.size());
        try (var files = Files.list(common.resolve("weaponmechanics"))) {
            for (var file : files.toList()) {
                var config = YamlConfiguration.loadConfiguration(file.toFile());
                for (String id : config.getKeys(false)) {
                    if (!tiers.containsKey(id)) continue;
                    String badge = "<white>" + catalog.getString("rarities." + tiers.remove(id))
                            + catalog.getString("categories.weapons");
                    assertEquals(id, badge, config.getStringList(id + ".Info.Weapon_Item.Lore").getFirst());
                }
            }
        }
        assertTrue(tiers.toString(), tiers.isEmpty());
    }

    @Test public void tooltipsMatchEveryHeatProfile() throws Exception {
        var common = Path.of("../server/config/common");
        var capacities = YamlConfiguration.loadConfiguration(common.resolve("mandomc/combat/blaster-heat.yml").toFile())
                .getConfigurationSection("shots-to-overheat");
        var playerDamage = YamlConfiguration.loadConfiguration(common.resolve("mandomc/combat/player-blasters.yml").toFile())
                .getConfigurationSection("base-damage");
        var found = new HashSet<String>();
        var number = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));
        try (var files = Files.list(common.resolve("weaponmechanics"))) {
            for (var file : files.filter(path -> path.toString().endsWith(".yml")).toList()) {
                var config = YamlConfiguration.loadConfiguration(file.toFile());
                for (var id : config.getKeys(false)) {
                    if (!capacities.contains(id)) continue;
                    assertTrue(id, found.add(id));
                    var weapon = config.getConfigurationSection(id);
                    assertFalse(id, weapon.contains("Reload"));
                    var name = MiniMessage.miniMessage().deserialize(weapon.getString("Info.Weapon_Item.Name"));
                    for (var part : name.iterable(ComponentIteratorType.DEPTH_FIRST)) {
                        assertNotEquals(id, TextDecoration.State.TRUE, part.decoration(TextDecoration.BOLD));
                        assertNotEquals(id, TextDecoration.State.TRUE, part.decoration(TextDecoration.ITALIC));
                    }
                    var lines = weapon.getStringList("Info.Weapon_Item.Lore").stream()
                            .map(line -> line.replaceAll("<[^>]+>", "")).toList();
                    assertTrue(id, lines.contains("Damage " + number.format(playerDamage.getDouble(id, weapon.getDouble("Damage.Base_Damage"))) + " HP per bolt"));
                    assertTrue(id, lines.contains("Accuracy " + number.format(weapon.getDouble("Shoot.Spread.Base_Spread")) + " base spread (lower is tighter)"));
                    assertTrue(id, lines.contains("Shots to overheat " + capacities.getInt(id)));
                    int delay = weapon.getInt("Shoot.Delay_Between_Shots");
                    var burst = weapon.getConfigurationSection("Shoot.Burst");
                    if (burst == null) {
                        double rate = 20.0 / delay;
                        assertTrue(id, lines.contains("Fire rate " + number.format(rate) + (rate == 1 ? " shot/s" : " shots/s")));
                    } else {
                        assertTrue(id, lines.contains("Fire rate " + burst.getInt("Shots_Per_Burst") + "-shot burst · "
                                + number.format(burst.getInt("Ticks_Between_Each_Shot") / 20.0) + "s between bolts"));
                        assertTrue(id, lines.contains("Trigger delay " + number.format(delay / 20.0) + "s"));
                    }
                }
            }
        }
        assertEquals(capacities.getKeys(false), found);
    }
}
