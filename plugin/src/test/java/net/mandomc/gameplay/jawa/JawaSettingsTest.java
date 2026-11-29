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
    @Test public void nativeItemsKeepTheirRateWhenNormalizedToCatalogItems() {
        var rates = new JawaSellPrices(JawaSettings.read(config()).purchases(), 100).configured();
        var aliases = new HashMap<>(Map.of("minecraft:leather", "bantha_hide", "minecraft:redstone", "electrum_dust"));
        net.mandomc.gameplay.items.MetalMaterials.FORMS.forEach((material, id) ->
                aliases.put("minecraft:" + material.name().toLowerCase(Locale.ROOT), id));
        for (var alias : aliases.entrySet()) {
            assertNotNull(alias.getValue(), rates.get(alias.getValue()));
            assertEquals(alias.getKey(), rates.get(alias.getValue()), rates.get(alias.getKey()));
        }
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

    @Test public void unitPricesAndOlderBundleOverridesCanCoexist() {
        var rows = config();
        rows.set("shop.purchases", null);
        rows.set("shop.purchases.minecraft:sand", 3);
        rows.set("shop.purchases.old_bundle.item", "agrinium");
        rows.set("shop.purchases.old_bundle.amount", 4);
        rows.set("shop.purchases.old_bundle.price", "10");
        var prices = new JawaSellPrices(JawaSettings.read(rows).purchases(), 100);
        assertEquals(300, prices.centsPerItem("minecraft:sand"));
        assertEquals(300, prices.centsPerItem("agrinium"));
        for (var invalid : List.of("0", "-1", "3.50")) {
            rows.set("shop.purchases.minecraft:sand", invalid);
            assertThrows(IllegalArgumentException.class, () -> JawaSettings.read(rows));
        }
    }

    @Test public void storageAndCosmeticConversionsPreserveTheBuybackValue() {
        var prices = new JawaSellPrices(JawaSettings.read(config()).purchases(), 100).configured();
        for (String metal : List.of("agrinium", "raw_agrinium", "electrum", "neuranium", "durasteel", "beskar")) {
            assertEquals(metal, 9 * prices.get(metal), prices.get(metal + "_block").longValue());
        }
        var recipes = YamlConfiguration.loadConfiguration(new InputStreamReader(
                Objects.requireNonNull(getClass().getResourceAsStream("/items/recipes.yml"))));
        var styles = recipes.getConfigurationSection("stonecutting");
        for (String key : styles.getKeys(false)) {
            var from = styles.getString(key + ".input");
            var to = styles.getString(key + ".result");
            assertNotNull("Unpriced style " + to, prices.get(to));
            assertEquals(key, prices.get(from), prices.get(to));
        }
    }
}
