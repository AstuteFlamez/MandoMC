package net.mandomc.verification;

import java.util.Arrays;
import java.util.Objects;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.enchantments.EnchantmentService;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.bukkit.inventory.view.AnvilView;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

public final class SaberCustomizationProbe extends JavaPlugin {
    private static final String[] PARTS = {"precision_emitter_coil", "durasteel", "plasma_capacitor_array"};
    private static final NamespacedKey HELD = new NamespacedKey("mandomc", "workbench_inputs");
    private MandoPlugin mando;
    private Player player;
    private NativeProbePlayers players;
    private int checks;

    @Override public void onEnable() {
        Bukkit.getScheduler().runTaskLater(this, this::verify, 160);
    }

    private void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    private ItemStack stack(String id, int count) {
        return Objects.requireNonNull(mando.items().create(id), id).asQuantity(count);
    }

    private int count(String id) {
        return Arrays.stream(player.getInventory().getStorageContents())
                .filter(item -> id.equals(mando.items().identify(item))).mapToInt(ItemStack::getAmount).sum();
    }

    private String preview() {
        return mando.items().identify(player.getOpenInventory().getTopInventory().getItem(22));
    }

    private void click(int slot, String action) throws Exception {
        var handle = player.getClass().getMethod("getHandle").invoke(player);
        var menu = handle.getClass().getField("containerMenu").get(handle);
        var type = Class.forName("net.minecraft.world.inventory.ContainerInput");
        var packetType = Class.forName("net.minecraft.network.protocol.game.ServerboundContainerClickPacket");
        var mapType = Class.forName("it.unimi.dsi.fastutil.ints.Int2ObjectMap");
        var changes = Class.forName("it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap").getConstructor().newInstance();
        var hashed = Class.forName("net.minecraft.network.HashedStack");
        var packet = packetType.getConstructor(int.class, int.class, short.class, byte.class, type, mapType, hashed)
                .newInstance(menu.getClass().getField("containerId").getInt(menu),
                        menu.getClass().getMethod("getStateId").invoke(menu), (short) slot, (byte) 0,
                        type.getField(action).get(null), changes, hashed.getField("EMPTY").get(null));
        var connection = handle.getClass().getField("connection").get(handle);
        connection.getClass().getMethod("handleContainerClick", packetType).invoke(connection, packet);
    }

    private void hotbar(int slot) throws Exception { click(63 + slot, "QUICK_MOVE"); }

    private void stats(String id, double damage, double speed) {
        var meta = stack(id, 1).getItemMeta();
        check(Math.abs(meta.getAttributeModifiers(Attribute.ATTACK_DAMAGE).iterator().next().getAmount() + 1 - damage) < .001,
                id + " damage");
        check(Math.abs(meta.getAttributeModifiers(Attribute.ATTACK_SPEED).iterator().next().getAmount() + 4 - speed) < .001,
                id + " speed");
    }

