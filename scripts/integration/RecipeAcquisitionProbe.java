package net.mandomc.verification;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.ConnectionState;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import com.github.retrooper.packetevents.util.mappings.SynchronizedRegistriesHandler;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.configuration.server.WrapperConfigServerRegistryData;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import java.util.*;
import java.util.function.Consumer;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.items.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipeAcquisitionProbe extends JavaPlugin {
    private int checks;
    private User packetViewer;
    @Override public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                boolean thermalOnly = Boolean.getBoolean("mandomc.thermal-recipe.fixture");
                verify(thermalOnly);
                getLogger().info((thermalOnly ? "THERMAL RECIPE" : "RECIPE ACQUISITION") + " PASSED: " + checks + " assertions");
            }
            catch (Throwable error) { getLogger().log(java.util.logging.Level.SEVERE, "RECIPE ACQUISITION FAILED", error); }
            finally {
                if (Bukkit.getPluginManager().getPlugin("JawaBuyerProbe") == null) Bukkit.shutdown();
            }
        }, 100);
    }
    private void check(boolean value, String reason) {
        if (!value) throw new IllegalStateException(reason);
        checks++;
    }
    private Object field(Object owner, String key) throws Exception {
        var field = owner.getClass().getDeclaredField(key);
        field.setAccessible(true);
        return field.get(owner);
    }
    private String plain(Component c) { return PlainTextComponentSerializer.plainText().serialize(c); }
    private void kyberTitles(MandoPlugin mando) throws Exception {
        var colors = Map.of("blue", NamedTextColor.BLUE, "red", NamedTextColor.RED,
                "green", NamedTextColor.GREEN, "yellow", NamedTextColor.YELLOW, "orange", NamedTextColor.GOLD,
                "purple", NamedTextColor.DARK_PURPLE, "white", NamedTextColor.WHITE, "black", NamedTextColor.DARK_GRAY);
        var badges = field(mando, "inventoryBadges");
        var packet = com.github.retrooper.packetevents.protocol.item.ItemStack.class;
        var tooltip = badges.getClass().getDeclaredMethod("tooltip", packet, boolean.class);
        var title = com.github.retrooper.packetevents.protocol.component.ComponentTypes.CUSTOM_NAME;
        tooltip.setAccessible(true);
        for (var crystal : colors.entrySet()) {
            var item = mando.items().create(crystal.getKey() + "_kyber");
            for (boolean legacy : List.of(false, true)) {
                if (legacy) item.editMeta(meta -> meta.getPersistentDataContainer().remove(ItemCatalog.ITEM_ID));
                var input = io.github.retrooper.packetevents.util.SpigotConversionUtil.fromBukkitItemStack(item);
                var shown = packet.cast(tooltip.invoke(badges, input, false)).getComponent(title).orElseThrow();
                check(crystal.getValue().equals(shown.color()), crystal.getKey() + " Kyber title uses its crystal color"
                        + (legacy ? " with its legacy item model" : " in inventory and wiki previews"));
            }
        }
    }
    private void verify(boolean thermalOnly) throws Exception {
        var mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        var world = Bukkit.getWorlds().getFirst();
        var actor = nativeTestPlayer(world, world.getSpawnLocation());
        actor.addAttachment(mando, "mandomc.recipes", true);
        verifyThermalRecipe(mando, actor);
        var command = Objects.requireNonNull(mando.getCommand("databank"));
        check(command.getName().equals("databank") && command.getUsage().equals("/databank [item]"),
                "Databank is the primary command and usage");
        for (String label : List.of("databank", "db", "wiki", "recipes", "recipe")) {
            actor.closeInventory();
            check(Bukkit.getPluginCommand(label) == command && Bukkit.dispatchCommand(actor, label)
                    && RecipeGuide.isMenu(actor.getOpenInventory().getTopInventory()), "/" + label + " opens the Databank");
            check(plain(actor.getOpenInventory().title()).equals("Item Databank"), "/" + label + " uses the Databank title");
        }
        var sabers = Arrays.stream(actor.getOpenInventory().getTopInventory().getContents())
                .filter(Objects::nonNull).map(ItemStack::getItemMeta).filter(Objects::nonNull)
                .filter(meta -> meta.hasDisplayName() && plain(meta.displayName()).equals("Category: Lightsabers"))
                .findFirst().orElseThrow();
        check(new NamespacedKey("mandomc", "databank/lightsabers").equals(sabers.getItemModel()),
                "the Lightsabers category uses the ignited saber icon");
        for (String id : List.of("neuranium_ore", "deepslate_neuranium_ore")) {
            check(!command.tabComplete(actor, "databank", new String[]{id}).contains(id),
                    "Databank tab completion excludes " + id);
            Bukkit.dispatchCommand(actor, "databank " + id);
            var inventory = actor.getOpenInventory().getTopInventory();
            check(plain(inventory.getItem(22).getItemMeta().displayName()).contains("No matching items"),
                    "Databank lookup excludes " + id);
        }
        if (thermalOnly) return;
        kyberTitles(mando);
        var recipes = (CraftingRecipes) field(mando, "craftingRecipes");
        var guide = (RecipeGuide) field(mando, "recipeGuide");
        var entriesMethod = RecipeGuide.class.getDeclaredMethod("entries");
        entriesMethod.setAccessible(true);
        var entries = (Map<String, String>) entriesMethod.invoke(guide);
        var config = (org.bukkit.configuration.ConfigurationSection) field(guide, "config");
        var hidden = Set.copyOf(config.getStringList("guide.hidden-results"));
        check(Collections.disjoint(entries.keySet(), hidden), "every hidden result is absent from the wiki index");
        check(entries.keySet().containsAll(List.of("neuranium_scrap", "neuranium", "neuranium_block")),
                "the Databank lists Neuranium scrap, ingot and storage block");
        check(hidden.containsAll(mando.items().ids("ammo")) && !entries.containsValue("ammo"), "ammo and its tab are hidden");
        check(hidden.containsAll(List.of("money_note", "purple_xwing", "shops_sign", "cantina_sign",
                "crates_sign", "leaderboards_sign")), "retired items and decorative signs are hidden");
        var kothRewards = Set.of("black_kyber", "koth_crate_key");
        for (String id : mando.items().ids()) {
            boolean visible = !hidden.contains(id) && (!kothRewards.contains(id) || mando.events().enabled("koth"));
            check(entries.containsKey(id) == visible, "catalog visibility for " + id);
        }
        var eventEntries = mando.events().getClass().getDeclaredField("entries");
        eventEntries.setAccessible(true);
        var originalEvents = (Map<String, net.mandomc.gameplay.events.EventRotation.Entry>) eventEntries.get(mando.events());
        var alternate = new HashMap<>(originalEvents);
        boolean enabled = !mando.events().enabled("koth");
        alternate.put("koth", new net.mandomc.gameplay.events.EventRotation.Entry("koth", 30, 1, enabled));
        try {
            eventEntries.set(mando.events(), alternate);
            var changed = (Map<?, ?>) entriesMethod.invoke(guide);
            for (var id : kothRewards) check(changed.containsKey(id) == enabled, "databank follows KOTH enablement for " + id);
        } finally {
            eventEntries.set(mando.events(), originalEvents);
        }
        check(entries.entrySet().stream().filter(entry -> entry.getValue().equals("vehicles")).map(Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toSet()).equals(Set.of("speederbike", "uwing", "xwing", "tiefighter")),
                "Vehicles contains the four rideable models");
        check(entries.get("jawa_ionization_blaster").equals("weapons"), "source-only blasters are browsable in Weapons");
        var completions = mando.getCommand("databank").tabComplete(actor, "databank", new String[]{""});
        check(Collections.disjoint(completions, hidden), "tab completion excludes every hidden result");
        check(completions.containsAll(List.of("deepslate_durasteel_ore", "minecraft:blue_dye", "electrum_dust")),
                "deepslate Durasteel, blue dye and Electrum Dust remain discoverable");
        var buttons = actor.getOpenInventory().getTopInventory();
        check(projectedLore(mando, actor, buttons.getItem(11)).equals(lore(buttons.getItem(11))),
                "category buttons keep their item count without a badge");
        verifyComponentCards(mando, actor, buttons, entries);
        verifyListedSources(actor, buttons, entries.keySet(), config);
        String sourcePath = "sources.minecraft:dandelion";
        String flowerSource = config.getString(sourcePath);
        try {
            for (String undocumented : Arrays.asList(null, config.getString("guide.unavailable"))) {
                config.set(sourcePath, undocumented);
                check(!mando.getCommand("databank").tabComplete(actor, "databank", new String[]{"minecraft:dandelion"})
                        .contains("minecraft:dandelion"), "undocumented dandelions are absent from tab completion");
                Bukkit.dispatchCommand(actor, "databank minecraft:dandelion");
                var result = actor.getOpenInventory().getTopInventory().getItem(22);
                check(plain(result.getItemMeta().displayName()).contains("No matching items"),
                        "undocumented dandelions are absent from search");
                Bukkit.dispatchCommand(actor, "databank minecraft:yellow_dye");
                var dye = actor.getOpenInventory().getTopInventory();
                var flower = dye.getItem(10);
                check(flower.getType() == Material.DANDELION && !actions(dye).containsKey(10) && lore(flower).isEmpty(),
                        "the yellow dye recipe keeps its undocumented ingredient without a placeholder or click action");
            }
        } finally {
            config.set(sourcePath, flowerSource);
        }
        for (var material : List.of(Material.STONE_PICKAXE, Material.STONE_AXE, Material.STONE_SHOVEL, Material.STONE_HOE)) {
            String id = material.getKey().toString();
            check("tools".equals(entries.get(id)), id + " is listed in Tools");
            Bukkit.dispatchCommand(actor, "databank " + id);
            var recipe = actor.getOpenInventory().getTopInventory();
            check(recipe.getItem(23).getType() == Material.CRAFTING_TABLE && recipe.getItem(25).getType() == material,
                    id + " opens its crafting recipe");
            check(projectedLore(mando, actor, recipe.getItem(25)).getFirst().equals(plain(mando.items().badges("common", "tools"))),
                    id + " shows a Tools badge");
        }
        for (String id : List.of("money_note", "purple_xwing", "proton_torpedo", "cantina_sign",
                "minecraft:soul_sand", "old_ion_chamber", "minecraft:paper", "rhydonium_pump",
                "agrinium_flint_and_steel", "agrinium_soul_lantern", "rhydonium_canister", "minecraft:iron_pickaxe")) {
            Bukkit.dispatchCommand(actor, "databank " + id);
            var empty = actor.getOpenInventory().getTopInventory();
            check(plain(empty.getItem(22).getItemMeta().displayName()).contains("No matching items"),
                    "direct lookup excludes " + id);
        }
        Bukkit.dispatchCommand(actor, "databank xwing");
        check(projectedLore(mando, actor, actor.getOpenInventory().getTopInventory().getItem(25)).stream()
                .anyMatch(line -> line.contains("four wingtip cannons")), "real X-wing describes its weapons");
        Bukkit.dispatchCommand(actor, "databank rancor_skull");
        var skull = projectedComponents(mando, actor, actor.getOpenInventory().getTopInventory().getItem(0));
        check(skull.stream().anyMatch(line -> hasBinding(line, "key.use") && plain(line).contains("Place on a floor, wall or ceiling")),
                "databank skull placement explains all faces and retains the native Use binding");
        check(skull.stream().anyMatch(line -> hasBinding(line, "key.attack") && plain(line).contains("Hold ")
                        && plain(line).contains("Recover the skull")),
                "databank skull recovery explains holding the native Attack binding");
        check(skull.stream().anyMatch(line -> plain(line).contains("Defeat the Rancor")),
                "databank skull lists its boss drop alongside the controls");
        Bukkit.dispatchCommand(actor, "databank jawa_ionization_blaster");
        var listing = actor.getOpenInventory().getTopInventory();
        var blaster = projectedLore(mando, actor, listing.getItem(0));
        check(blaster.getFirst().equals(plain(mando.items().tooltipCatalog().badges().get("jawa_ionization_blaster"))),
                "databank results start with their rarity and category");
        check(!actions(listing).containsKey(0), "source-only item has no click action");
        check(blaster.stream().anyMatch(line ->
                line.contains("Drops from brown Jawas in the Tatooine wilderness")), "noncraftable blaster shows its verified drop");
        Bukkit.dispatchCommand(actor, "databank massiff_spawner");
        var spawnerLore = lore(actor.getOpenInventory().getTopInventory().getItem(0));
        check(spawnerLore.stream().anyMatch(line -> line.toLowerCase(Locale.ROOT).contains("wild"))
                && spawnerLore.stream().noneMatch(line -> line.toLowerCase(Locale.ROOT).contains("sold by")),
                "spawner acquisition lists the wild drop without a Jawa retail offer");
        check("supplies".equals(entries.get("minecraft:clay_ball")) && completions.contains("minecraft:clay_ball"),
                "clay balls are discoverable in Supplies and command completion");
        Bukkit.dispatchCommand(actor, "databank minecraft:clay_ball");
        var clayListing = actor.getOpenInventory().getTopInventory();
        var clay = clayListing.getItem(0);
        var claySource = lore(clay).stream().filter(line -> line.contains("Tatooine")).findFirst().orElse("");
        check(clay.getType() == Material.CLAY_BALL && (claySource.contains("underground water") || claySource.contains("aquifer"))
                && !actions(clayListing).containsKey(0), "clay balls list Tatooine aquifers as their gathering source");
        Bukkit.dispatchCommand(actor, "databank plastoid");
        var plastoid = actor.getOpenInventory().getTopInventory();
        int claySlots = 0;
        for (int slot : List.of(10, 11, 12, 19, 20, 21, 28, 29, 30)) {
            var input = plastoid.getItem(slot);
            if (input != null && input.getType() == Material.CLAY_BALL) {
                claySlots++;
                check(lore(input).contains(claySource) && !actions(plastoid).containsKey(slot),
                        "Plastoid clay slot " + slot + " shows the same aquifer source");
            }
        }
        var output = plastoid.getItem(25);
        check(claySlots == 2 && output.getAmount() == 2 && "plastoid".equals(mando.items().identify(output)),
                "the Plastoid preview shows both required clay slots and two Plastoid");
        var grid = new ItemStack[]{new ItemStack(Material.CLAY_BALL), new ItemStack(Material.CLAY_BALL),
                new ItemStack(Material.SAND), new ItemStack(Material.COAL), null, null, null, null, null};
        check(Bukkit.craftItemResult(grid, actor.getWorld(), actor).getResult().equals(output),
                "two clay balls, sand and coal craft the displayed Plastoid output");
        Bukkit.dispatchCommand(actor, "databank e11");
        var inventory = actor.getOpenInventory().getTopInventory();
        check(inventory.getItem(25).equals(mando.items().create("e11")), "craftable blaster opens its registered recipe");
        check(lore(inventory.getItem(10)).contains("Click to view recipe."), "craftable Durasteel shows the recipe prompt");
        actions(inventory).get(10).accept(actor);
        var smelting = actor.getOpenInventory().getTopInventory();
        check("durasteel_scrap".equals(mando.items().identify(smelting.getItem(10))), "Durasteel prefers the scrap smelting recipe");
        check(lore(smelting.getItem(10)).stream().anyMatch(line -> line.contains("Mine Durasteel Ore")), "terminal scrap shows the mining source");
        check(!actions(smelting).containsKey(10), "source-only ingredient has no click action");
        check(projectedLore(mando, actor, smelting.getItem(10)).getFirst()
                .equals(plain(mando.items().tooltipCatalog().badges().get("durasteel_scrap"))), "ingredient shows its badges");
        check(!lore(smelting.getItem(10)).contains("Click to view recipe."), "terminal scrap has no recipe prompt");
        actions(smelting).get(45).accept(actor);
        check(actor.getOpenInventory().getTopInventory().getItem(25).equals(mando.items().create("e11")), "back returns to the parent recipe");
        Bukkit.dispatchCommand(actor, "databank minecraft:glass_bottle");
        inventory = actor.getOpenInventory().getTopInventory();
        check(inventory.getItem(25).getType() == Material.GLASS_BOTTLE && inventory.getItem(25).getAmount() == 3,
                "preview uses the registered native bottle recipe");
        check(projectedLore(mando, actor, inventory.getItem(25)).getFirst().equals(plain(mando.items().badges("common", "materials"))),
                "vanilla recipe output shows its rarity and category");
        check(inventory.getItem(11) == null && inventory.getItem(19) == null && inventory.getItem(21) == null, "unused recipe slots stay empty");
        int glass = inventory.getItem(11) == null ? 10 : 11;
        for (int slot : new int[] {10, 11, 12, 19, 20, 21}) {
            if (inventory.getItem(slot) != null && inventory.getItem(slot).getType() == Material.GLASS) { glass = slot; break; }
        }
        actions(inventory).get(glass).accept(actor);
        var furnace = actor.getOpenInventory().getTopInventory();
        check(furnace.getItem(23).getType() == Material.FURNACE && furnace.getItem(10).getType() == Material.SAND,
                "native click-through reaches the furnace and its sand source");
        check(lore(furnace.getItem(10)).stream().anyMatch(line -> line.contains("Tatooine")), "noncraftable sand names the planet");

        var definitions = (List<RecipeDefinition>) field(guide, "definitions");
        check(definitions.stream().noneMatch(recipe -> hidden.contains(recipe.result())),
                "the recipe graph excludes every hidden native and custom result");
        var dyeIngredients = Map.of("minecraft:blue_dye", Set.of("electrum_dust"),
                "minecraft:light_blue_dye", Set.of("minecraft:blue_dye", "minecraft:white_dye"),
                "minecraft:magenta_dye", Set.of("minecraft:purple_dye", "minecraft:pink_dye"));
        for (var dye : dyeIngredients.entrySet()) {
            var routes = definitions.stream().filter(recipe -> recipe.result().equals(dye.getKey())).toList();
            check(routes.stream().anyMatch(recipe -> Set.copyOf(recipe.ingredients().values()).equals(dye.getValue()))
                    && routes.stream().allMatch(recipe -> entries.keySet().containsAll(recipe.ingredients().values())),
                    dye.getKey() + " shows its obtainable recipe and only discoverable ingredients");
        }
        var detail = RecipeGuide.class.getDeclaredMethod("detail", Player.class, RecipeDefinition.class, Consumer.class);
        detail.setAccessible(true);
        var lookup = RecipeGuide.class.getDeclaredMethod("recipesFor", String.class);
        lookup.setAccessible(true);
        var seen = new HashSet<String>();
        for (var recipe : definitions) {
            detail.invoke(guide, actor, recipe, (Consumer<Player>) p -> {});
            inventory = actor.getOpenInventory().getTopInventory();
            for (int y = 0; y < recipe.shape().size(); y++) for (int x = 0; x < recipe.shape().get(y).length(); x++) {
                String id = recipe.ingredients().get(recipe.shape().get(y).charAt(x));
                int slot = 10 + (y + recipe.guideRowOffset()) * 9 + x;
                if (id == null || !seen.add(id)) continue;
                var notes = lore(inventory.getItem(slot));
                boolean crafts = !((List<?>) lookup.invoke(guide, id)).isEmpty();
                check(crafts == notes.contains("Click to view recipe."), "recipe prompt matches registered wiki route for " + id);
                check(notes.stream().noneMatch(this::unavailableSource), "ingredient preview omits placeholder source for " + id);
                check(notes.stream().noneMatch(line -> line.contains("Buy from brown Jawas") || line.contains("gray Jawa on Batuu")),
                        "ingredient acquisition omits removed Jawa purchase routes: " + id);
            }
        }
        var hideUtilities = recipes.guideDefinitions().stream().filter(r -> r.id().startsWith("bantha_")).toList();
        check(hideUtilities.stream().filter(r -> r.result().endsWith("_harness")).count() == 16
                && hideUtilities.stream().map(RecipeDefinition::result).toList()
                        .containsAll(List.of("minecraft:bundle", "minecraft:item_frame")),
                "obtainable hide utilities and all sixteen harness recipes remain available");
        check(definitions.stream().noneMatch(r -> r.id().equals("bantha_book"))
                        && Bukkit.getRecipe(new NamespacedKey(mando, "craft_bantha_book")) instanceof ShapelessRecipe,
                "the Bantha Hide book stays registered for crafting while the wiki shows the grindstone route");
        verifyWoolAndRawMetal(mando, actor, entries);
        verifyEquipmentRecipes(mando, actor, entries);
        tooltipPrices(mando);
        saleIdentities(mando, actor);
        actor.closeInventory();
        check(mando.starterKit().grant(actor), "a fresh player receives the starter kit");
        var starterString = new ItemStack(Material.STRING);
        check(actor.getInventory().containsAtLeast(starterString, 16) && !actor.getInventory().containsAtLeast(starterString, 17),
                "the starter kit gives exactly 16 plain string");
        actor.getInventory().remove(Material.STRING);
        check(!mando.starterKit().grant(actor) && !actor.getInventory().contains(Material.STRING),
                "using the starter string does not grant another kit");
    }

    private List<ItemStack> ingredients(Inventory preview) {
        return List.of(10, 11, 12, 19, 20, 21, 28, 29, 30).stream()
                .map(preview::getItem).filter(Objects::nonNull).toList();
    }

    private void verifyWoolAndRawMetal(MandoPlugin mando, Player actor, Map<String, String> entries) throws Exception {
        Bukkit.dispatchCommand(actor, "databank minecraft:white_wool");
        var wool = actor.getOpenInventory().getTopInventory();
        var primary = ingredients(wool).stream().map(ItemStack::getType).toList();
        check(wool.getItem(25).getType() == Material.WHITE_WOOL && primary.size() == 2
                        && primary.containsAll(List.of(Material.BROWN_WOOL, Material.WHITE_DYE)),
                "white wool opens its Bantha wool and white dye recipe");
        actions(wool).get(50).accept(actor);
        var alternate = ingredients(actor.getOpenInventory().getTopInventory());
        check(alternate.size() == 4 && alternate.stream().allMatch(input -> input.getType() == Material.STRING),
                "the alternate white wool recipe shows four string");
        var dyeGrid = new ItemStack[9];
        dyeGrid[0] = new ItemStack(Material.BROWN_WOOL);
        dyeGrid[1] = new ItemStack(Material.WHITE_DYE);
        check(Bukkit.craftItemResult(dyeGrid, actor.getWorld(), actor).getResult().getType() == Material.WHITE_WOOL,
                "Bantha brown wool and white dye craft vanilla white wool");
        for (String id : List.of("raw_agrinium", "raw_agrinium_block")) {
            check(entries.containsKey(id), id + " remains listed");
            Bukkit.dispatchCommand(actor, "databank " + id);
            var result = actor.getOpenInventory().getTopInventory().getItem(25);
            check(id.equals(mando.items().identify(result)) && lore(result).stream()
                    .anyMatch(line -> line.toLowerCase(Locale.ROOT).contains("scrap")),
                    id + " opens its retained metal recipe and explains current ore drops");
        }
    }

    private void verifyThermalRecipe(MandoPlugin mando, Player actor) {
        var items = mando.items();
        var world = actor.getWorld();
        var grid = new ItemStack[9];
        grid[1] = items.create("electrum_dust");
        grid[3] = items.create("durasteel");
        grid[4] = items.create("tibanna_gas_vial");
        grid[5] = items.create("durasteel");
        var expected = items.create("thermal_detonator");
        var output = Bukkit.craftItemResult(grid, world, actor).getResult();
        check(output.getAmount() == 1 && output.isSimilar(expected) && "thermal_detonator".equals(items.identify(output)),
                "the native crafting table produces one catalog Thermal Detonator");
        var standIns = Map.of(1, Material.REDSTONE, 3, Material.IRON_INGOT, 4, Material.GLASS_BOTTLE, 5, Material.ECHO_SHARD);
        for (var substitute : standIns.entrySet()) {
            var invalid = grid.clone();
            invalid[substitute.getKey()] = new ItemStack(substitute.getValue());
            check(Bukkit.craftItemResult(invalid, world, actor).getResult().isEmpty(),
                    "a vanilla " + substitute.getValue() + " cannot replace the exact custom ingredient");
        }
        var swapped = grid.clone();
        Collections.swap(Arrays.asList(swapped), 3, 4);
        check(Bukkit.craftItemResult(swapped, world, actor).getResult().isEmpty(), "the detonator recipe is shaped");
        check(mando.getCommand("databank").tabComplete(actor, "databank", new String[]{"thermal_det"}).contains("thermal_detonator"),
                "players can find the detonator through wiki tab completion");
        check(Bukkit.dispatchCommand(actor, "db thermal_detonator"), "the Databank shortcut accepts an item");
        var menu = actor.getOpenInventory().getTopInventory();
        check(RecipeGuide.isMenu(menu) && expected.equals(menu.getItem(25)), "the wiki result is one catalog detonator");
        check("electrum_dust".equals(items.identify(menu.getItem(11))) && "durasteel".equals(items.identify(menu.getItem(19)))
                && "tibanna_gas_vial".equals(items.identify(menu.getItem(20))) && "durasteel".equals(items.identify(menu.getItem(21))),
                "the wiki shows Electrum Dust above the gas vial, flanked by two Durasteel");
        for (int slot : List.of(10, 12, 28, 29, 30))
            check(menu.getItem(slot) == null, "unused recipe slot " + slot + " stays empty");
        actor.closeInventory();
    }

    private void verifyEquipmentRecipes(MandoPlugin mando, Player actor, Map<String, String> entries) {
        var world = actor.getWorld();
        check("weapons".equals(entries.get("vibroblade")), "Vibroblade appears under Weapons");
        var bladeGrid = new ItemStack[9];
        bladeGrid[1] = mando.items().create("beskar");
        bladeGrid[4] = mando.items().create("circuit_board");
        bladeGrid[7] = mando.items().create("bantha_hide");
        var blade = Bukkit.craftItemResult(bladeGrid, world, actor).getResult();
        check("vibroblade".equals(mando.items().identify(blade)) && blade.getAmount() == 1
                && !mando.rules().banned(blade), "one usable Vibroblade from Beskar, circuitry and hide");
        bladeGrid[1] = ItemStack.of(bladeGrid[1].getType());
        check(Bukkit.craftItemResult(bladeGrid, world, actor).getResult().isEmpty(),
                "untagged material cannot stand in for Beskar");
        check(Bukkit.getRecipe(NamespacedKey.minecraft("iron_pickaxe")) == null && !entries.containsKey("minecraft:iron_pickaxe"),
                "vanilla Iron Pickaxe has no registered recipe or wiki entry");
        var grid = new ItemStack[9];
        for (int i = 0; i < 3; i++) grid[i] = new ItemStack(Material.IRON_INGOT);
        grid[4] = new ItemStack(Material.STICK);
        grid[7] = new ItemStack(Material.STICK);
        check(Bukkit.craftItemResult(grid, world, actor).getResult().isEmpty(), "plain iron ingots cannot craft a pickaxe");
        for (int i = 0; i < 3; i++) grid[i] = mando.items().create("agrinium");
        var pickaxe = Bukkit.craftItemResult(grid, world, actor).getResult();
        check("agrinium_pickaxe".equals(mando.items().identify(pickaxe)), "three Agrinium ingots and two sticks craft an Agrinium Pickaxe");

        Bukkit.dispatchCommand(actor, "databank rhydonium_drill");
        var drill = actor.getOpenInventory().getTopInventory();
        check("rhydonium_drill".equals(mando.items().identify(drill.getItem(25)))
                        && "agrinium_pickaxe".equals(mando.items().identify(drill.getItem(29))),
                "the Rhydonium Drill preview uses the catalog Agrinium Pickaxe");
        grid = new ItemStack[9];
        for (int i : List.of(0, 1, 2, 3, 5)) grid[i] = mando.items().create("neuranium");
        grid[4] = new ItemStack(Material.PISTON);
        grid[7] = new ItemStack(Material.IRON_PICKAXE);
        check(Bukkit.craftItemResult(grid, world, actor).getResult().isEmpty(), "plain Iron Pickaxe cannot pay for a Rhydonium Drill");
        grid[7] = pickaxe;
        check("rhydonium_drill".equals(mando.items().identify(Bukkit.craftItemResult(grid, world, actor).getResult())),
                "the crafted Agrinium Pickaxe works in the drill recipe");

        check(Bukkit.getRecipe(new NamespacedKey(mando, "craft_rhydonium_canister")) == null && !entries.containsKey("rhydonium_canister"),
                "the Rhydonium Canister has no registered recipe or wiki entry");
        grid = new ItemStack[9];
        for (int i : List.of(0, 2, 3, 5, 6, 8)) grid[i] = mando.items().create("neuranium");
        grid[4] = new ItemStack(Material.BUCKET);
        check(Bukkit.craftItemResult(grid, world, actor).getResult().isEmpty(),
                "the retired six-ingot and bucket canister recipe yields nothing");
    }

    private void verifyComponentCards(MandoPlugin mando, Player actor, Inventory buttons, Map<String, String> entries) throws Exception {
        var items = mando.items();
        for (var card : Map.of("Materials", "plastoid", "Components", "circuit_board").entrySet()) {
            int slot = actions(buttons).keySet().stream().filter(i -> {
                var title = buttons.getItem(i).getItemMeta().displayName();
                return title != null && plain(title).equals("Category: " + card.getKey());
            }).findFirst().orElseThrow();
            var button = buttons.getItem(slot);
            var expected = items.create(card.getValue());
            check(button.getType() == expected.getType()
                            && expected.getItemMeta().getItemModel().equals(button.getItemMeta().getItemModel())
                            && expected.getItemMeta().getCustomModelDataComponent().getFloats()
                                    .equals(button.getItemMeta().getCustomModelDataComponent().getFloats()),
                    card.getKey() + " uses the " + card.getValue() + " model");
            actions(buttons).get(slot).accept(actor);
            var category = card.getKey().toLowerCase(Locale.ROOT);
            var page = actor.getOpenInventory().getTopInventory();
            check(RecipeGuide.isCategory(page, category), "category card opens " + category);
            if (category.equals("materials")) continue;
            int index = 0;
            for (var entry : entries.entrySet()) {
                if (!category.equals(entry.getValue())) continue;
                if (index > 0 && index % 45 == 0) {
                    actions(page).get(50).accept(actor);
                    page = actor.getOpenInventory().getTopInventory();
                }
                String id = entry.getKey();
                var preview = page.getItem(index++ % 45);
                check(id.equals(items.identify(preview)) && projectedLore(mando, actor, preview).getFirst()
                                .equals(plain(items.badges(items.rarity(id), "components"))),
                        "Components shows the catalog component badge for " + id);
            }
        }

        var board = items.create("circuit_board");
        var legacy = board.clone();
        legacy.editMeta(meta -> {
            var lore = new ArrayList<>(meta.lore());
            lore.set(0, items.badges(items.rarity("circuit_board"), "materials"));
            meta.lore(lore);
        });
        var grid = new ItemStack[9];
        grid[1] = items.create("electrum");
        grid[7] = grid[1].clone();
        grid[3] = items.create("transparisteel_shard");
        grid[5] = grid[3].clone();
        grid[4] = legacy.clone();
        var result = Bukkit.craftItemResult(grid, actor.getWorld(), actor).getResult();
        check("precision_emitter_coil".equals(items.identify(result)), "a legacy circuit board crafts a precision emitter coil");
        check(ItemPresentationRefresh.refresh(items, legacy) && legacy.equals(board)
                        && !ItemPresentationRefresh.refresh(items, legacy),
                "an owned circuit board updates its badge once");
    }

    private void verifyListedSources(Player actor, Inventory buttons, Set<String> entries,
            org.bukkit.configuration.ConfigurationSection config) throws Exception {
        var sources = Map.of("minecraft:dandelion", List.of("bone meal", "grass"),
                "minecraft:poppy", List.of("bone meal", "grass"), "minecraft:vine", List.of("shear", "mangrove"),
                "minecraft:wheat_seeds", List.of("grass"), "minecraft:brown_wool", List.of("bantha"),
                "minecraft:book", List.of("grindstone", "voting crate"), "minecraft:string", List.of("16 string", "kit", "fishing"));
        check(entries.containsAll(sources.keySet()), "gatherable supplies, starter string and ordinary books remain discoverable");
        var ids = List.copyOf(entries);
        actions(buttons).get(10).accept(actor);
        for (int start = 0; start < ids.size(); start += 45) {
            var page = actor.getOpenInventory().getTopInventory();
            var clicks = actions(page);
            for (int slot = 0; slot < 45 && start + slot < ids.size(); slot++) {
                String id = ids.get(start + slot);
                var notes = lore(page.getItem(slot));
                check(notes.stream().noneMatch(this::unavailableSource), "listing omits placeholder source for " + id);
                if (!clicks.containsKey(slot)) {
                    String source = config.getString("sources." + id, "");
                    var lines = source.lines().filter(line -> !line.isBlank())
                            .map(net.kyori.adventure.text.minimessage.MiniMessage.miniMessage()::deserialize)
                            .map(this::plain).toList();
                    check(!lines.isEmpty() && notes.containsAll(lines), "listing shows the documented acquisition route for " + id);
                }
                if (sources.containsKey(id)) {
                    String description = String.join(" ", notes).toLowerCase(Locale.ROOT);
                    check(!clicks.containsKey(slot) && sources.get(id).stream().allMatch(description::contains),
                            "listing names the survival source for " + id);
                }
            }
            if (start + 45 < ids.size()) clicks.get(50).accept(actor);
        }
    }

    private boolean unavailableSource(String line) {
        return line.contains("No survival source") || line.contains("No current survival source")
                || line.contains("Not currently obtainable");
    }

    private static boolean hasBinding(Component line, String binding) {
        return (line instanceof net.kyori.adventure.text.KeybindComponent key && key.keybind().equals(binding))
                || line.children().stream().anyMatch(child -> hasBinding(child, binding));
    }

    private List<String> projectedLore(MandoPlugin mando, Player viewer, ItemStack item) throws Exception {
        return projectedComponents(mando, viewer, item).stream().map(this::plain).toList();
    }

    private List<Component> projectedComponents(MandoPlugin mando, Player viewer, ItemStack item) throws Exception {
        var badges = field(mando, "inventoryBadges");
        var menuSlots = (Map<?, ?>) field(badges, "menuSlots");
        var input = clientStack(viewer, item);
        var tooltip = badges.getClass().getDeclaredMethod("tooltip", input.getClass(), boolean.class);
        tooltip.setAccessible(true);
        var shown = (com.github.retrooper.packetevents.protocol.item.ItemStack) tooltip.invoke(badges, input,
                menuSlots.containsKey(viewer.getUniqueId()));
        return shown.getComponent(com.github.retrooper.packetevents.protocol.component.ComponentTypes.LORE)
                .orElseThrow().getLines();
    }

    private com.github.retrooper.packetevents.protocol.item.ItemStack clientStack(Player viewer, ItemStack item) throws Exception {
        if (item.getType() != Material.ENCHANTED_BOOK)
            return io.github.retrooper.packetevents.util.SpigotConversionUtil.fromBukkitItemStack(item);
        if (packetViewer == null) packetViewer = synchronizeEnchantments(viewer);
        var bytes = io.netty.buffer.Unpooled.buffer();
        try {
            SpigotReflectionUtil.writeNMSItemStackPacketDataSerializer(SpigotReflectionUtil.createPacketDataSerializer(bytes),
                    SpigotReflectionUtil.toNMSItemStack(item));
            var packet = PacketWrapper.createUniversalPacketWrapper(bytes);
            packet.setRegistryHolder(packetViewer);
            return packet.readItemStack();
        } finally {
            bytes.release();
        }
    }

    private User synchronizeEnchantments(Player player) throws Exception {
        // This test player never logs in. Replay the server's configuration packet to give its item decoder
        // the actual data-pack enchantment IDs, just as PacketEvents does on a connected player's channel.
        var server = Bukkit.getServer().getClass().getMethod("getServer").invoke(Bukkit.getServer());
        var taskClass = Class.forName("net.minecraft.server.network.config.SynchronizeRegistriesTask");
        var core = Class.forName("net.minecraft.server.packs.repository.KnownPack").getMethod("vanilla", String.class)
                .invoke(null, "core");
        var knownPacks = List.of(core);
        var task = taskClass.getConstructors()[0].newInstance(knownPacks, server.getClass().getMethod("registries").invoke(server));
        var outgoing = new ArrayList<>();
        taskClass.getMethod("handleResponse", List.class, Consumer.class).invoke(task, knownPacks, (Consumer<Object>) outgoing::add);
        var registryPacket = Class.forName("net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket");
        var version = PacketEvents.getAPI().getServerManager().getVersion().toClientVersion();
        var user = new User(null, ConnectionState.CONFIGURATION, version, new UserProfile(player.getUniqueId(), player.getName()));
        for (Object packet : outgoing) {
            if (!registryPacket.isInstance(packet)) continue;
            var key = registryPacket.getMethod("registry").invoke(packet);
            var id = key.getClass().getMethod("identifier").invoke(key).toString();
            if (!id.equals("minecraft:enchantment")) continue;
            var bytes = io.netty.buffer.Unpooled.buffer();
            try {
                var encode = Class.forName("net.minecraft.network.codec.StreamEncoder").getMethod("encode", Object.class, Object.class);
                encode.invoke(registryPacket.getField("STREAM_CODEC").get(null), SpigotReflectionUtil.createPacketDataSerializer(bytes), packet);
                var wrapper = new WrapperConfigServerRegistryData(new ResourceLocation(id), List.of());
                wrapper.setBuffer(bytes);
                wrapper.read();
                SynchronizedRegistriesHandler.handleRegistry(user, wrapper, wrapper.getRegistryKey(), wrapper.getElements(), null);
            } finally {
                bytes.release();
            }
            return user;
        }
        throw new IllegalStateException("Server did not synchronize its enchantment registry");
    }

    private void saleIdentities(MandoPlugin mando, Player actor) throws Exception {
        var samples = new LinkedHashMap<ItemStack, String>();
        for (String id : mando.items().ids()) {
            if (mando.items().external(id)) samples.put(mando.items().create(id), id);
        }
        for (var book : Map.of("minecraft:mending", "mending_book", "mandomc:recovery", "recovery_book",
                "mandomc:endurance", "endurance_book", "mandomc:jetpack", "boba_jetpack").entrySet()) {
            var nativeBook = ItemStack.of(Material.ENCHANTED_BOOK);
            var enchantment = Registry.ENCHANTMENT.get(NamespacedKey.fromString(book.getKey()));
            nativeBook.editMeta(org.bukkit.inventory.meta.EnchantmentStorageMeta.class, meta -> meta.addStoredEnchant(enchantment, 1, true));
            samples.put(nativeBook, book.getValue());
        }
        var barrel = mando.items().create("rhydonium_barrel");
        barrel.editPersistentDataContainer(data -> data.remove(ItemCatalog.ITEM_ID));
        samples.put(barrel, "rhydonium_barrel");
        var combined = ItemStack.of(Material.ENCHANTED_BOOK);
        combined.editMeta(org.bukkit.inventory.meta.EnchantmentStorageMeta.class, meta -> {
            meta.addStoredEnchant(org.bukkit.enchantments.Enchantment.MENDING, 1, true);
            meta.addStoredEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 1, true);
        });
        samples.put(combined, "minecraft:enchanted_book");
        for (var legacy : Map.of("agrinium_sheet", "agrinium", "electrum_scrap", "electrum_dust",
                "saber_forge", "saber_workbench", "electrum", "electrum", "electrum_block", "electrum_block").entrySet()) {
            var material = switch (legacy.getKey()) {
                case "electrum" -> Material.REDSTONE;
                case "electrum_block" -> Material.REDSTONE_BLOCK;
                case "saber_forge" -> Material.SMITHING_TABLE;
                default -> Material.ECHO_SHARD;
            };
            var item = ItemStack.of(material);
            item.editPersistentDataContainer(data -> data.set(ItemCatalog.ITEM_ID,
                    org.bukkit.persistence.PersistentDataType.STRING, legacy.getKey()));
            samples.put(item, legacy.getValue());
        }
        var unrelated = ItemStack.of(Material.DIRT);
        unrelated.editPersistentDataContainer(data -> data.set(ItemCatalog.ITEM_ID,
                org.bukkit.persistence.PersistentDataType.STRING, "rancor_skull"));
        samples.put(unrelated, "minecraft:dirt");
        var buyer = field(mando.jawas(), "buyer");
        var priceId = buyer.getClass().getDeclaredMethod("priceId", ItemStack.class);
        priceId.setAccessible(true);
        for (var sample : samples.entrySet()) {
            String id = sample.getValue();
            check(id.equals(priceId.invoke(buyer, sample.getKey())), "Jawa identifies " + id + " from the actual stack");
            long credits = mando.jawas().sellPrices().centsPerItem(id) / 100;
            String expected = String.format(Locale.US, "[Price] $%,d each", credits);
            var rows = projectedLore(mando, actor, sample.getKey());
            if (!rows.contains(expected)) {
                var packet = clientStack(actor, sample.getKey());
                var stored = packet.getComponent(com.github.retrooper.packetevents.protocol.component.ComponentTypes.STORED_ENCHANTMENTS);
                getLogger().warning("Expected " + expected + " on " + packet.getType().getName() + ", model "
                        + packet.getComponent(com.github.retrooper.packetevents.protocol.component.ComponentTypes.ITEM_MODEL)
                        + ", packet enchantments " + stored.map(value -> value.getEnchantments().entrySet().stream()
                        .map(entry -> entry.getKey().getName() + "@" + entry.getValue()).toList()) + ", rows " + rows);
            }
            check(rows.contains(expected), "tooltip matches Jawa payout for " + id);
        }
    }

    private void tooltipPrices(MandoPlugin mando) throws Exception {
        var badges = field(mando, "inventoryBadges");
        var packetStack = com.github.retrooper.packetevents.protocol.item.ItemStack.class;
        var tooltip = badges.getClass().getDeclaredMethod("tooltip", packetStack, boolean.class);
        tooltip.setAccessible(true);
        var rates = mando.jawas().sellPrices();
        var registered = new HashSet<>(mando.items().ids());
        for (var material : Material.values()) {
            if (!material.isLegacy() && material.isItem() && !material.isAir()) registered.add(material.getKey().toString());
        }
        for (String id : registered) {
            Long rate = rates.configured().get(id);
            check(rate != null && rate > 0 && rate % 100 == 0, "explicit whole-credit unit price for " + id);
        }
        Map<ItemStack, String> examples = Map.of(new ItemStack(Material.SAND), "$1 each",
                new ItemStack(Material.DIAMOND), "$90 each", mando.items().create("durasteel_scrap"), "$28 each",
                mando.items().create("rancor_skull"), "$1,450 each",
                mando.items().create("e11"), "$" + String.format(Locale.US, "%,d", rates.centsPerItem("e11") / 100) + " each");
        for (var entry : examples.entrySet()) {
            var input = io.github.retrooper.packetevents.util.SpigotConversionUtil.fromBukkitItemStack(entry.getKey());
            var shown = packetStack.cast(tooltip.invoke(badges, input, false));
            var component = com.github.retrooper.packetevents.protocol.component.ComponentTypes.LORE;
            var lines = shown.getComponent(component).orElseThrow().getLines().stream().map(this::plain).toList();
            check(lines.contains("[Price] " + entry.getValue()), "outgoing item view shows whole-credit price");
            check(lines.contains("Sell to Jawas in the Tatooine wilderness."), "outgoing item view names the selling location");
            check(input.getComponent(component).stream().flatMap(lore -> lore.getLines().stream())
                    .map(this::plain).noneMatch(row -> row.startsWith("[Price]")), "price projection leaves the real item unchanged");
        }
    }

    private List<String> lore(ItemStack item) {
        var lines = item.getItemMeta().lore();
        return lines == null ? List.of() : lines.stream().map(this::plain).toList();
    }

    @SuppressWarnings("unchecked")
    private Map<Integer, Consumer<Player>> actions(Inventory inventory) throws Exception {
        return (Map<Integer, Consumer<Player>>) field(inventory.getHolder(), "actions");
    }

    private Player nativeTestPlayer(World world, Location location) throws Exception {
        // An unregistered real CraftPlayer supplies attribution, with no login, player-list entry or saved gear.
        Class<?> serverClass = Class.forName("net.minecraft.server.MinecraftServer");
        Class<?> levelClass = Class.forName("net.minecraft.server.level.ServerLevel");
        Class<?> profileClass = Class.forName("com.mojang.authlib.GameProfile");
        Class<?> infoClass = Class.forName("net.minecraft.server.level.ClientInformation");
        Class<?> playerClass = Class.forName("net.minecraft.server.level.ServerPlayer");
        Object server = Bukkit.getServer().getClass().getMethod("getServer").invoke(Bukkit.getServer());
        Object level = world.getClass().getMethod("getHandle").invoke(world);
        Object profile = profileClass.getConstructor(UUID.class, String.class).newInstance(UUID.randomUUID(), "CombatTest");
        Object handle = playerClass.getConstructor(serverClass, levelClass, profileClass, infoClass)
                .newInstance(server, level, profile, infoClass.getMethod("createDefault").invoke(null));
        Class<?> flowClass = Class.forName("net.minecraft.network.protocol.PacketFlow");
        Object flow = flowClass.getField("SERVERBOUND").get(null);
        Class<?> connectionClass = Class.forName("net.minecraft.network.Connection");
        Object connection = connectionClass.getConstructor(flowClass).newInstance(flow);
        Class<?> cookieClass = Class.forName("net.minecraft.server.network.CommonListenerCookie");
        Object cookie = cookieClass.getMethod("createInitial", profileClass, boolean.class).invoke(null, profile, false);
        Class<?> listenerClass = Class.forName("net.minecraft.server.network.ServerGamePacketListenerImpl");
        Object packetListener = listenerClass.getConstructor(serverClass, connectionClass, playerClass, cookieClass)
                .newInstance(server, connection, handle, cookie);
        playerClass.getField("connection").set(handle, packetListener);
        // Isolated players have no network client to send its loaded acknowledgement.
        var loadTimer = listenerClass.getDeclaredField("clientLoadedTimeoutTimer");
        loadTimer.setAccessible(true);loadTimer.setInt(packetListener, 0);
        var waiting = listenerClass.getDeclaredField("waitingForRespawn");
        waiting.setAccessible(true);waiting.setBoolean(packetListener, false);
        playerClass.getMethod("setPos", double.class, double.class, double.class)
                .invoke(handle, location.getX(), location.getY(), location.getZ());
        playerClass.getMethod("setYRot", float.class).invoke(handle, location.getYaw());
        playerClass.getMethod("setXRot", float.class).invoke(handle, location.getPitch());
        return (Player) playerClass.getMethod("getBukkitEntity").invoke(handle);
    }
}
