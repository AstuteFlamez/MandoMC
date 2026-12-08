package net.mandomc.gameplay.tactical;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;

record TacticalCatalog(List<Planet> planets, List<Group> groups, List<Biome> biomes, List<Entry> entries, Map<String, Entry> byMob) {
    private static final String FILE = "mobs/tactical-guide.yml";

    enum Rarity { COMMON, UNCOMMON, RARE, BOSS }

    record Planet(String id, String name, NamespacedKey icon) {}

    record Group(String id, String name, NamespacedKey icon) {}

    record Biome(String id, String name, Planet planet, NamespacedKey key, NamespacedKey icon, Rarity rarity) {}

    record Entry(String id, String mob, String name, Planet planet, Group group, String location, Rarity rarity,
                 NamespacedKey portrait, String description, List<Biome> biomes) {}

    static TacticalCatalog read(ConfigurationSection config) {
        if (config.getInt("schema-version") != 1) throw invalid("schema-version");
        var planets = new LinkedHashMap<String, Planet>();
        for (var id : section(config, "planets").getKeys(false)) {
            String path = "planets." + id;
            planets.put(id, new Planet(id, text(config, path + ".name"), key(config, path + ".icon")));
        }
        var groups = new LinkedHashMap<String, Group>();
        for (var id : section(config, "groups").getKeys(false)) {
            String path = "groups." + id;
            groups.put(id, new Group(id, text(config, path + ".name"), key(config, path + ".icon")));
        }
        var biomes = new LinkedHashMap<String, Biome>();
        var biomeSection = config.getConfigurationSection("biomes");
        if (biomeSection != null) for (var id : biomeSection.getKeys(false)) {
            String path = "biomes." + id;
            var planet = planets.get(text(config, path + ".planet"));
            if (planet == null) throw invalid(path + ".planet");
            biomes.put(id, new Biome(id, text(config, path + ".name"), planet,
                    key(config, path + ".key"), key(config, path + ".icon"), rarity(config, path)));
        }
        var entries = new LinkedHashMap<String, Entry>();
        for (var id : section(config, "entries").getKeys(false)) {
            String path = "entries." + id;
            if (!id.matches("[a-z0-9_]+")) throw invalid(path);
            var planet = planets.get(text(config, path + ".planet"));
            var group = groups.get(text(config, path + ".group"));
            if (planet == null) throw invalid(path + ".planet");
            if (group == null) throw invalid(path + ".group");
            var habitats = config.getStringList(path + ".biomes").stream().map(biomeId -> {
                var biome = biomes.get(biomeId);
                if (biome == null || !biome.planet().equals(planet)) throw invalid(path + ".biomes." + biomeId);
                return biome;
            }).distinct().toList();
            String mob = text(config, path + ".mythic-mob");
            var entry = new Entry(id, mob, text(config, path + ".name"), planet, group,
                    text(config, path + ".location"), rarity(config, path), key(config, path + ".portrait"),
                    text(config, path + ".description"), habitats);
            if (entries.putIfAbsent(mob, entry) != null) throw invalid(path + ".mythic-mob (duplicate " + mob + ")");
        }
        var ordered = entries.values().stream()
                .sorted(Comparator.comparing(Entry::rarity).thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Entry::id))
                .toList();
        return new TacticalCatalog(List.copyOf(planets.values()), List.copyOf(groups.values()), List.copyOf(biomes.values()), ordered,
                Map.copyOf(entries));
    }

    List<Entry> entries(Planet planet, Group group) {
        return entries.stream()
                .filter(entry -> (planet == null || entry.planet().equals(planet))
                        && (group == null || entry.group().equals(group)))
                .toList();
    }

    private static Rarity rarity(ConfigurationSection config, String path) {
        try {
            return Rarity.valueOf(text(config, path + ".rarity").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException error) {
            throw invalid(path + ".rarity");
        }
    }

    private static ConfigurationSection section(ConfigurationSection config, String path) {
        var value = config.getConfigurationSection(path);
        if (value == null || value.getKeys(false).isEmpty()) throw invalid(path);
        return value;
    }

    private static String text(ConfigurationSection config, String path) {
        String value = config.getString(path);
        if (!config.isString(path) || value == null || value.isBlank()) throw invalid(path);
        return value;
    }

    private static NamespacedKey key(ConfigurationSection config, String path) {
        var key = NamespacedKey.fromString(text(config, path));
        if (key == null) throw invalid(path);
        return key;
    }

    private static IllegalArgumentException invalid(String path) {
        return new IllegalArgumentException(FILE + ": invalid or missing " + path);
    }
}
