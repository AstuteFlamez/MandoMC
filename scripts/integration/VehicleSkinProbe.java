package net.mandomc.verification;

import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.render.DisplayRenderer;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.bootstrap.MandoPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Cosmetic access, live rendering and journal round trip on a disposable Paper/ModelEngine fixture. */
public final class VehicleSkinProbe extends JavaPlugin {
    private static final String PERMISSION = "mandomc.vehicles.skins";
    private static final int VEHICLE = 35, HYPERDRIVE = 27, FACTORY = 11, ALTERNATE = 15, BACK = 22;
    private static final int XWING_FACTORY = 10, XWING_BLUE = 12, XWING_PARTISAN = 14, XWING_CARSON = 16;
    private static final int UWING_VEHICLE = 44;
    private static final String CHOOSE_SKIN = "Click to choose a skin";
    private static final Set<String> BIKE_PARTS = Set.of("speeder", "weapon_one", "weapon_two");
    private static final Set<String> XWING_PARTS = Set.of("body", "cockpit", "front_leg", "front_leg_foot",
            "left_leg", "right_leg", "left_top_wing", "right_top_wing", "left_bottom_wing", "right_bottom_wing");
    private static final Set<String> UWING_PARTS = Set.of("body", "left_door", "right_door", "left_wing",
            "right_wing", "front_legs", "rear_legs", "front_leg_shafts", "rear_leg_shafts");
    private static final Set<String> TIE_PARTS = Set.of("cockpit", "left_wing", "right_wing", "seat");
    private MandoPlugin game;
    private NativeProbePlayers actors;
    private Player owner, visitor, uwingOwner;
    private PermissionAttachment access;
    private Location pad;
    private UUID bike, xwing, uwing, tie;
    private int checks;

    @Override
    public void onEnable() {
        if (!Boolean.getBoolean("mandomc.test.vehicle-skins"))
            throw new IllegalStateException("A disposable vehicle skin fixture is required");
        later(90, this::start);
    }

    private void start() throws Exception {
        game = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        actors = new NativeProbePlayers("SkinProbe");
        pad = new Location(Bukkit.getWorld(NamespacedKey.minecraft("tatooine_review")), -155.5, 71, 32.5, 180, 0);
        if (checkpoint().isFile()) {
            afterRestart();
            return;
        }
        owner = actors.createTracked(pad.clone().add(0, 0, 5));
        visitor = actors.createTracked(pad.clone().add(0, 0, 7));
        visitor.addAttachment(this, PERMISSION, true);
        bike = game.vehicles().deploy(owner, game.items().create("speederbike"), pad);
        check(bike != null, "Owner deploys a factory 74-Z");
        later(10, this::accessChecks);
    }

