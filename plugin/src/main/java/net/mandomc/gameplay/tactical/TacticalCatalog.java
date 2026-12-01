package net.mandomc.gameplay.tactical;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;

record TacticalCatalog(List<Planet> planets, List<Group> groups, List<Entry> entries, Map<String, Entry> byMob) {
    private static final String FILE = "mobs/tactical-guide.yml";

    enum Rarity { COMMON, UNCOMMON, RARE, BOSS }

    record Planet(String id, String name, NamespacedKey icon) {}

    record Group(String id, String name, NamespacedKey icon) {}

    record Entry(String id, String mob, String name, Planet planet, Group group, String location, Rarity rarity,
                 NamespacedKey portrait, String description) {}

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
        var entries = new LinkedHashMap<String, Entry>();
        for (var id : section(config, "entries").getKeys(false)) {
            String path = "entries." + id;
            if (!id.matches("[a-z0-9_]+")) throw invalid(path);
            var planet = planets.get(text(config, path + ".planet"));
            var group = groups.get(text(config, path + ".group"));
            if (planet == null) throw invalid(path + ".planet");
            if (group == null) throw invalid(path + ".group");
            Rarity rarity;
            try {
                rarity = Rarity.valueOf(text(config, path + ".rarity").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException error) {
                throw invalid(path + ".rarity");
            }
            String mob = text(config, path + ".mythic-mob");
            var entry = new Entry(id, mob, text(config, path + ".name"), planet, group,
                    text(config, path + ".location"), rarity, key(config, path + ".portrait"),
                    text(config, path + ".description"));
            if (entries.putIfAbsent(mob, entry) != null) throw invalid(path + ".mythic-mob (duplicate " + mob + ")");
        }
        var ordered = entries.values().stream()
                .sorted(Comparator.comparing(Entry::rarity).thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Entry::id))
                .toList();
        return new TacticalCatalog(List.copyOf(planets.values()), List.copyOf(groups.values()), ordered,
                Map.copyOf(entries));
    }

    List<Entry> entries(Planet planet, Group group) {
        return entries.stream()
                .filter(entry -> (planet == null || entry.planet().equals(planet))
                        && (group == null || entry.group().equals(group)))
                .toList();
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
