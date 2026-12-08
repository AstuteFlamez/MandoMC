package net.mandomc.gameplay.tactical;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.mandomc.gameplay.mobs.JabbaDropsSettings;
import net.mandomc.gameplay.spawners.MobSpawners;
import net.mandomc.integrations.mobs.BosskCombat;
import net.mandomc.integrations.mobs.JawaMobs;
import net.mandomc.integrations.mobs.WildSpawnerDrops;
import org.bukkit.configuration.ConfigurationSection;

/** Projects the current mob loot rules as odds of getting at least one of each drop. */
public final class TacticalDrops {
    private static final Pattern RELBY = Pattern.compile(
            "weaponMechanicsWeapon\\{weapon=RelbyV10}\\s+(\\d+)\\s+([0-9.]+)", Pattern.CASE_INSENSITIVE);

    record Drop(String item, int min, int max, double chance, String condition) {}

    private final Map<String, List<Drop>> drops;

    public TacticalDrops(ConfigurationSection spawning, ConfigurationSection bantha, ConfigurationSection dewback,
                         ConfigurationSection massiff, ConfigurationSection spawners, JabbaDropsSettings jabba,
                         List<String> bosskDrops, boolean bosskEnabled) {
        var loot = new LinkedHashMap<String, List<Drop>>();
        if (jabba != null) {
            jabba.mobs().forEach((mob, rule) -> jabba(loot, mob, rule));
            add(loot, "Rancor", "rancor_skull", 1, 1, 1, "");
        }
        if (spawning.getBoolean("enabled")) {
            double tuskenChance = spawning.getDouble("weapon-drops.chance", 0.10);
            add(loot, "TuskenRaiderMelee", "gaffi_stick", 1, 1, tuskenChance, "");
            add(loot, "TuskenRaiderSniper", "cycler_rifle", 1, 1, tuskenChance, "");
            add(loot, "Bantha", "bantha_hide", bantha.getInt("minimum"), bantha.getInt("maximum"), 1, "adult");
            add(loot, "Bantha", "minecraft:brown_wool", bantha.getInt("wool-minimum", 1),
                    bantha.getInt("wool-maximum", 3), 1, "adult");
            add(loot, "Dewback", dewback.getString("item"), 1, 1, dewback.getDouble("chance"), "adult");
            add(loot, "Massiff", massiff.getString("item"), 1, 1, massiff.getDouble("chance"), "");
        }
        if (bosskEnabled) {
            for (String rule : bosskDrops) {
                var matcher = RELBY.matcher(rule.trim());
                if (matcher.matches()) {
                    int count = Integer.parseInt(matcher.group(1));
                    add(loot, "Bossk", "relby_v10", count, count, Double.parseDouble(matcher.group(2)), "");
                }
            }
            add(loot, "Bossk", "dioxis_grenade", BosskCombat.DIOXIS_MIN, BosskCombat.DIOXIS_MAX, 1, "");
        }
        double wildChance = WildSpawnerDrops.chance(spawners);
        MobSpawners.TYPES.forEach((item, mob) -> add(loot, mob, item, 1, 1, wildChance,
                mob.equals("Bantha") || mob.equals("Dewback") ? "wild-adult" : "wild"));
        loot.replaceAll((mob, rows) -> List.copyOf(rows));
        drops = Map.copyOf(loot);
    }

    List<Drop> forMob(String mob) {
        return drops.getOrDefault(JawaMobs.lootType(mob), List.of());
    }

    private static void jabba(Map<String, List<Drop>> loot, String mob, JabbaDropsSettings.Drop rule) {
        double weapon = rule.weaponChance();
        if (rule.guaranteeEquipment()) {
            double noEquipment = 1 - weapon;
            for (var extra : rule.extras()) {
                if (extra.countsAsEquipment()) noEquipment *= 1 - extra.chance();
            }
            weapon += noEquipment;
        }
        add(loot, mob, rule.weapon(), 1, 1, weapon, "");
        if (rule.ammoRolls() > 0) {
            int min = rule.ammoChance() == 1 ? rule.ammoRolls() : 1;
            add(loot, mob, rule.ammo(), min, rule.ammoRolls(),
                    1 - Math.pow(1 - rule.ammoChance(), rule.ammoRolls()), "");
        }
        var salvage = rule.salvage();
        for (var item : salvage.pool().stream().distinct().toList()) {
            double miss = 1 - salvage.pool().stream().filter(item::equals).count() / (double) salvage.pool().size();
            double chance = 0;
            for (int count = salvage.minimum(); count <= salvage.maximum(); count++) chance += 1 - Math.pow(miss, count);
            add(loot, mob, item, 1, salvage.maximum(), chance / (salvage.maximum() - salvage.minimum() + 1), "");
        }
        rule.extras().forEach(extra -> add(loot, mob, extra.item(), 1, 1, extra.chance(), ""));
    }

    private static void add(Map<String, List<Drop>> loot, String mob, String item, int min, int max,
                            double chance, String condition) {
        if (chance > 0) loot.computeIfAbsent(mob, ignored -> new ArrayList<>())
                .add(new Drop(item, min, max, chance, condition));
    }
}