    private void accessChecks() throws Exception {
        render(bike, "modelengine:speederbike/", BIKE_PARTS);
        open(owner, bike);
        check(itemModel(owner, VEHICLE).equals(NamespacedKey.fromString("mandomc:vehicles/speederbike")),
                "Vehicle controls display the actual factory bike icon in the bottom-right");
        check(lore(owner, VEHICLE).containsAll(List.of("[Health] 50 / 50 HP", "[Fuel] 250 / 250 Rhydonium",
                "[Seats] 1", "[Hyperdrive] No", "Current skin: Factory"))
                && lore(owner, VEHICLE).stream().anyMatch(line -> line.startsWith("[Max Speed]")),
                "Vehicle icon shows fuel, health, max speed, seats, hyperdrive and the equipped skin");
        check(game.items().identify(item(owner, VEHICLE)) == null, "Summary has no deployable item identity");
        check(material(owner, HYPERDRIVE) == Material.GRAY_STAINED_GLASS_PANE, "No Hyperdrive compass for the bike");
        check(material(owner, 22) == Material.GRAY_STAINED_GLASS_PANE
                && material(owner, 31) == Material.GRAY_STAINED_GLASS_PANE, "Old standalone tank and skin slots are empty");
        check(!lore(owner, VEHICLE).contains(CHOOSE_SKIN), "Owner without permission can read stats and paint");
        click(owner, VEHICLE, ClickType.LEFT);
        check(size(owner) == 36, "Owner without permission cannot open the selector");
        verifyMenuTooltip(item(owner, VEHICLE));
        open(visitor, bike);
        check(!lore(visitor, VEHICLE).contains(CHOOSE_SKIN), "Permitted non-owner can read stats and paint");
        click(visitor, VEHICLE, ClickType.LEFT);
        check(size(visitor) == 36 && record(bike).getString("skin") == null,
                "Permitted non-owner cannot edit this 74-Z");
        access = owner.addAttachment(this, PERMISSION, true);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "vehiclefuel " + owner.getName() + " set 118");
        game.vehicles().entity(bike).setHealth(37);
        later(3, () -> {
            var lines = lore(owner, VEHICLE);
            check(lines.containsAll(List.of("[Fuel] 118 / 250 Rhydonium", "[Health] 37 / 50 HP", CHOOSE_SKIN)),
                    "Open vehicle summary updates fuel, hull health and skin access");
            check(lines.indexOf("Current skin: Factory") > lines.indexOf("[Hyperdrive] No"),
                    "Skin details follow the vehicle stats");
            click(owner, VEHICLE, ClickType.LEFT);
            later(2, this::bikeMenu);
        });
    }

    private void bikeMenu() throws Exception {
        check(size(owner) == 27, "Vehicle controls open the skin selector");
        check(itemModel(owner, FACTORY).equals(NamespacedKey.fromString("mandomc:vehicles/speederbike")),
                "Factory preview displays the original vehicle");
        check(itemModel(owner, ALTERNATE).equals(NamespacedKey.fromString("mandomc:vehicles/skins/scout_white")),
                "Scout White preview displays the matching model");
        for (int slot : List.of(FACTORY, ALTERNATE, BACK)) verifyMenuTooltip(item(owner, slot));
        var canister = project(game.items().create("rhydonium_canister"), false);
        check(canister.getComponent(ComponentTypes.LORE).orElseThrow().getLines().stream()
                .map(PlainTextComponentSerializer.plainText()::serialize).anyMatch(line -> line.startsWith("[Price]")),
                "A real inventory item retains its normal sale price");
        click(owner, ALTERNATE, ClickType.SHIFT_LEFT);
        var cursor = new ItemStack(Material.STONE);
        var drag = new InventoryDragEvent(owner.getOpenInventory(), cursor, cursor, false, Map.of(ALTERNATE, cursor));
        drag.callEvent();
        check(drag.isCancelled() && record(bike).getString("skin") == null, "Shift and drag cannot take or apply previews");
        access.setPermission(PERMISSION, false);
        click(owner, ALTERNATE, ClickType.LEFT);
        check(record(bike).getString("skin") == null, "Permission revocation invalidates an open selector");
        access.setPermission(PERMISSION, true);
        click(owner, ALTERNATE, ClickType.LEFT);
        check("scout_white".equals(record(bike).getString("skin")), "Scout White is saved on the correct vehicle");
        later(10, this::bikeApplied);
    }

    private void bikeApplied() {
        render(bike, "mandomc:vehicle_skins/scout_white/", BIKE_PARTS);
        click(owner, FACTORY, ClickType.LEFT);
        check(record(bike).getString("skin") == null, "Factory reset clears the saved paint");
        later(10, () -> {
            render(bike, "modelengine:speederbike/", BIKE_PARTS);
            click(owner, ALTERNATE, ClickType.LEFT);
            click(owner, BACK, ClickType.LEFT);
            later(3, this::packBike);
        });
    }

    private void packBike() throws Exception {
        check(itemModel(owner, VEHICLE).equals(NamespacedKey.fromString("mandomc:vehicles/skins/scout_white"))
                && lore(owner, VEHICLE).contains("Current skin: Scout White"), "Back shows the equipped skin on the vehicle icon");
        click(owner, VEHICLE, ClickType.LEFT);
        later(3, () -> {
            check(game.vehicles().pack(owner, bike), "Owner can pack a painted vehicle");
            click(owner, FACTORY, ClickType.LEFT);
            check("scout_white".equals(record(bike).getString("skin")), "Stale selector cannot edit a packed vehicle");
            var packed = findPacked(owner, "speederbike");
            verifyPackedSkin(packed, "scout_white", "Scout White");
            packed = pickUpLegacyBike(packed);
            check(bike.equals(game.vehicles().deploy(owner, packed, pad)), "Redeploy preserves the vehicle identity");
            later(10, this::paintXwing);
        });
    }

    private ItemStack pickUpLegacyBike(ItemStack painted) throws Exception {
        owner.closeInventory();
        var token = painted.getItemMeta().getPersistentDataContainer().serializeToBytes();
        var legacy = painted.clone();
        legacy.editMeta(meta -> {
            meta.setItemModel(NamespacedKey.fromString("mandomc:vehicles/speederbike"));
            meta.lore(meta.lore().stream().filter(line -> !"mandomc:vehicle-selected-skin".equals(line.insertion())).toList());
        });
        owner.getInventory().removeItem(painted);
        var dropped = owner.getWorld().dropItem(owner.getLocation(), legacy);
        dropped.setPickupDelay(0);
        NativeProbePlayers.pickup(owner, dropped);
        var result = findPacked(owner, "speederbike");
        check(Arrays.equals(token, result.getItemMeta().getPersistentDataContainer().serializeToBytes()),
                "Native pickup restores existing packed item paint without changing its vehicle token");
        verifyPackedSkin(result, "scout_white", "Scout White");
        int slot = owner.getInventory().first(result);
        check(slot >= 0 && slot < 9, "Packed bike lands in a hotbar slot");
        owner.getInventory().setHeldItemSlot(slot);
        check(result.getItemMeta().getItemModel().equals(owner.getInventory().getItemInMainHand().getItemMeta().getItemModel()),
                "Selecting the packed bike equips the painted item model");
        return result;
    }

    private void verifyPackedSkin(ItemStack packed, String id, String name) throws ReflectiveOperationException {
        String model = "mandomc:vehicles/skins/" + id;
        check(model.equals(packed.getItemMeta().getItemModel().toString()), "Packed item stores the selected model");
        var raw = packed.getItemMeta().lore().stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
        check(raw.stream().filter(line -> line.startsWith("Selected Skin: ")).toList().equals(List.of("Selected Skin: " + name))
                        && raw.contains("118/250 ⛽") && raw.contains("Health: 37 / 50"),
                "Packed item stores its selected skin alongside fuel and health");
        var inventory = project(packed, false);
        check(model.equals(inventory.getComponent(ComponentTypes.ITEM_MODEL).orElseThrow().getModelLocation().toString())
                        && inventory.getComponent(ComponentTypes.LORE).orElseThrow().getLines().stream()
                                .map(PlainTextComponentSerializer.plainText()::serialize).anyMatch(("[Selected Skin] " + name)::equals),
                "Client inventory sees the selected model and bracketed skin stat");
    }

    private void paintXwing() throws Exception {
        render(bike, "mandomc:vehicle_skins/scout_white/", BIKE_PARTS);
        checkUwingLayout();
        xwing = game.vehicles().deploy(visitor, game.items().create("xwing"), pad.clone().add(0, 0, 12));
        check(xwing != null && game.vehicles().mount(visitor, xwing, true), "Second owner pilots their X-wing");
        Bukkit.getPluginCommand("vehicle").execute(visitor, "vehicle", new String[]{"menu"});
        check(material(visitor, HYPERDRIVE) == Material.COMPASS, "X-wing Hyperdrive compass is bottom-left");
        click(visitor, HYPERDRIVE, ClickType.LEFT);
        check(PlainTextComponentSerializer.plainText().serialize(visitor.getOpenInventory().title()).equals("Hyperdrive"),
                "Bottom-left compass opens the Hyperdrive chart");
        Bukkit.getPluginCommand("vehicle").execute(visitor, "vehicle", new String[]{"menu"});
        check(lore(visitor, VEHICLE).contains(CHOOSE_SKIN), "Pilot opens the summary from the vehicle command");
        click(visitor, VEHICLE, ClickType.LEFT);
        later(3, () -> {
            check(itemModel(visitor, XWING_FACTORY).equals(NamespacedKey.fromString("mandomc:vehicles/xwing")),
                    "X-wing has its Factory preview in the four-option layout");
            check(itemModel(visitor, XWING_BLUE).equals(NamespacedKey.fromString("mandomc:vehicles/skins/blue_squadron")),
                    "X-wing has the Blue Squadron preview");
            check(itemModel(visitor, XWING_PARTISAN).equals(NamespacedKey.fromString("mandomc:vehicles/skins/partisan_xwing")),
                    "X-wing has a separate Partisan preview");
            check(itemModel(visitor, XWING_CARSON).equals(NamespacedKey.fromString("mandomc:vehicles/skins/carson_teva")),
                    "X-wing has a separate Carson Teva preview");
            for (int slot : List.of(XWING_PARTISAN, XWING_CARSON)) verifyMenuTooltip(item(visitor, slot));
            click(visitor, XWING_BLUE, ClickType.LEFT);
            check(game.vehicles().occupant(xwing, visitor.getUniqueId()), "Changing paint preserves the pilot seat");
            check("blue_squadron".equals(record(xwing).getString("skin")), "Blue Squadron is saved separately");
            later(10, () -> {
                render(xwing, "mandomc:vehicle_skins/blue_squadron/", XWING_PARTS);
                click(visitor, XWING_PARTISAN, ClickType.LEFT);
                check("partisan_xwing".equals(record(xwing).getString("skin"))
                                && game.vehicles().occupant(xwing, visitor.getUniqueId()),
                        "X-wing switches directly from Blue Squadron to Partisan while piloted");
                check(lore(visitor, XWING_PARTISAN).contains("Equipped") && lore(visitor, XWING_BLUE).contains("Click to equip"),
                        "X-wing marks the selected skin across all choices");
                later(10, () -> {
                    render(xwing, "mandomc:vehicle_skins/partisan_xwing/", XWING_PARTS);
                    click(visitor, XWING_CARSON, ClickType.LEFT);
                    check("carson_teva".equals(record(xwing).getString("skin"))
                                    && lore(visitor, XWING_CARSON).contains("Equipped")
                                    && game.vehicles().occupant(xwing, visitor.getUniqueId()),
                            "Carson Teva is selected and journaled while the owner stays seated");
                    later(10, () -> {
                        render(xwing, "mandomc:vehicle_skins/carson_teva/", XWING_PARTS);
                        packCarsonXwing();
                    });
                });
            });
        });
    }

    private void packCarsonXwing() throws Exception {
        var position = game.vehicles().entity(xwing).getLocation();
        var modeled = ModelEngineAPI.getModeledEntity(game.vehicles().entity(xwing));
        modeled.getModels().values().iterator().next().getMountManager().orElseThrow().dismountDriver();
        visitor.closeInventory();
        check(game.vehicles().pack(visitor, xwing), "The unoccupied Carson Teva X-wing can be packed");
        var packed = findPacked(visitor, "xwing");
        var inventory = project(packed, false);
        check("mandomc:vehicles/skins/carson_teva".equals(packed.getItemMeta().getItemModel().toString())
                        && inventory.getComponent(ComponentTypes.LORE).orElseThrow().getLines().stream()
                                .map(PlainTextComponentSerializer.plainText()::serialize)
                                .anyMatch("[Selected Skin] Carson Teva"::equals),
                "Packed Carson Teva paint and selected skin lore reach the inventory item");
        check(xwing.equals(game.vehicles().deploy(visitor, packed, position)), "Carson Teva X-wing redeploys with the same identity");
        paintUwing();
    }

    private void checkUwingLayout() throws Exception {
        Location uwingPad = pad.clone().add(0, 2, -12);
        uwingOwner = actors.createTracked(uwingPad.clone().add(0, 0, 4));
        uwingOwner.addAttachment(this, PERMISSION, true);
        uwing = game.vehicles().deploy(uwingOwner, game.items().create("uwing"), uwingPad);
        check(uwing != null, "Owner deploys a U-wing");
        open(uwingOwner, uwing);
        check(size(uwingOwner) == 45 && material(uwingOwner, 36) == Material.COMPASS,
                "U-wing compass sits at the lower-left corner");
        check(itemModel(uwingOwner, UWING_VEHICLE).equals(NamespacedKey.fromString("mandomc:vehicles/uwing"))
                        && lore(uwingOwner, UWING_VEHICLE).containsAll(List.of("[Seats] 8", "[Hyperdrive] Yes",
                            "Current skin: Factory", CHOOSE_SKIN)), "U-wing stats and skin action are shown at lower right");
        verifyMenuTooltip(item(uwingOwner, 36));
        verifyMenuTooltip(item(uwingOwner, UWING_VEHICLE));
    }

    private void paintUwing() {
        click(uwingOwner, UWING_VEHICLE, ClickType.LEFT);
        later(3, () -> {
            check(itemModel(uwingOwner, ALTERNATE).equals(NamespacedKey.fromString("mandomc:vehicles/skins/partisan_uwing")),
                    "U-wing uses its own Partisan preview");
            check(material(uwingOwner, XWING_PARTISAN) == Material.GRAY_STAINED_GLASS_PANE,
                    "U-wing cannot select X-wing paint");
            verifyMenuTooltip(item(uwingOwner, ALTERNATE));
            click(uwingOwner, ALTERNATE, ClickType.LEFT);
            check("partisan_uwing".equals(record(uwing).getString("skin")), "U-wing has its own persisted skin ID");
            later(10, () -> {
                render(uwing, "mandomc:vehicle_skins/partisan_uwing/", UWING_PARTS);
                paintTie();
            });
        });
    }

    private Location tiePad() {
        return pad.clone().add(20, 8, 0);
    }

    private void paintTie() throws Exception {
        var location = tiePad();
        location.clone().subtract(0, 1, 0).getBlock().setType(Material.STONE);
        var pilot = actors.createTracked(location.clone().add(0, 0, 5));
        pilot.addAttachment(this, PERMISSION, true);
        tie = game.vehicles().deploy(pilot, game.items().create("tiefighter"), location);
        check(tie != null, "Owner deploys the factory TIE");
        open(pilot, tie);
        check(lore(pilot, VEHICLE).containsAll(List.of("[Hyperdrive] No", CHOOSE_SKIN)),
                "TIE controls offer its skin picker");
        click(pilot, VEHICLE, ClickType.LEFT);
        later(3, () -> {
            check(itemModel(pilot, ALTERNATE).equals(NamespacedKey.fromString("mandomc:vehicles/skins/sabine_wren")),
                    "TIE picker has its own Sabine Wren preview");
            verifyMenuTooltip(item(pilot, ALTERNATE));
            click(pilot, ALTERNATE, ClickType.LEFT);
            check("sabine_wren".equals(record(tie).getString("skin")), "Sabine Wren is journaled for the TIE");
            later(12, () -> {
                render(tie, "mandomc:vehicle_skins/sabine_wren/", TIE_PARTS);
                pilot.closeInventory();
                check(game.vehicles().pack(pilot, tie), "The painted TIE packs");
                var packed = findPacked(pilot, "tiefighter");
                var lore = project(packed, false).getComponent(ComponentTypes.LORE).orElseThrow().getLines();
                check("mandomc:vehicles/skins/sabine_wren".equals(packed.getItemMeta().getItemModel().toString())
                                && lore.stream().map(PlainTextComponentSerializer.plainText()::serialize)
                                        .anyMatch("[Selected Skin] Sabine Wren"::equals),
                        "Packed TIE displays Sabine's paint and selected skin lore");
                check(tie.equals(game.vehicles().deploy(pilot, packed, location)), "The painted TIE redeploys");
                saveCheckpoint();
            });
        });
    }

    private void saveCheckpoint() throws Exception {
        var data = new YamlConfiguration();
        check(game.vehicles().pack(owner, bike), "Painted bike can stay packed through a full restart");
        var packed = findPacked(owner, "speederbike");
        data.set("packed-bike", Base64.getEncoder().encodeToString(packed.serializeAsBytes()));
        data.set("bike", bike.toString());
        data.set("xwing", xwing.toString());
        data.set("uwing", uwing.toString());
        data.set("tie", tie.toString());
        data.set("checks", checks);
        data.save(checkpoint());
        getLogger().info("VEHICLE SKINS READY FOR RESTART " + checks + " checks");
        shutdown();
    }

    private void afterRestart() throws Exception {
        var data = YamlConfiguration.loadConfiguration(checkpoint());
        checks = data.getInt("checks");
        bike = UUID.fromString(data.getString("bike"));
        xwing = UUID.fromString(data.getString("xwing"));
        uwing = UUID.fromString(data.getString("uwing"));
        tie = UUID.fromString(data.getString("tie"));
        Player newOwner = actors.createTracked(pad.clone().add(0, 0, 5));
        actors.createTracked(pad.clone().add(0, 0, 15));
        actors.createTracked(pad.clone().add(0, 2, -8));
        actors.createTracked(tiePad().add(0, 0, 5));
        later(20, () -> {
            check("scout_white".equals(record(bike).getString("skin")), "Bike journal retains Scout White across JVM restart");
            check("carson_teva".equals(record(xwing).getString("skin")), "X-wing journal retains Carson Teva across JVM restart");
            check("partisan_uwing".equals(record(uwing).getString("skin")), "U-wing journal retains Partisan across JVM restart");
            check("sabine_wren".equals(record(tie).getString("skin")), "TIE journal retains Sabine Wren across JVM restart");
            render(xwing, "mandomc:vehicle_skins/carson_teva/", XWING_PARTS);
            render(uwing, "mandomc:vehicle_skins/partisan_uwing/", UWING_PARTS);
            render(tie, "mandomc:vehicle_skins/sabine_wren/", TIE_PARTS);
            var packed = ItemStack.deserializeBytes(Base64.getDecoder().decode(data.getString("packed-bike")));
            verifyPackedSkin(packed, "scout_white", "Scout White");
            check(bike.equals(game.vehicles().deploy(newOwner, packed, pad)),
                    "Transferred packed item keeps its identity and deploys for its new owner after restart");
            later(12, () -> {
                render(bike, "mandomc:vehicle_skins/scout_white/", BIKE_PARTS);
                Files.delete(checkpoint().toPath());
                getLogger().info("VEHICLE SKINS PASSED " + checks + " checks");
                shutdown();
            });
        });
    }

    private File checkpoint() {
        return new File(getDataFolder(), "restart.yml");
    }

    private org.bukkit.configuration.ConfigurationSection record(UUID id) {
        return YamlConfiguration.loadConfiguration(new File(game.getDataFolder(), "data/vehicles.yml"))
                .getConfigurationSection("vehicles." + id);
    }

    private void render(UUID id, String prefix, Set<String> parts) {
        var model = ModelEngineAPI.getModeledEntity(game.vehicles().entity(id)).getModels().values().iterator().next();
        var renderer = (DisplayRenderer) model.getModelRenderer();
        var rendered = renderer.getRendered().values().stream().flatMap(bone -> bone.getModel().values().stream())
                .map(bone -> bone.getModel().get().getItemMeta().getItemModel().toString())
                .collect(Collectors.toSet());
        var expected = parts.stream().map(prefix::concat).collect(Collectors.toSet());
        if (!rendered.equals(expected)) {
            var sources = model.getBones().values().stream().flatMap(bone -> bone.getModels().getItems().values().stream())
                    .map(item -> item.getItemMeta().getItemModel().toString()).collect(Collectors.toSet());
            String tracking = Boolean.toString(model.getModeledEntity().getBase().getData().hasTracking());
            throw new AssertionError("Expected ModelEngine render items " + expected + ", rendered " + rendered
                    + ", bone items " + sources + ", tracking " + tracking);
        }
        checks++;
    }

    private ItemStack findPacked(Player player, String type) {
        for (var item : player.getInventory().getContents()) if (type.equals(game.items().identify(item))) return item;
        throw new AssertionError("Missing packed " + type);
    }

    private void open(Player player, UUID id) {
        new PlayerInteractEntityEvent(player, game.vehicles().entity(id), EquipmentSlot.HAND).callEvent();
    }

    private void click(Player player, int slot, ClickType type) {
        var action = type == ClickType.SHIFT_LEFT ? InventoryAction.MOVE_TO_OTHER_INVENTORY : InventoryAction.PICKUP_ALL;
        var event = new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER, slot, type, action);
        event.callEvent();
        check(event.isCancelled(), "Vehicle menu protects items at slot " + slot);
    }

    private int size(Player player) {
        return player.getOpenInventory().getTopInventory().getSize();
    }

    private Material material(Player player, int slot) {
        return item(player, slot).getType();
    }

    private NamespacedKey itemModel(Player player, int slot) {
        return item(player, slot).getItemMeta().getItemModel();
    }

    private ItemStack item(Player player, int slot) {
        return player.getOpenInventory().getTopInventory().getItem(slot);
    }

    private List<String> lore(Player player, int slot) {
        return item(player, slot).getItemMeta().lore().stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
    }

    private com.github.retrooper.packetevents.protocol.item.ItemStack project(ItemStack item, boolean menu)
            throws ReflectiveOperationException {
        var field = MandoPlugin.class.getDeclaredField("inventoryBadges");
        field.setAccessible(true);
        var badges = field.get(game);
        var tooltip = badges.getClass().getDeclaredMethod("tooltip",
                com.github.retrooper.packetevents.protocol.item.ItemStack.class, boolean.class);
        tooltip.setAccessible(true);
        return (com.github.retrooper.packetevents.protocol.item.ItemStack) tooltip.invoke(badges,
                SpigotConversionUtil.fromBukkitItemStack(item), menu);
    }

    private void verifyMenuTooltip(ItemStack item) throws ReflectiveOperationException {
        var original = SpigotConversionUtil.fromBukkitItemStack(item).getComponent(ComponentTypes.LORE);
        check(project(item, true).getComponent(ComponentTypes.LORE).equals(original)
                        && project(item, false).getComponent(ComponentTypes.LORE).equals(original),
                "Tooltip projection does not add sale prices to " + item.getType());
    }

    private void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
        checks++;
    }

    private interface Step {
        void run() throws Exception;
    }

    private void later(int ticks, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                step.run();
            } catch (Throwable error) {
                getLogger().log(java.util.logging.Level.SEVERE, "VEHICLE SKINS FAILED", error);
                shutdown();
            }
        }, ticks);
    }

    private void shutdown() {
        try {
            if (actors != null) actors.close();
        } finally {
            Bukkit.shutdown();
        }
    }
}
