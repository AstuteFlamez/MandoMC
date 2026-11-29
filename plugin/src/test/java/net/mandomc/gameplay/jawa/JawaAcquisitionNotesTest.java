package net.mandomc.gameplay.jawa;
import java.io.InputStreamReader;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;
public class JawaAcquisitionNotesTest {
    @Test public void ordinarySuppliesPointToGatheringAndCraftingSources(){
        var config=YamlConfiguration.loadConfiguration(new InputStreamReader(getClass().getResourceAsStream("/items/recipes.yml")));
        var sources = Map.of(
                "bantha_hide", "Banthas drop", "minecraft:string", "fishing rod",
                "minecraft:paper", "sugar cane", "minecraft:oak_log", "oak sapling",
                "minecraft:stick", "planks", "minecraft:lapis_lazuli", "No current survival source");
        sources.forEach((id, source) -> {
            String note = config.getString("sources." + id, "");
            assertTrue(id, note.contains(source));
            assertFalse(id, note.contains("Batuu"));
        });
        assertTrue(config.getString("sources.jawa_ionization_blaster").contains("Tatooine wilderness"));
        assertTrue(config.getString("sources.ee3").contains("Boba Fett"));
        assertTrue(config.getString("sources.cycler_rifle").contains("Tusken Raiders"));
        assertTrue(config.getString("sources.wiring_coil").contains("brown Jawas on Tatooine"));
    }
}
