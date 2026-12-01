package net.mandomc.gameplay.mobs;

import java.util.List;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;

record BiomeEncounters(List<Rule> rules, Set<String> additionalGround) {
    private static final Set<String> TYPES = Set.of("GamorreanGuard", "QuarrenGuard", "TwilekGuard", "JawaGrayWanderer");

    record Rule(NamespacedKey world, NamespacedKey biome, String mob, int min, int max, double chance,
                int intervalTicks) {
        boolean matches(Location at) {
            return at.getWorld() != null && at.getWorld().getKey().equals(world) && at.getBlock().getBiome().getKey().equals(biome);
        }
    }

    static BiomeEncounters read(ConfigurationSection config) {
        if (config.getInt("schema-version") != 1) throw new IllegalArgumentException("mobs/biome-encounters.yml: schema");
        var groups = config.getConfigurationSection("encounters");
        if (groups == null) return new BiomeEncounters(List.of(), Set.of());
        var rules = groups.getKeys(false).stream().map(id -> {
            var world = NamespacedKey.fromString(groups.getString(id + ".world", ""));
            var biome = NamespacedKey.fromString(groups.getString(id + ".biome", ""));
            String mob = groups.getString(id + ".mob", "");
            int min = groups.getInt(id + ".minimum"), max = groups.getInt(id + ".maximum");
            double chance = groups.getDouble(id + ".chance", -1);
            int seconds = groups.getInt(id + ".interval-seconds");
            if (world == null || biome == null || !TYPES.contains(mob) || min < 1 || max < min || max > 4
                    || !Double.isFinite(chance) || chance <= 0 || chance > 1 || seconds < 10 || seconds > 3600) {
                throw new IllegalArgumentException("mobs/biome-encounters.yml: invalid encounter " + id);
            }
            return new Rule(world, biome, mob, min, max, chance, seconds * 20);
        }).toList();
        return new BiomeEncounters(rules, Set.copyOf(config.getStringList("additional-ground")));
    }
}
