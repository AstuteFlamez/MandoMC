package net.mandomc.verification;

import java.util.*;
import java.util.function.Consumer;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.items.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipeAcquisitionProbe extends JavaPlugin {
    private int checks;
    @Override public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { verify(); getLogger().info("RECIPE ACQUISITION PASSED: " + checks + " assertions"); }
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
    private void verify() throws Exception {
        var mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        var recipes = (CraftingRecipes) field(mando, "craftingRecipes");
        var guide = (RecipeGuide) field(mando, "recipeGuide");
        var entriesMethod = RecipeGuide.class.getDeclaredMethod("entries");
        entriesMethod.setAccessible(true);
        var entries = (Map<String, String>) entriesMethod.invoke(guide);
        var config = (org.bukkit.configuration.ConfigurationSection) field(guide, "config");
        var hidden = Set.copyOf(config.getStringList("guide.hidden-results"));
        check(Collections.disjoint(entries.keySet(), hidden), "every hidden result is absent from the wiki index");
        check(entries.containsKey("neuranium_ore") && !entries.containsKey("deepslate_neuranium_ore"),
                "the wiki lists one Neuranium Ore");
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
            for (var id : kothRewards) check(changed.containsKey(id) == enabled, "wiki follows KOTH enablement for " + id);
        } finally {
            eventEntries.set(mando.events(), originalEvents);
        }
        check(entries.entrySet().stream().filter(entry -> entry.getValue().equals("vehicles")).map(Map.Entry::getKey)
                .collect(java.util.stream.Collectors.toSet()).equals(Set.of("speederbike", "uwing", "xwing", "tiefighter")),
                "Vehicles contains the four rideable models");
        check(entries.get("jawa_ionization_blaster").equals("weapons"), "source-only blasters are browsable in Weapons");
        var actor = nativeTestPlayer(Bukkit.getWorlds().getFirst(), Bukkit.getWorlds().getFirst().getSpawnLocation());
        actor.addAttachment(mando, "mandomc.recipes", true);
        var completions = mando.getCommand("wiki").tabComplete(actor, "wiki", new String[]{""});
        check(Collections.disjoint(completions, hidden), "tab completion excludes every hidden result");
        check(completions.containsAll(List.of("deepslate_durasteel_ore", "minecraft:blue_dye", "electrum_dust")),
                "deepslate Durasteel, blue dye and Electrum Dust remain discoverable");
        check(Bukkit.dispatchCommand(actor, "wiki") && RecipeGuide.isMenu(actor.getOpenInventory().getTopInventory()), "wiki opens");
        check(Bukkit.dispatchCommand(actor, "recipes") && RecipeGuide.isMenu(actor.getOpenInventory().getTopInventory()), "recipe alias opens the wiki");
        var buttons = actor.getOpenInventory().getTopInventory();
        check(projectedLore(mando, actor, buttons.getItem(11)).equals(lore(buttons.getItem(11))),
                "category buttons keep their item count without a badge");
        Bukkit.dispatchCommand(actor, "wiki neuranium_ore");
        check(lore(actor.getOpenInventory().getTopInventory().getItem(0)).stream()
                .anyMatch(line -> line.contains("stone and deepslate")), "Neuranium lore describes both ore variants");
        for (String id : List.of("money_note", "purple_xwing", "proton_torpedo", "cantina_sign",
                "minecraft:soul_sand", "old_ion_chamber", "minecraft:paper", "rhydonium_pump",
                "agrinium_flint_and_steel", "agrinium_soul_lantern")) {
            Bukkit.dispatchCommand(actor, "wiki " + id);
            var empty = actor.getOpenInventory().getTopInventory();
            check(plain(empty.getItem(22).getItemMeta().displayName()).contains("No matching items"),
                    "direct lookup excludes " + id);
        }
        Bukkit.dispatchCommand(actor, "wiki xwing");
        check(projectedLore(mando, actor, actor.getOpenInventory().getTopInventory().getItem(25)).stream()
                .anyMatch(line -> line.contains("four wingtip cannons")), "real X-wing describes its weapons");
        Bukkit.dispatchCommand(actor, "wiki jawa_ionization_blaster");
        var listing = actor.getOpenInventory().getTopInventory();
        var blaster = projectedLore(mando, actor, listing.getItem(0));
        check(blaster.getFirst().equals(plain(mando.items().tooltipCatalog().badges().get("jawa_ionization_blaster"))),
                "wiki results start with their rarity and category");
        check(!actions(listing).containsKey(0), "source-only item has no click action");
        check(blaster.stream().anyMatch(line ->
                line.contains("Drops from brown Jawas in the Tatooine wilderness")), "noncraftable blaster shows its verified drop");
        Bukkit.dispatchCommand(actor, "wiki massiff_spawner");
        var spawnerLore = lore(actor.getOpenInventory().getTopInventory().getItem(0));
        check(spawnerLore.stream().anyMatch(line -> line.toLowerCase(Locale.ROOT).contains("wild"))
                && spawnerLore.stream().noneMatch(line -> line.toLowerCase(Locale.ROOT).contains("sold by")),
                "spawner acquisition lists the wild drop without a Jawa retail offer");
        Bukkit.dispatchCommand(actor, "wiki plastoid");
        var plastoid = actor.getOpenInventory().getTopInventory();
        int claySlots = 0;
        for (int slot : List.of(10, 11, 12, 19, 20, 21, 28, 29, 30)) {
            var input = plastoid.getItem(slot);
            if (input != null && input.getType() == Material.CLAY_BALL) {
                claySlots++;
                check(!actions(plastoid).containsKey(slot), "hidden clay input has no click action");
            }
        }
        check(claySlots == 2 && "plastoid".equals(mando.items().identify(plastoid.getItem(25))),
                "the visible Plastoid recipe retains both required clay slots");
        Bukkit.dispatchCommand(actor, "wiki e11");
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
        Bukkit.dispatchCommand(actor, "wiki minecraft:glass_bottle");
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
                check(notes.stream().noneMatch(line -> line.contains("Buy from brown Jawas") || line.contains("gray Jawa on Batuu")),
                        "ingredient acquisition omits removed Jawa purchase routes: " + id);
            }
        }
        var hideUtilities = recipes.guideDefinitions().stream().filter(r -> r.id().startsWith("bantha_")).toList();
        check(hideUtilities.stream().filter(r -> r.result().endsWith("_harness")).count() == 16
                && hideUtilities.stream().map(RecipeDefinition::result).toList()
                        .containsAll(List.of("minecraft:book", "minecraft:bundle", "minecraft:item_frame")),
                "hide utilities and all sixteen harness recipes remain available");
        tooltipPrices(mando);
        actor.closeInventory();
    }

    private List<String> projectedLore(MandoPlugin mando, Player viewer, ItemStack item) throws Exception {
        var badges = field(mando, "inventoryBadges");
        var menuSlots = (Map<?, ?>) field(badges, "menuSlots");
        var input = io.github.retrooper.packetevents.util.SpigotConversionUtil.fromBukkitItemStack(item);
        var tooltip = badges.getClass().getDeclaredMethod("tooltip", input.getClass(), boolean.class);
        tooltip.setAccessible(true);
        var shown = (com.github.retrooper.packetevents.protocol.item.ItemStack) tooltip.invoke(badges, input,
                menuSlots.containsKey(viewer.getUniqueId()));
        return shown.getComponent(com.github.retrooper.packetevents.protocol.component.ComponentTypes.LORE)
                .orElseThrow().getLines().stream().map(this::plain).toList();
    }

    private void tooltipPrices(MandoPlugin mando) throws Exception {
        var badges = field(mando, "inventoryBadges");
        var packetStack = com.github.retrooper.packetevents.protocol.item.ItemStack.class;
        var tooltip = badges.getClass().getDeclaredMethod("tooltip", packetStack, boolean.class);
        tooltip.setAccessible(true);
        Map<ItemStack, String> examples = Map.of(new ItemStack(Material.SAND), "$1 each",
                mando.items().create("durasteel_scrap"), "$3 each", mando.items().create("e11"), "$1 each");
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
        return item.getItemMeta().lore().stream().map(this::plain).toList();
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