    private void verify() {
        try {
            players = new NativeProbePlayers("SaberBuilder");
            mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
            check(mando.forge() != null, "workbench bootstrap");
            var world = Bukkit.getWorlds().getFirst();
            var station = world.getBlockAt(-200, 200, -200);
            station.getChunk().load();
            station.setType(Material.SMITHING_TABLE);
            station.getChunk().getPersistentDataContainer().set(new NamespacedKey("mandomc", "forge_-200_200_-200"),
                    PersistentDataType.BYTE, (byte) 1);
            player = players.create(station.getLocation().add(.5, 1, .5));
            player.setGameMode(GameMode.SURVIVAL);

            // Exercise the original placed block's interact route and real inventory click packets.
            var rightClick = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null, station,
                    org.bukkit.block.BlockFace.UP, EquipmentSlot.HAND, new Vector(.5, 1, .5));
            rightClick.setUseInteractedBlock(Event.Result.ALLOW);
            rightClick.callEvent();
            check(player.getOpenInventory().getTopInventory().getSize() == 36, "placed station opens new picker");

            var inv = player.getInventory();
            inv.setItem(0, stack("double_hilt", 2));
            inv.setItem(1, stack("blue_kyber", 2));
            hotbar(0);
            hotbar(1);
            check(count("double_hilt") == 1 && count("blue_kyber") == 1, "one actual item moved from each stack");
            check(player.getPersistentDataContainer().has(HELD, PersistentDataType.BYTE_ARRAY), "escrow persisted");
            check("standard_double_blue_lightsaber".equals(preview()), "standard blue double as the first design");
            var lore = player.getOpenInventory().getTopInventory().getItem(22).lore().stream()
                    .map(PlainTextComponentSerializer.plainText()::serialize).toList();
            check(lore.contains("Base damage 7.0 HP") && lore.contains("Attack speed 2.0"), "picker shows double stats");
            click(23, "PICKUP");
            String named = preview();
            check(named != null && !named.startsWith("standard_"), "next design is a compatible named saber");
            click(22, "QUICK_MOVE");
            check(count(named) == 0, "preview cannot be taken");
            click(31, "PICKUP");
            check(count(named) == 0 && count("double_hilt") == 1, "missing parts preserves inputs");
            for (int i = 0; i < PARTS.length; i++) inv.setItem(i + 2, stack(PARTS[i], 2));
            click(31, "PICKUP");
            check(count(named) == 1, "selected named design assembled");
            for (String part : PARTS) check(count(part) == 1, "exactly one part consumed " + part);
            check(!player.getPersistentDataContainer().has(HELD), "confirmation closes escrow");
            click(31, "PICKUP");
            check(count(named) == 1, "repeat confirm has no remaining inputs");

            inv.clear();
            var original = stack(named, 1);
            original.addUnsafeEnchantment(Enchantment.SHARPNESS, 3);
            original.editMeta(meta -> {
                meta.displayName(net.kyori.adventure.text.Component.text("My saber"));
                ((org.bukkit.inventory.meta.Damageable) meta).setDamage(71);
                ((org.bukkit.inventory.meta.Repairable) meta).setRepairCost(6);
                meta.getPersistentDataContainer().set(new NamespacedKey("mandomc", "probe_extra"), PersistentDataType.INTEGER, 17);
            });
            inv.setItem(0, original);
            inv.setItem(1, stack("purple_kyber", 1));
            hotbar(0);
            check(named.equals(preview()), "existing saber preselects current design");
            hotbar(1);
            String purple = "standard_double_purple_lightsaber";
            check(purple.equals(preview()), "replacement crystal filters within existing type");
            for (int i = 0; i < 36; i++) inv.setItem(i, new ItemStack(Material.COBBLESTONE, 64));
            click(31, "PICKUP");
            check(count(purple) == 0 && purple.equals(preview()), "full inventory does not consume swap");
            inv.setItem(3, null);
            inv.setItem(4, null);
            click(31, "PICKUP");
            check(count(purple) == 1 && count("blue_kyber") == 1, "crystal swap returns original color once");
            var edited = Arrays.stream(inv.getStorageContents()).filter(item -> purple.equals(mando.items().identify(item)))
                    .findFirst().orElseThrow();
            check(edited.getEnchantmentLevel(Enchantment.SHARPNESS) == 3, "enchantment carried");
            var meta = edited.getItemMeta();
            check(((org.bukkit.inventory.meta.Damageable) meta).getDamage() == 71, "wear carried");
            check(((org.bukkit.inventory.meta.Repairable) meta).getRepairCost() == 6, "repair history carried");
            check("My saber".equals(PlainTextComponentSerializer.plainText().serialize(meta.displayName())), "rename carried");
            check(meta.getPersistentDataContainer().get(new NamespacedKey("mandomc", "probe_extra"), PersistentDataType.INTEGER) == 17,
                    "additional persistent metadata carried");

            inv.clear();
            inv.setItem(0, stack("crossguard_hilt", 1));
            player.setItemOnCursor(stack("white_kyber", 2));
            hotbar(0);
            click(11, "PICKUP");
            check("standard_crossguard_white_lightsaber".equals(preview())
                    && player.getItemOnCursor().getAmount() == 1, "cursor deposit takes one crystal");
            click(11, "PICKUP");
            check(player.getItemOnCursor().getAmount() == 1, "occupied cursor protects both inputs");
            player.setItemOnCursor(null);
            player.closeInventory();
            check(count("crossguard_hilt") == 1 && count("white_kyber") == 1 && !player.getPersistentDataContainer().has(HELD),
                    "closing returns deposits");

            stats("obiwan", 8, 1.6);
            stats(named, 7, 2);
            stats("kylo_ren_lightsaber", 10, 1.2);
            stats("standard_crossguard_white_lightsaber", 10, 1.2);
            var starter = stack("blue_training_lightsaber", 1);
            EnchantmentService.markStarterSaber(starter);
            mando.enchantments().maintain(starter);
            check(starter.getItemMeta().getAttributeModifiers(Attribute.ATTACK_DAMAGE).iterator().next().getAmount() == 3,
                    "starter keeps 4 damage");
            check(Bukkit.getRecipe(new NamespacedKey("mandomc", "craft_single_hilt")) != null
                    && Bukkit.getRecipe(new NamespacedKey("mandomc", "craft_double_hilt")) != null
                    && Bukkit.getRecipe(new NamespacedKey("mandomc", "craft_crossguard_hilt")) != null, "three native hilt recipes");
            check(Bukkit.getRecipe(new NamespacedKey("mandomc", "craft_obiwan")) == null
                    && Bukkit.getRecipe(new NamespacedKey("mandomc", "refinish_ahsoka_tano_blue_lightsaber")) == null,
                    "assembly and styling must use the picker");
            var crates = Bukkit.getServicesManager().load(net.mandomc.gameplay.crates.CrateService.class);
            check(crates != null && crates.definitions().get("kyber").rewards().entries().stream()
                    .anyMatch(entry -> "black_kyber".equals(entry.value().item())), "Ilum pool includes rare black kyber");
            check(crates.definitions().values().stream().filter(def -> !def.id().equals("kyber"))
                    .flatMap(def -> def.rewards().entries().stream()).noneMatch(entry -> entry.value().item().endsWith("_kyber")),
                    "event and voting crates contain no kyber");
            inv.clear();
            player.setLevel(30);
            mando.forge().open(player, station);
            inv.setItem(0, stack("standard_double_blue_lightsaber", 1));
            hotbar(0);
            click(34, "PICKUP");
            Bukkit.getScheduler().runTaskLater(this, this::verifyUpgradesAndIlum, 2);
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void verifyUpgradesAndIlum() {
        try {
            check(player.getOpenInventory() instanceof AnvilView, "upgrades opens the native anvil");
            var view = (AnvilView) player.getOpenInventory();
            check("standard_double_blue_lightsaber".equals(mando.items().identify(view.getTopInventory().getFirstItem())),
                    "upgrade view receives inserted saber");
            var book = new ItemStack(Material.ENCHANTED_BOOK);
            book.editMeta(EnchantmentStorageMeta.class, meta -> meta.addStoredEnchant(Enchantment.SHARPNESS, 1, false));
            view.getTopInventory().setSecondItem(book);
            var result = view.getTopInventory().getResult();
            check(result != null && result.getEnchantmentLevel(Enchantment.SHARPNESS) == 1 && view.getRepairCost() > 0,
                    "native upgrade and XP cost preview");
            int level = player.getLevel();
            click(2, "QUICK_MOVE");
            check(player.getLevel() < level && Arrays.stream(player.getInventory().getStorageContents()).anyMatch(
                    item -> item != null && item.getEnchantmentLevel(Enchantment.SHARPNESS) == 1),
                    "native upgrade spends XP and returns enchanted saber");
            player.closeInventory();

            var parkour = Bukkit.getServicesManager().load(net.mandomc.gameplay.ilum.ParkourService.class);
            check(parkour != null, "Ilum course is available");
            var config = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                    new java.io.File(mando.getDataFolder(), "parkour/ilum.yml"));
            var finish = (java.util.List<?>) config.getMapList("npcs").stream().filter(row -> Boolean.TRUE.equals(row.get("finish")))
                    .findFirst().orElseThrow().get("location");
            var at = new Location(parkour.world(), ((Number) finish.get(0)).doubleValue(),
                    ((Number) finish.get(1)).doubleValue(), ((Number) finish.get(2)).doubleValue());
            at.getChunk().load();
            player = players.create(at);
            armFinish();
            parkour.finish(player);
            check(!parkour.active(player), "course completion restores the player");
            check(Arrays.stream(player.getInventory().getStorageContents()).map(mando.items()::identify)
                    .anyMatch(id -> id != null && id.endsWith("_kyber")), "Ilum completion awards a direct crystal");
            check(count("ilum_kyber_crate_key") == 0, "completion supplies the crystal directly");
            var reward = new NamespacedKey("mandomc", "ilum_last_key");
            check(player.getPersistentDataContainer().has(reward, PersistentDataType.LONG), "Ilum cooldown recorded");
            finish(null);
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void armFinish() {
        net.mandomc.gameplay.ilum.ParkourInventory.capture(player);
        var data = player.getPersistentDataContainer();
        data.set(new NamespacedKey("mandomc", "ilum_run"), PersistentDataType.STRING, java.util.UUID.randomUUID().toString());
        data.set(new NamespacedKey("mandomc", "ilum_checkpoint"), PersistentDataType.INTEGER, 4);
        data.set(new NamespacedKey("mandomc", "ilum_ranked"), PersistentDataType.BYTE, (byte) 1);
    }

    private void finish(Throwable failure) {
        if (failure == null) getLogger().info("SABER CUSTOMIZATION PAPER PASS " + checks + " checks");
        else getLogger().log(java.util.logging.Level.SEVERE, "SABER CUSTOMIZATION PAPER FAIL after " + checks + " checks", failure);
        try {
            if (players != null) players.close();
        } finally {
            Bukkit.shutdown();
        }
    }
}
