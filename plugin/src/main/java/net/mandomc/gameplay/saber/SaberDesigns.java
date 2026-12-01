package net.mandomc.gameplay.saber;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.mandomc.gameplay.items.ItemCatalog;
import net.mandomc.gameplay.items.RecipeDefinition;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

public final class SaberDesigns {
    public static final List<String> HILTS = List.of("single_hilt", "double_hilt", "crossguard_hilt");
    public static final Set<String> LEGACY_HILTS = Set.of("straight_hilt", "great_hilt", "whip_hilt", "pike_hilt", "fang_hilt");

    public record Design(String id, String hilt, String crystal) { }

    private record Inputs(String hilt, String crystal) { }

    private final Map<Inputs, List<Design>> choices = new LinkedHashMap<>();
    private final Map<String, Design> designs = new LinkedHashMap<>();
    private final List<String> parts;
    private final Set<String> crystals;

    public SaberDesigns(ConfigurationSection config) {
        if (config.getInt("schema-version") != 1) throw invalid("schema-version must be 1");
        parts = config.getStringList("assembly-parts");
        if (parts.size() != 3 || parts.stream().distinct().count() != 3) {
            throw invalid("assembly-parts must contain three distinct catalog items");
        }
        var groups = config.getConfigurationSection("designs");
        if (groups == null || !groups.getKeys(false).equals(Set.of("single", "double", "crossguard"))) {
            throw invalid("single, double and crossguard designs are required");
        }
        var single = groups.getConfigurationSection("single");
        if (single == null || single.getKeys(false).isEmpty()) throw invalid("crystal groups are required");
        crystals = Set.copyOf(single.getKeys(false));
        for (var hilt : HILTS) {
            var group = groups.getConfigurationSection(hilt.substring(0, hilt.length() - "_hilt".length()));
            if (group == null || !crystals.equals(group.getKeys(false))) {
                throw invalid("invalid hilt or missing crystal group for " + hilt);
            }
            for (String crystal : group.getKeys(false)) {
                var list = new ArrayList<Design>();
                for (String id : group.getStringList(crystal)) {
                    var design = new Design(id, hilt, crystal);
                    if (designs.putIfAbsent(id, design) != null) throw invalid("duplicate saber " + id);
                    list.add(design);
                }
                if (list.isEmpty()) throw invalid("no designs for " + hilt + " and " + crystal);
                choices.put(new Inputs(hilt, crystal), List.copyOf(list));
            }
        }
    }

    public void validate(ItemCatalog items, SaberSettings settings) {
        for (var id : List.of(parts, HILTS, List.copyOf(crystals)).stream().flatMap(List::stream).toList()) {
            if (!id.equals(items.identify(items.create(id)))) throw invalid("unknown assembly input " + id);
        }
        if (!designs.keySet().equals(settings.variants().keySet())) {
            throw invalid("combat sabers must match the designs");
        }
        for (var id : designs.keySet()) {
            var item = items.create(id);
            if (item == null || item.getType() != Material.SHIELD) throw invalid("unregistered saber " + id);
        }
    }

    private static IllegalArgumentException invalid(String message) {
        return new IllegalArgumentException("saber-designs.yml: " + message);
    }

    public boolean crystal(String id) { return id != null && crystals.contains(id); }
    public Design design(String id) { return designs.get(id); }
    public List<String> parts() { return parts; }
    public List<Design> choices(String hilt, String crystal) {
        return choices.getOrDefault(new Inputs(hilt, crystal), List.of());
    }

    public List<RecipeDefinition> recipes() {
        return designs.values().stream().map(design -> RecipeDefinition.workbench(design.id(), design.hilt(),
                design.crystal(), parts)).toList();
    }
}
