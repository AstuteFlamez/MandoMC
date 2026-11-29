package net.mandomc.gameplay.jawa;
import java.io.InputStreamReader;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;
public class JawaSettingsTest {
    private YamlConfiguration config(){return YamlConfiguration.loadConfiguration(new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/mobs/jawas.yml"))));}
    @Test public void eachJawaGetsOneCompleteStableCategory(){
        var settings=JawaSettings.read(config());var random=new Random(17);var seen=new HashSet<String>();
        for(int i=0;i<1000;i++) {
            long seed=random.nextLong();var category=settings.category(seed);seen.add(category.id());
            assertTrue(settings.stock(seed).containsAll(settings.basicComponents()));assertEquals(settings.stock(seed),settings.stock(seed));
            assertEquals(settings.stock(seed).size(),new HashSet<>(settings.stock(seed)).size());
            assertTrue(settings.stock(seed).size()>=settings.basicComponents().size()+settings.advancedMinimum());
            assertTrue(settings.stock(seed).size()<=settings.basicComponents().size()+settings.advancedMaximum());
        }
        assertEquals(settings.categories().size(),seen.size());
        var all=settings.categories().stream().flatMap(c->c.offers().stream()).toList();
        assertEquals(settings.supplies().size(),all.size());assertEquals(new HashSet<>(settings.supplies()),new HashSet<>(all));
    }
    @Test public void incompleteUnknownAndDuplicateCategoryAssignmentsAreRejected(){
        for(List<String> ids:List.of(List.<String>of(),List.of("not_an_offer"),List.of("oak","oak"),List.of("wheat_seeds"))){
            var config=config();config.set("shop.categories.saplings.items",ids);assertThrows(IllegalArgumentException.class,()->JawaSettings.read(config));
        }
        var config=config();config.set("shop.categories.end",null);assertThrows(IllegalArgumentException.class,()->JawaSettings.read(config));
    }
    @Test public void configuredGroupsCannotOutnumberAvailableCategories(){
        var config=config();config.set("spawning.group-max",8);
        // All supplies still belong to a category, but only seven distinct categories remain.
        var end=config.getStringList("shop.categories.end.items");var utility=new ArrayList<>(config.getStringList("shop.categories.utility.items"));utility.addAll(end);
        config.set("shop.categories.utility.items",utility);config.set("shop.categories.end",null);
        assertThrows(IllegalArgumentException.class,()->JawaSettings.read(config));
    }
    @Test public void invalidPopulationAndPricesFailBeforeSpawning(){
        for(String path:List.of("spawning.group-max","spawning.world-cap","spawning.min-distance")){
            var config=config();config.set(path,0);assertThrows(IllegalArgumentException.class,()->JawaSettings.read(config));
        }
        var config=config();config.set("shop.supplies.oak.price","-1");assertThrows(IllegalArgumentException.class,()->JawaSettings.read(config));
    }
    @Test public void grayBuysCanonicalMetalsHideAndPartsInsteadOfReplacedVanillaMaterials(){
        var settings=JawaSettings.read(config());var items=settings.purchases().stream().map(JawaSettings.Offer::item).toList();
        assertTrue(items.containsAll(List.of("bantha_hide","agrinium","durasteel","wiring_coil")));
        for(String item:List.of("minecraft:iron_ore","minecraft:iron_ingot","minecraft:diamond","minecraft:leather"))assertFalse(items.contains(item));
    }
    @Test public void allThreeCashCropsHaveStockAndBuybackRates() {
        var settings = JawaSettings.read(config());
        var payouts = Map.of("minecraft:bamboo", 100L, "minecraft:cactus", 200L, "minecraft:sugar_cane", 200L);
        for (var entry : payouts.entrySet()) {
            assertTrue(settings.supplies().stream().anyMatch(offer -> offer.item().equals(entry.getKey())));
            assertTrue(settings.purchases().stream().anyMatch(offer -> offer.item().equals(entry.getKey())
                    && offer.amount() == 1 && offer.price() == entry.getValue()));
        }
    }
    @Test public void wholeCreditBuybackCannotProfitFromBuyingTheSameItem() {
        var settings = JawaSettings.read(config());
        var prices = new JawaSellPrices(settings.purchases(), 100);
        for (var offer : settings.supplies()) {
            assertTrue(offer.id(), JawaPurchase.unitPrice(offer) >= prices.centsPerItem(offer.item()));
        }
        for (var offers : List.of(settings.basicComponents(), settings.advancedComponents())) {
            for (var offer : offers) {
                assertTrue(offer.id(), offer.price() >= offer.amount() * prices.centsPerItem(offer.item()));
            }
        }
    }
}
