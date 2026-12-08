package net.mandomc.verification;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.admin.StaffInventory;
import net.mandomc.gameplay.enchantments.EnchantmentService;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

public final class SaberCustomizationProbe extends JavaPlugin {
    private static final String TAG = "mandomc_workbench_";
    private static final String ESCROW_TAG = "mandomc_saber_workbench";
    private static final NamespacedKey DESIGN_SCREEN = new NamespacedKey("mandomc", "sabers/workbench_hologram");
    private static final NamespacedKey FIT_SCREEN = new NamespacedKey("mandomc", "sabers/workbench_hologram_fit");
    private static final NamespacedKey HELD = new NamespacedKey("mandomc", "workbench_inputs");
    private static final NamespacedKey STAFF_HELD = new NamespacedKey("mandomc", "workbench_staff_inputs");
    private MandoPlugin mando;
    private NativeProbePlayers players;
    private Player owner;
    private Player visitor;
    private Block bench;
    private Block second;
    private int checks;

    @FunctionalInterface private interface Step { void run() throws Exception; }

    @Override public void onEnable() { later(160, this::start); }

    private void later(int delay, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try { step.run(); } catch (Throwable failure) { finish(failure); }
        }, delay);
    }

    private void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        checks++;
    }

    private ItemStack stack(String id, int count) { return mando.items().create(id).asQuantity(count); }

    private int count(Player player, String id) {
        return Arrays.stream(player.getInventory().getStorageContents())
                .filter(item -> id.equals(mando.items().identify(item))).mapToInt(ItemStack::getAmount).sum();
    }

    private int count(String id) { return count(owner, id); }

    private void hand(String id, int amount) {
        owner.getInventory().setItemInMainHand(id == null ? null : stack(id, amount));
    }

    private void block(Player player, Block at, Action action) {
        var event = new PlayerInteractEvent(player, action, player.getInventory().getItemInMainHand(),
                at, BlockFace.UP, EquipmentSlot.HAND, new Vector(.5, 1, .5));
        event.setUseInteractedBlock(Event.Result.ALLOW);
        event.callEvent();
        check(event.isCancelled(), "bench click replaces vanilla use");
    }

    private List<Interaction> targets(String action) {
        var center = bench.getLocation().add(1, 1.5, .5);
        return center.getWorld().getNearbyEntities(center, 2.5, 2, 2.5, e -> e.getScoreboardTags().contains(TAG + action))
                .stream().filter(Interaction.class::isInstance).map(Interaction.class::cast)
                .sorted(Comparator.comparingDouble(entity -> entity.getLocation().getX())).toList();
    }

    private List<TextDisplay> labels() {
        var center = bench.getLocation().add(1, 1.5, .5);
        return center.getWorld().getNearbyEntities(center, 3, 3, 3,
                        e -> e instanceof TextDisplay && e.getScoreboardTags().contains(ESCROW_TAG))
                .stream().map(TextDisplay.class::cast)
                .sorted(Comparator.comparingDouble(entity -> entity.getLocation().getX())).toList();
    }

    private List<ItemDisplay> screens() {
        var center = bench.getLocation().add(1, 2, .5);
        return center.getWorld().getNearbyEntitiesByType(ItemDisplay.class, center, 2.5, 2, 2.5,
                item -> item.getScoreboardTags().contains(ESCROW_TAG)
                        && (DESIGN_SCREEN.equals(screenModel(item)) || FIT_SCREEN.equals(screenModel(item))))
                .stream().toList();
    }

    private static NamespacedKey screenModel(ItemDisplay item) {
        return item.getItemStack().getItemMeta().getItemModel();
    }

    private static boolean uniformScreenScale(ItemDisplay item) {
        var scale = item.getTransformation().getScale();
        return scale.x == scale.y && scale.y == scale.z;
    }

    private void checkKyberColors(String sentence, Map<String, Integer> colors) {
        var plain = PlainTextComponentSerializer.plainText();
        var hint = labels().stream().map(TextDisplay::text)
                .filter(label -> sentence.equals(plain.serialize(label))).findFirst().orElseThrow();
        var visibleColors = new java.util.HashMap<String, Integer>();
        for (var part : hint.iterable(ComponentIteratorType.DEPTH_FIRST)) {
            if (part instanceof TextComponent name && colors.containsKey(name.content()) && name.color() != null) {
                visibleColors.put(name.content(), name.color().value());
            }
        }
        check(visibleColors.equals(colors), "compatible kyber names have their matching text colors");
    }

    private void alignedLabels() {
        var labels = labels();
        var depth = labels.getFirst().getLocation().getZ();
        check(labels.stream().allMatch(label -> label.isShadowed() && !label.isDefaultBackground()
                        && label.getBackgroundColor().getAlpha() == 0), "labels have clear backgrounds and shadowed text");
        check(labels.stream().allMatch(label -> label.getBillboard() == Display.Billboard.FIXED
                        && label.getLocation().getZ() == depth && label.getLocation().getYaw() == 0),
                "every text row shares the same front plane and facing");
        var heights = labels.stream().map(label -> label.getLocation().getY()).distinct().sorted().toList();
        check(heights.size() == 3, "components, navigation and designs occupy three distinct rows");
        check(labels.stream().filter(label -> label.getLocation().getY() == heights.get(2)).count() == 3,
                "all three design labels share one line");
        var modelCenter = bench.getLocation().add(1, 2.73, .5);
        var previews = modelCenter.getWorld().getNearbyEntities(modelCenter, 3, .7, 1,
                        e -> e instanceof ItemDisplay && e.getScoreboardTags().contains(ESCROW_TAG))
                .stream().map(ItemDisplay.class::cast)
                .filter(item -> item.getItemDisplayTransform() == ItemDisplay.ItemDisplayTransform.FIXED).toList();
        check(previews.size() == 3, "all three saber models share their own row");
        check(previews.stream().allMatch(preview -> {
            var at = preview.getLocation();
            return preview.getBillboard() == Display.Billboard.FIXED && at.getYaw() == 0 && at.getZ() == depth
                    && heights.get(2) - at.getY() > .8
                    && labels.stream().anyMatch(label -> label.getLocation().getY() == heights.get(2)
                            && label.getLocation().getX() == at.getX());
        }), "fixed previews share the label plane with a clear vertical gap");
        var rowCounts = heights.stream()
                .map(height -> labels.stream().filter(label -> label.getLocation().getY() == height).count()).toList();
        check(rowCounts.equals(List.of(3L, 2L, 3L)), "part, navigation and design controls align in their own rows");
        for (double height : heights) {
            var row = labels.stream().filter(label -> label.getLocation().getY() == height).toList();
            for (int index = 1; index < row.size(); index++) {
                var left = row.get(index - 1);
                var right = row.get(index);
                check(right.getLocation().getX() - left.getLocation().getX() > halfWidth(left) + halfWidth(right),
                        "neighboring labels have clearance even at their maximum line width");
            }
        }
        var hits = List.of("design", "fit", "next", "remove_hilt", "remove_crystal", "return_all").stream()
                .flatMap(action -> targets(action).stream()).toList();
        check(hits.stream().noneMatch(left -> hits.stream().anyMatch(right -> left != right
                        && left.getBoundingBox().overlaps(right.getBoundingBox()))), "click zones stay separate");
    }

    private static double halfWidth(TextDisplay label) {
        return (label.getLineWidth() + 2) * label.getTransformation().getScale().x * .025 / 2;
    }

    private Object handle(Player player) throws Exception {
        return player.getClass().getMethod("getHandle").invoke(player);
    }

    private void click(Player player, String action, int index, boolean attack) throws Exception {
        var entity = targets(action).get(index);
        var handle = handle(player);
        var connection = handle.getClass().getField("connection").get(handle);
        var packetType = Class.forName("net.minecraft.network.protocol.game.Serverbound" + (attack ? "Attack" : "Interact") + "Packet");
        Object packet;
        if (attack) {
            packet = packetType.getConstructor(int.class).newInstance(entity.getEntityId());
        } else {
            var handType = Class.forName("net.minecraft.world.InteractionHand");
            var vecType = Class.forName("net.minecraft.world.phys.Vec3");
            var hit = vecType.getConstructor(double.class, double.class, double.class).newInstance(0, .1, 0);
            packet = packetType.getConstructor(int.class, handType, vecType, boolean.class)
                    .newInstance(entity.getEntityId(), handType.getField("MAIN_HAND").get(null), hit, false);
        }
        connection.getClass().getMethod(attack ? "handleAttack" : "handleInteract", packetType).invoke(connection, packet);
    }

    private ItemStack model(String id) {
        var center = bench.getLocation().add(1, 1.5, .5);
        return center.getWorld().getNearbyEntities(center, 2, 2, 2, e -> e instanceof ItemDisplay
                        && e.getScoreboardTags().contains(ESCROW_TAG)).stream().map(ItemDisplay.class::cast)
                .map(ItemDisplay::getItemStack).filter(item -> id.equals(mando.items().identify(item)))
                .findFirst().orElseThrow();
    }

    private void start() throws Exception {
        players = new NativeProbePlayers("SaberBench");
        mando = (MandoPlugin) Bukkit.getPluginManager().getPlugin("MandoMC");
        check(mando.forge() != null, "workbench bootstrap");
        var world = Bukkit.getWorld(org.bukkit.NamespacedKey.minecraft("devworld"));
        if (world == null) world = Bukkit.getWorlds().getFirst();
        bench = world.getBlockAt(-200, 200, -200);
        second = bench.getRelative(BlockFace.EAST);
        bench.getChunk().load();
        // The disposable fixture keeps its world between runs, including drops from earlier probes.
        workbenchDrops().forEach(Item::remove);
        owner = players.create(bench.getLocation().add(1, 0, 2.6));
        visitor = players.create(bench.getLocation().add(1.4, 0, 2.7));
        for (var player : List.of(owner, visitor)) player.setGameMode(GameMode.SURVIVAL);
        handle(owner).getClass().getMethod("setYRot", float.class).invoke(handle(owner), 180f);
        for (var cell : List.of(bench, second)) {
            cell.setType(Material.AIR);
            cell.getRelative(BlockFace.DOWN).setType(Material.STONE);
        }
        var previous = bench.getState();
        bench.setType(Material.SMITHING_TABLE);
        var placement = new BlockPlaceEvent(bench, previous, bench.getRelative(BlockFace.DOWN),
                stack("saber_workbench", 1), owner, true, EquipmentSlot.HAND);
        placement.callEvent();
        check(!placement.isCancelled() && mando.forge().station(bench) && mando.forge().station(second),
                "one bench placement registers both cells");
        check(bench.getRelative(BlockFace.WEST).getType() != Material.SMITHING_TABLE, "facing sets the width axis");
        later(12, this::fit);
    }

    private void fit() throws Exception {
        check(targets("fit").size() == 1, "one idle Fit Hilt hologram");
        var idleScreens = screens();
        check(idleScreens.size() == 1 && idleScreens.getFirst().isVisibleByDefault(), "idle screen is public");
        check(FIT_SCREEN.equals(screenModel(idleScreens.getFirst())) && uniformScreenScale(idleScreens.getFirst()),
                "the idle panel uses the native fitting shape at uniform scale");
        hand("double_hilt", 2);
        click(owner, "fit", 0, true);
        var fittingScreens = screens();
        check(!idleScreens.getFirst().isValid() && fittingScreens.size() == 1
                        && owner.canSee(fittingScreens.getFirst()) && !visitor.canSee(fittingScreens.getFirst()),
                "fitting replaces the public screen with a private screen");
        check(count("double_hilt") == 1, "native left-click hologram deposits one hilt");
        check(owner.getOpenInventory().getTopInventory().getType() == InventoryType.CRAFTING,
                "fitting does not open an inventory window");
        check(model("double_hilt").getItemMeta().getCustomModelDataComponent().getFlags().isEmpty(),
                "fitted hilt begins with an empty socket");
        checkKyberColors("Fits blue, green, red kyber",
                Map.of("blue", 0x43baff, "green", 0x66eb62, "red", 0xff5555));
        visitor.getInventory().setItemInMainHand(stack("red_kyber", 1));
        block(visitor, second, Action.RIGHT_CLICK_BLOCK);
        check(count(visitor, "red_kyber") == 1, "another player cannot modify the draft");

        hand("purple_kyber", 1);
        block(owner, second, Action.RIGHT_CLICK_BLOCK);
        check(count("purple_kyber") == 1 && targets("design").isEmpty(), "incompatible crystal stays in hand");
        hand("blue_kyber", 2);
        block(owner, second, Action.LEFT_CLICK_BLOCK);
        var fitted = model("double_hilt").getItemMeta().getCustomModelDataComponent();
        check(count("blue_kyber") == 1 && fitted.getFlags().equals(List.of(true))
                && fitted.getColors().equals(List.of(Color.fromRGB(0x43baff))), "second block fits and tints kyber");
        check(targets("design").size() == 3 && targets("previous").isEmpty() && targets("next").size() == 1,
                "first page has three designs and only a forward control");
        check(targets("design").stream().allMatch(entity -> owner.canSee(entity) && !visitor.canSee(entity)),
                "designs and click targets are private");
        var browseScreens = screens();
        check(!fittingScreens.getFirst().isValid() && browseScreens.size() == 1
                        && browseScreens.getFirst().getTransformation().getScale().y
                           > fittingScreens.getFirst().getTransformation().getScale().y
                        && browseScreens.getFirst().getLocation().getZ() < labels().getFirst().getLocation().getZ(),
                "the browsing screen grows behind the private labels");
        check(DESIGN_SCREEN.equals(screenModel(browseScreens.getFirst())) && uniformScreenScale(browseScreens.getFirst()),
                "the browser uses its own panel shape at uniform scale");
        check(owner.getPersistentDataContainer().has(HELD), "both parts are in saved player escrow");
        alignedLabels();
        click(owner, "next", 0, false);
        check(targets("design").size() == 2 && targets("next").isEmpty() && targets("previous").size() == 1,
                "native right-click advances to the last page");
        click(owner, "previous", 0, true);
        check(targets("design").size() == 3, "native left-click returns to the first page");
        click(owner, "design", 1, true);
        check(count("cal_kestis_rebuild_lightsaber") == 0 && targets("confirm").size() == 1,
                "selecting previews and offers a separate confirmation");
        hand(null, 0);
        check(Arrays.stream(owner.getInventory().getStorageContents()).allMatch(item -> item == null || item.isEmpty()),
                "no extra materials are in the player's inventory before assembly");
        click(owner, "confirm", 0, true);
        check(count("cal_kestis_rebuild_lightsaber") == 1 && !owner.getPersistentDataContainer().has(HELD),
                "confirmation crafts one named saber using only the fitted hilt and kyber");

        restyle();
    }

    private void restyle() throws Exception {
        var inv = owner.getInventory();
        inv.clear();
        var saber = stack("cal_kestis_rebuild_lightsaber", 1);
        saber.addUnsafeEnchantment(Enchantment.SHARPNESS, 3);
        saber.editMeta(meta -> {
            meta.displayName(net.kyori.adventure.text.Component.text("My saber"));
            ((org.bukkit.inventory.meta.Damageable) meta).setDamage(71);
            ((org.bukkit.inventory.meta.Repairable) meta).setRepairCost(6);
        });
        inv.setItemInMainHand(saber);
        block(owner, bench, Action.LEFT_CLICK_BLOCK);
        hand("green_kyber", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        check(targets("design").size() == 1, "restyle filters within existing hilt type");
        click(owner, "design", 0, true);
        click(owner, "confirm", 0, true);
        check(count("blue_kyber") == 1 && count("pong_krell_green_lightsaber") == 1, "restyle returns original crystal");
        var result = Arrays.stream(inv.getStorageContents())
                .filter(item -> "pong_krell_green_lightsaber".equals(mando.items().identify(item))).findFirst().orElseThrow();
        check(result.getEnchantmentLevel(Enchantment.SHARPNESS) == 3
                && ((org.bukkit.inventory.meta.Damageable) result.getItemMeta()).getDamage() == 71
                && ((org.bukkit.inventory.meta.Repairable) result.getItemMeta()).getRepairCost() == 6
                && net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                        .serialize(result.effectiveName()).equals("My saber"), "restyle preserves name, wear, repairs and upgrades");

        inv.clear();
        hand("double_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        hand("blue_kyber", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        hand("red_kyber", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        check(count("blue_kyber") == 1 && count("red_kyber") == 0, "swapping kyber returns the previous crystal");
        hand("crossguard_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        check(count("double_hilt") == 1 && targets("design").size() == 1, "hilt swap returns the old hilt and refilters");
        hand(null, 0);
        click(owner, "remove_hilt", 0, true);
        check(count("crossguard_hilt") == 1 && targets("remove_crystal").size() == 1, "removing only the hilt leaves loose kyber");
        click(owner, "remove_crystal", 0, true);
        check(count("red_kyber") == 1 && !owner.getPersistentDataContainer().has(HELD), "loose kyber is individually removable");

        inv.clear();
        hand("single_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        checkKyberColors("Fits blue, green, yellow, purple, orange, red, white, black kyber",
                Map.of("blue", 0x43baff, "green", 0x66eb62, "yellow", 0xffde46, "purple", 0xc57cff,
                        "orange", 0xffa248, "red", 0xff5555, "white", 0xf2fbff, "black", 0x000000));
        hand("blue_kyber", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        click(owner, "return_all", 0, true);
        check(count("single_hilt") == 1 && count("blue_kyber") == 1, "Return All refunds both components");

        greenShoto();
        staffReturns();

        inv.clear();
        hand("double_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        for (int slot = 0; slot < 36; slot++) inv.setItem(slot, new ItemStack(Material.COBBLESTONE, 64));
        move(owner, bench.getLocation().add(10, 0, 2));
        later(14, this::away);
    }

    private void greenShoto() throws Exception {
        String id = "ahsoka_tano_green_shoto_lightsaber";
        String title = "Ahsoka Tano's Shoto Lightsaber (Green)";
        var fresh = stack(id, 1);
        check(greenName(fresh.effectiveName(), title), "the green Shoto has a green item name: " + fresh.effectiveName());
        var old = fresh.clone();
        old.addUnsafeEnchantment(Enchantment.SHARPNESS, 3);
        old.editMeta(meta -> meta.displayName(MiniMessage.miniMessage().deserialize("<white><bold:false>" + title)
                .decoration(TextDecoration.ITALIC, false)));
        check(mando.enchantments().maintain(old) && greenName(old.effectiveName(), title)
                && old.getEnchantmentLevel(Enchantment.SHARPNESS) == 3, "old default color corrects without losing upgrades");
        old.editMeta(meta -> meta.displayName(net.kyori.adventure.text.Component.text("A gift")));
        mando.enchantments().maintain(old);
        check("A gift".equals(PlainTextComponentSerializer.plainText().serialize(old.effectiveName())),
                "custom Shoto names are preserved");

        owner.getInventory().clear();
        hand("single_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        hand("green_kyber", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        check(labels().stream().map(TextDisplay::text).anyMatch(label -> greenName(label, title)),
                "the green Shoto preview label is green");
        click(owner, "design", 1, true);
        check(labels().stream().map(TextDisplay::text)
                .filter(label -> PlainTextComponentSerializer.plainText().serialize(label).startsWith("✓ "))
                .anyMatch(label -> greenName(label, title)), "selecting the green Shoto keeps its label green");
        click(owner, "return_all", 0, true);
    }

    private static boolean greenName(net.kyori.adventure.text.Component label, String title) {
        for (var part : label.iterable(ComponentIteratorType.DEPTH_FIRST)) {
            if (part instanceof TextComponent text && title.equals(text.content())
                    && NamedTextColor.GREEN.equals(text.color())) return true;
        }
        return false;
    }

    private void staffReturns() throws Exception {
        var inv = owner.getInventory();
        var data = owner.getPersistentDataContainer();
        inv.clear();
        hand("single_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        StaffInventory.capture(owner);
        inv.clear();
        owner.setGameMode(GameMode.CREATIVE);

        hand("double_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        hand("blue_kyber", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        check(data.has(HELD) && data.has(STAFF_HELD) && count("single_hilt") == 0,
                "staff can fit components while a Survival refund is pending");
        check(Arrays.stream(inv.getStorageContents()).allMatch(item -> item == null || item.isEmpty()),
                "staff inventory is empty before Return All");
        players.drainActionBars(owner);
        click(owner, "return_all", 0, true);
        check(count("double_hilt") == 1 && count("blue_kyber") == 1 && !data.has(STAFF_HELD),
                "native Return All gives both parts back to the empty Staff inventory");
        check(players.drainActionBars(owner).isEmpty(), "successful Staff return sends no inventory warning");

        inv.clear();
        hand("crossguard_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        StaffInventory.restore(owner);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        check(count("crossguard_hilt") == 0 && data.has(STAFF_HELD),
                "a Staff draft can never return into Survival inventory");
        hand("blue_kyber", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        check(count("single_hilt") == 1 && count("blue_kyber") == 1 && !data.has(HELD),
                "normal fitting releases Staff draft custody and recovers the earlier Survival hilt");
        StaffInventory.capture(owner);
        inv.clear();
        owner.setGameMode(GameMode.CREATIVE);
        hand("crossguard_hilt", 1);
        block(owner, bench, Action.RIGHT_CLICK_BLOCK);
        check(count("crossguard_hilt") == 1 && data.has(STAFF_HELD),
                "recovering a similar part and fitting it preserves both copies");
        inv.setHeldItemSlot(1);
        click(owner, "return_all", 0, true);
        check(count("crossguard_hilt") == 2 && !data.has(STAFF_HELD), "Staff escrow clears on return");
        StaffInventory.restore(owner);
        check(count("crossguard_hilt") == 0, "restoring Survival discards temporary Staff components");
    }

    private void move(Player player, Location location) throws Exception {
        var handle = handle(player);
        handle.getClass().getMethod("setPos", double.class, double.class, double.class)
                .invoke(handle, location.getX(), location.getY(), location.getZ());
    }

    private void away() throws Exception {
        check(targets("fit").size() == 1 && owner.getPersistentDataContainer().has(HELD),
                "walking away releases a full inventory's bench and keeps its pending refund");
        owner.getInventory().setItem(9, null);
        later(14, () -> {
            check(count("double_hilt") == 1 && !owner.getPersistentDataContainer().has(HELD),
                    "refund arrives once when inventory space opens");
            move(owner, bench.getLocation().add(1, 0, 2.6));
            owner.getInventory().clear();
            hand("single_hilt", 1);
            block(owner, second, Action.RIGHT_CLICK_BLOCK);
            Bukkit.getPluginManager().callEvent(new org.bukkit.event.player.PlayerQuitEvent(owner,
                    net.kyori.adventure.text.Component.empty()));
            check(count("single_hilt") == 1 && targets("fit").size() == 1,
                    "disconnect returns the draft and releases the bench");
            var breaking = new BlockBreakEvent(second, owner);
            breaking.callEvent();
            check(!breaking.isCancelled() && !breaking.isDropItems(), "one native break takes ownership of the drop");
            second.setType(Material.AIR);
            later(12, () -> {
                check(bench.getType().isAir() && second.getType().isAir(), "breaking the second half removes both cells");
                check(targets("fit").isEmpty(), "breaking clears holograms");
                check(screens().isEmpty(), "breaking removes the screen");
                var drops = workbenchDrops();
                check(drops.size() == 1 && drops.getFirst().getItemStack().getAmount() == 1, "two cells yield a single workbench item");
                finish(null);
            });
        });
    }

    private List<Item> workbenchDrops() {
        return bench.getWorld().getNearbyEntities(bench.getLocation(), 3, 3, 3, Item.class::isInstance)
                .stream().map(Item.class::cast)
                .filter(drop -> "saber_workbench".equals(mando.items().identify(drop.getItemStack()))).toList();
    }

    private void finish(Throwable failure) {
        if (failure == null) getLogger().info("SABER HOLOGRAM PAPER PASS " + checks + " checks");
        else getLogger().log(java.util.logging.Level.SEVERE, "SABER HOLOGRAM PAPER FAIL after " + checks + " checks", failure);
        try {
            if (players != null) players.close();
        } finally {
            Bukkit.shutdown();
        }
    }
}
