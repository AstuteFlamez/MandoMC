package net.mandomc.gameplay.jawa;
import java.io.InputStreamReader;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;
public class JawaAcquisitionNotesTest {
    @Test public void ordinarySuppliesPointToCurrentGrayShopCategories(){
        var config=YamlConfiguration.loadConfiguration(new InputStreamReader(getClass().getResourceAsStream("/items/recipes.yml")));
        for(String id:List.of("bantha_hide","minecraft:string","minecraft:paper","minecraft:oak_log","minecraft:stick")){
            String note=config.getString("sources."+id);assertTrue(id,note.contains("Batuu"));assertFalse(id,note.toLowerCase().contains("brown jawa"));
        }
        assertTrue(config.getString("sources.minecraft:string").contains("General Supplies"));
        assertTrue(config.getString("sources.minecraft:paper").contains("Farming"));
        assertTrue(config.getString("sources.minecraft:lapis_lazuli").contains("Electrum Dust into a Lapis Block"));
        assertTrue(config.getString("sources.jawa_ionization_blaster").contains("Tatooine wilderness"));
        assertTrue(config.getString("sources.ee3").contains("Boba Fett"));
        assertTrue(config.getString("sources.cycler_rifle").contains("Tusken Raiders"));
        assertTrue(config.getString("sources.wiring_coil").contains("brown Jawas on Tatooine"));
    }
}
