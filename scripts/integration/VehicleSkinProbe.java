package net.mandomc.verification;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.render.DisplayRenderer;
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
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Cosmetic access, live rendering and journal round trip on a disposable Paper/ModelEngine fixture. */
public final class VehicleSkinProbe extends JavaPlugin {
    private static final String PERMISSION = "mandomc.vehicles.skins";
    private static final int SKINS = 31, FACTORY = 11, ALTERNATE = 15, BACK = 22;
    private static final Set<String> BIKE_PARTS = Set.of("speeder", "weapon_one", "weapon_two");
    private static final Set<String> XWING_PARTS = Set.of("body", "cockpit", "front_leg", "front_leg_foot",
            "left_leg", "right_leg", "left_top_wing", "right_top_wing", "left_bottom_wing", "right_bottom_wing");
    private MandoPlugin game;
    private NativeProbePlayers actors;
    private Player owner, visitor;
    private PermissionAttachment access;
    private Location pad;
    private UUID bike, xwing;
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

    private void accessChecks() {
        render(bike, "modelengine:speederbike/", BIKE_PARTS);
        open(owner, bike);
        check(material(owner, SKINS) == Material.GRAY_STAINED_GLASS_PANE, "Owner without permission has no skin button");
        click(owner, SKINS, ClickType.LEFT);
        check(size(owner) == 36, "Owner without permission cannot open the selector");
        open(visitor, bike);
        check(material(visitor, SKINS) == Material.GRAY_STAINED_GLASS_PANE, "Permitted non-owner has no skin button");
        click(visitor, SKINS, ClickType.LEFT);
        check(size(visitor) == 36 && record(bike).getString("skin") == null,
                "Permitted non-owner cannot edit this 74-Z");
        access = owner.addAttachment(this, PERMISSION, true);
        later(3, () -> {
            check(material(owner, SKINS) == Material.BRUSH, "Permitted owner gets the skin button");
            click(owner, SKINS, ClickType.LEFT);
            later(2, this::bikeMenu);
        });
    }

    private void bikeMenu() {
        check(size(owner) == 27, "Vehicle controls open the skin selector");
        check(itemModel(owner, FACTORY).equals(NamespacedKey.fromString("mandomc:vehicles/speederbike")),
                "Factory preview displays the original vehicle");
        check(itemModel(owner, ALTERNATE).equals(NamespacedKey.fromString("mandomc:vehicles/skins/scout_white")),
                "Scout White preview displays the matching model");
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
        check(material(owner, SKINS) == Material.BRUSH, "Back returns to vehicle controls");
        click(owner, SKINS, ClickType.LEFT);
        later(3, () -> {
            check(game.vehicles().pack(owner, bike), "Owner can pack a painted vehicle");
            click(owner, FACTORY, ClickType.LEFT);
            check("scout_white".equals(record(bike).getString("skin")), "Stale selector cannot edit a packed vehicle");
            var packed = findPacked(owner, "speederbike");
            check(bike.equals(game.vehicles().deploy(owner, packed, pad)), "Redeploy preserves the vehicle identity");
            later(10, this::paintXwing);
        });
    }

    private void paintXwing() {
        render(bike, "mandomc:vehicle_skins/scout_white/", BIKE_PARTS);
        xwing = game.vehicles().deploy(visitor, game.items().create("xwing"), pad.clone().add(0, 0, 12));
        check(xwing != null && game.vehicles().mount(visitor, xwing, true), "Second owner pilots their X-wing");
        Bukkit.getPluginCommand("vehicle").execute(visitor, "vehicle", new String[]{"menu"});
        check(material(visitor, SKINS) == Material.BRUSH, "Pilot opens the Skins control from the vehicle command");
        click(visitor, SKINS, ClickType.LEFT);
        later(3, () -> {
            check(itemModel(visitor, ALTERNATE).equals(NamespacedKey.fromString("mandomc:vehicles/skins/blue_squadron")),
                    "X-wing has the Blue Squadron preview");
            click(visitor, ALTERNATE, ClickType.LEFT);
            check(game.vehicles().occupant(xwing, visitor.getUniqueId()), "Changing paint preserves the pilot seat");
            check("blue_squadron".equals(record(xwing).getString("skin")), "Blue Squadron is saved separately");
            later(10, () -> {
                render(xwing, "mandomc:vehicle_skins/blue_squadron/", XWING_PARTS);
                var data = new YamlConfiguration();
                data.set("bike", bike.toString());
                data.set("xwing", xwing.toString());
                data.set("checks", checks);
                data.save(checkpoint());
                getLogger().info("VEHICLE SKINS READY FOR RESTART " + checks + " checks");
                shutdown();
            });
        });
    }

    private void afterRestart() throws Exception {
        var data = YamlConfiguration.loadConfiguration(checkpoint());
        checks = data.getInt("checks");
        bike = UUID.fromString(data.getString("bike"));
        xwing = UUID.fromString(data.getString("xwing"));
        actors.createTracked(pad.clone().add(0, 0, 5));
        actors.createTracked(pad.clone().add(0, 0, 15));
        later(20, () -> {
            check("scout_white".equals(record(bike).getString("skin")), "Bike journal retains Scout White across JVM restart");
            check("blue_squadron".equals(record(xwing).getString("skin")), "X-wing journal retains Blue Squadron across JVM restart");
            render(bike, "mandomc:vehicle_skins/scout_white/", BIKE_PARTS);
            render(xwing, "mandomc:vehicle_skins/blue_squadron/", XWING_PARTS);
            Files.delete(checkpoint().toPath());
            getLogger().info("VEHICLE SKINS PASSED " + checks + " checks");
            shutdown();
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
        check(rendered.equals(parts.stream().map(prefix::concat).collect(Collectors.toSet())),
                "ModelEngine displays " + prefix + " on every expected part (actual " + rendered + ")");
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
        return player.getOpenInventory().getTopInventory().getItem(slot).getType();
    }

    private NamespacedKey itemModel(Player player, int slot) {
        return player.getOpenInventory().getTopInventory().getItem(slot).getItemMeta().getItemModel();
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
