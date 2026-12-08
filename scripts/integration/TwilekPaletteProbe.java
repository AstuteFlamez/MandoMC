package net.mandomc.verification;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.render.DisplayRenderer;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.mobs.TwilekPalette;
import net.mandomc.gameplay.tactical.TacticalGuide;
import net.mandomc.integrations.mobs.MythicMobAccess;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class TwilekPaletteProbe extends JavaPlugin {
    private static final NamespacedKey PALETTE = new NamespacedKey("mandomc", "twilek_palette");
    private static final NamespacedKey KNOWN = new NamespacedKey("mandomc", "tactical_discoveries_v1");
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final Path SAVED = Path.of(".twilek-palette-probe");
    private static final List<Integer> PALETTE_SLOTS = List.of(10, 12, 14, 16, 20, 22, 24);
    private final List<LivingEntity> guards = new ArrayList<>();
    private final List<LivingEntity> knownColors = new ArrayList<>();
    private final List<Component> announcements = new ArrayList<>();
    private MythicMobAccess mythic;
    private NativeProbePlayers actors;
    private Player player;
    private Player recipient;
    private TacticalGuide guide;
    private Location at;
    private ArmorStand decor;
    private int checks;

    @FunctionalInterface
    private interface Step { void run() throws Exception; }

    @Override
    public void onEnable() {
        int fixturePort = Integer.getInteger("mandomc.twilek.probe.port", 25597);
        if (!Bukkit.getIp().equals("127.0.0.1") || fixturePort == 25565 || Bukkit.getPort() != fixturePort) {
            throw new IllegalStateException("Disposable loopback fixture only");
        }
        later(110, this::start);
    }

    private void later(long ticks, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                step.run();
            } catch (Throwable failure) {
                getLogger().log(java.util.logging.Level.SEVERE, "TWILEK PALETTES FAILED", failure);
                guards.forEach(mythic::remove);
                if (decor != null) decor.remove();
                if (actors != null) actors.close();
                Bukkit.shutdown();
            }
        }, ticks);
    }

    private void check(boolean condition, String context) {
        if (!condition) throw new AssertionError(context);
        checks++;
    }

    private void start() throws Exception {
        mythic = new MythicMobAccess();
        var world = Objects.requireNonNull(Bukkit.getWorld(NamespacedKey.minecraft("tatooine_review")));
        at = new Location(world, 1300.5, 230, 1010.5);
        at.getChunk().addPluginChunkTicket(this);
        actors = new NativeProbePlayers("Twilek");
        if (Files.exists(SAVED)) {
            player = actors.create(at, UUID.fromString(Files.readAllLines(SAVED).get(2)));
            player.loadData();
            later(40, this::restored);
            return;
        }
        player = actors.create(at);
        player.setGameMode(GameMode.SURVIVAL);
        player.setGravity(false);
        guide = HandlerList.getRegisteredListeners(Objects.requireNonNull(Bukkit.getPluginManager().getPlugin("MandoMC")))
                .stream().map(registration -> registration.getListener())
                .filter(TacticalGuide.class::isInstance).map(TacticalGuide.class::cast).findFirst().orElseThrow();
        // Use real player data and game state while observing Adventure messages before network encoding.
        recipient = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("sendMessage") && args.length == 1
                            && args[0] instanceof Component component) {
                        announcements.add(component);
                        return null;
                    }
                    try {
                        return method.invoke(player, args);
                    } catch (InvocationTargetException failure) {
                        throw failure.getCause();
                    }
                });
        // Rehearsals may have been stopped before cleanup in this disposable test chunk.
        at.getWorld().getNearbyEntitiesByType(LivingEntity.class, at, 16).stream()
                .filter(entity -> TwilekPalette.MOB.equals(mythic.type(entity))).forEach(mythic::remove);
        for (int i = 0; i < 24; i++) {
            spawnGuard(at.clone().add(1 + i % 5, 0, 3 + i / 5));
        }
        for (int i = 0; i < TwilekPalette.AVAILABLE.size(); i++) {
            // Give the discovery checks one known guard of each color, regardless of the random sample.
            var guard = spawnGuard(at.clone().add(1 + i, 0, 2));
            guard.getPersistentDataContainer().set(PALETTE, PersistentDataType.STRING,
                    TwilekPalette.AVAILABLE.get(i).id());
            knownColors.add(guard);
        }
        decor = world.spawn(at.clone().add(-2, 0, 3), ArmorStand.class, stand -> stand.setGravity(false));
        var decoration = ModelEngineAPI.getOrCreateModeledEntity(decor);
        decoration.addModel(ModelEngineAPI.createActiveModel(TwilekPalette.MODEL), false);
        later(34, this::spawned);
    }

    private LivingEntity spawnGuard(Location location) {
        var guard = mythic.spawn(TwilekPalette.MOB, location, 1);
        guard.setAI(false);
        guard.setGravity(false);
        guards.add(guard);
        return guard;
    }

    private void spawned() throws Exception {
        var rolled = new HashSet<String>();
        var pool = TwilekPalette.AVAILABLE.stream().map(TwilekPalette::id).toList();
        for (var guard : guards) {
            String id = guard.getPersistentDataContainer().get(PALETTE, PersistentDataType.STRING);
            check(id != null && pool.contains(id), "Fresh guard chose an approved palette, got " + id);
            if (!knownColors.contains(guard)) rolled.add(id);
            assertModel(guard, id);
        }
        check(rolled.size() > 1, "Independent guard spawns vary");
        check(!decor.getPersistentDataContainer().has(PALETTE), "Decorative Twi'lek is outside the random pool");
        assertModel(decor, null);

        check(TwilekPalette.AVAILABLE.size() == 7, "Seven discoverable colors");
        check(TwilekPalette.ORIGINAL_MINT.portrait().equals(new NamespacedKey("mandomc", "tactical/twilek_guard")),
                "Mint reuses the original portrait");
        player.getPersistentDataContainer().set(KNOWN, PersistentDataType.LIST.strings(),
                List.of("twilek_guard", "tusken_melee"));
        check(Bukkit.dispatchCommand(player, "tg"), "Tactical Guide opens");
        click(10);
        later(2, this::openLockedGallery);
    }

    private void openLockedGallery() {
        int slot = slot(stack -> name(stack).equals("Twi'lek Guard [Locked]"));
        assertLocked(slot, 0);
        click(slot);
        later(2, () -> {
            assertGallery(0);
            click(PALETTE_SLOTS.getFirst());
            later(2, () -> {
                check(title().contains("Color Variants"), "Locked portraits cannot be taken");
                discoverColors();
                click(27);
                later(2, () -> openAlmostCompleteGallery(slot));
            });
        });
    }

    private void openAlmostCompleteGallery(int slot) {
        check(title().equals("All Mobs"), "Back returns to the source list");
        assertLocked(slot, 6);
        click(slot);
        later(2, () -> {
            assertGallery(6);
            encounterColor(6);
            var messages = guideMessages();
            check(messages.size() == 2 && PLAIN.serialize(messages.getLast()).endsWith("Discovered Twi'lek Guard"),
                    "Seventh color announces the main entry exactly once");
            assertFound(messages.getFirst(), 6);
            encounterColor(6);
            check(guideMessages().isEmpty(), "Repeated encounter announces nothing after completion");
            click(27);
            later(2, () -> openCompletedGallery(slot));
        });
    }

    private void openCompletedGallery(int slot) {
        assertUnlocked(slot);
        click(slot);
        later(2, () -> {
            assertGallery(7);
            click(27);
            later(2, this::retainedBiomeButton);
        });
    }

    private void discoverColors() throws Exception {
        guideMessages();
        var outsider = actors.create(at.clone().add(0, 0, -2));
        for (int i = 0; i < 6; i++) {
            encounterColor(i);
            var messages = guideMessages();
            var recorded = player.getPersistentDataContainer().get(KNOWN, PersistentDataType.LIST.strings());
            check(recorded.contains("twilek_guard/" + TwilekPalette.AVAILABLE.get(i).id()),
                    "Encounter registers its specific color");
            check(messages.size() == 1, "Only the encountered color announces before completion: "
                    + messages.stream().map(PLAIN::serialize).toList());
            assertFound(messages.getFirst(), i);
        }
        encounterColor(0);
        check(guideMessages().isEmpty(), "Repeated color does not announce or count again");
        check(!outsider.getPersistentDataContainer().has(KNOWN), "Discoveries are per player");
        Bukkit.getPluginManager().callEvent(new PlayerInteractEntityEvent(outsider, knownColors.getFirst()));
        check(List.of("twilek_guard/original_mint").equals(
                outsider.getPersistentDataContainer().get(KNOWN, PersistentDataType.LIST.strings())),
                "Ordinary right-click registers the encountered guard color");
        var recorded = player.getPersistentDataContainer().get(KNOWN, PersistentDataType.LIST.strings());
        check(recorded.size() == 8 && recorded.contains("tusken_melee"), "Six distinct colors preserve other discoveries");
    }

    private void encounterColor(int index) {
        guide.encounter(recipient, knownColors.get(index));
    }

    private List<Component> guideMessages() {
        var messages = List.copyOf(announcements);
        announcements.clear();
        return messages;
    }

    private void assertFound(Component message, int index) {
        var palette = TwilekPalette.AVAILABLE.get(index);
        var portrait = player.getOpenInventory().getTopInventory().getItem(PALETTE_SLOTS.get(index));
        String phrase = "Found " + name(portrait) + " Twilek Guard";
        if (palette == TwilekPalette.ORIGINAL_MINT) {
            check(phrase.equals("Found Mint Twilek Guard"), "Mint uses its short display name");
        }
        var expected = Component.text(phrase, TextColor.color(palette.rgb()));
        check(message.contains(expected, (actual, target) -> Objects.equals(actual.color(), target.color())
                && PLAIN.serialize(actual).equals(PLAIN.serialize(target))), "Found message uses the exact palette color");
    }

    private void assertLocked(int slot, int count) {
        var card = player.getOpenInventory().getTopInventory().getItem(slot);
        check(card.getType() == Material.GRAY_DYE && name(card).equals("Twi'lek Guard [Locked]"),
                "Main entry stays locked at " + count);
        check(lore(card).contains(count + "/7 colors discovered"), "Locked card shows current progress");
        check(lore(card).stream().noneMatch(line -> line.contains("A280")), "Locked card conceals its drops");
        check(lore(player.getOpenInventory().getTopInventory().getItem(49)).getFirst().startsWith("Discovered 1/"),
                "Locked Twi'lek is excluded from aggregate progress despite legacy discovery");
    }

    private void assertUnlocked(int slot) {
        var card = player.getOpenInventory().getTopInventory().getItem(slot);
        check(name(card).equals("Twi'lek Guard"), "Seventh color unlocks the main entry");
        check(lore(card).contains("7/7 colors discovered"), "Unlocked card shows complete progress");
        check(lore(card).stream().anyMatch(line -> line.contains("A280")), "Unlock reveals the original drop lore");
        check(lore(player.getOpenInventory().getTopInventory().getItem(49)).getFirst().startsWith("Discovered 2/"),
                "Completed Twi'lek contributes one entry to aggregate progress");
    }

    private void assertGallery(int count) {
        check(title().equals("Twi'lek Guard · Color Variants"), "Gallery opens even while the main entry is locked");
        check(player.getOpenInventory().getTopInventory().getSize() == 36, "Compact gallery size");
        for (int i = 0; i < TwilekPalette.AVAILABLE.size(); i++) {
            var palette = TwilekPalette.AVAILABLE.get(i);
            var portrait = player.getOpenInventory().getTopInventory().getItem(PALETTE_SLOTS.get(i));
            check(i < count ? palette.portrait().equals(portrait.getItemMeta().getItemModel())
                    : portrait.getType() == Material.GRAY_DYE && portrait.getItemMeta().getItemModel() == null,
                    "Correct discovery state for " + palette.id());
        }
        check(lore(player.getOpenInventory().getTopInventory().getItem(31)).contains(count + "/7 colors discovered"),
                "Gallery shows current progress");
    }

    private void retainedBiomeButton() {
        click(45);
        later(2, () -> {
            click(11);
            later(2, () -> {
                check(title().equals("Tatooine · Tactical Guide"), "Existing planet route is available");
                check(player.getOpenInventory().getTopInventory().getItem(28).getType() == Material.GRASS_BLOCK,
                        "Existing Biomes button keeps its icon");
                click(28);
                later(2, () -> {
                    check(title().equals("Tatooine · Biomes"), "Existing Biomes route opens");
                    check(lore(player.getOpenInventory().getTopInventory().getItem(10)).stream()
                            .anyMatch(line -> line.contains(" out of ") && line.endsWith(" Mobs")),
                            "Existing biome tooltip keeps its progress text");
                    prepareRestart();
                });
            });
        });
    }

    private void prepareRestart() throws Exception {
        var savedGuard = knownColors.getFirst();
        guards.remove(savedGuard);
        mythic.persist(savedGuard);
        savedGuard.setPersistent(true);
        for (var guard : guards) mythic.remove(guard);
        decor.remove();
        Files.writeString(SAVED, savedGuard.getUniqueId() + "\n"
                + savedGuard.getPersistentDataContainer().get(PALETTE, PersistentDataType.STRING) + "\n"
                + player.getUniqueId() + "\n");
        player.saveData();
        at.getWorld().save();
        finish("PREPARED");
    }

    private void restored() throws Exception {
        var saved = Files.readAllLines(SAVED);
        var entity = (LivingEntity) Bukkit.getEntity(UUID.fromString(saved.getFirst()));
        check(entity != null && mythic.type(entity).equals(TwilekPalette.MOB), "Saved Mythic guard returned");
        check(saved.get(1).equals(entity.getPersistentDataContainer().get(PALETTE, PersistentDataType.STRING)),
                "Palette is stable across a full Paper restart");
        assertModel(entity, saved.get(1));
        mythic.remove(entity);
        check(Bukkit.dispatchCommand(player, "tg"), "Tactical Guide reopens after restart");
        click(10);
        later(2, () -> {
            var slot = slot(stack -> name(stack).equals("Twi'lek Guard"));
            assertUnlocked(slot);
            click(slot);
            later(2, () -> {
                assertGallery(7);
                finish("PASSED");
            });
        });
    }

    private void assertModel(LivingEntity entity, String palette) {
        var active = ModelEngineAPI.getModeledEntity(entity).getModel(TwilekPalette.MODEL).orElseThrow();
        var renderer = (DisplayRenderer) active.getModelRenderer();
        for (String part : List.of("head", "torso", "left_arm", "right_arm", "left_leg", "right_leg", "rifle")) {
            boolean recolored = palette != null && !palette.equals(TwilekPalette.ORIGINAL_MINT.id())
                    && !part.endsWith("_leg") && !part.equals("rifle");
            var expected = NamespacedKey.fromString(recolored
                    ? "mandomc:mob_variants/twilek_guard/" + palette + "/" + part
                    : "modelengine:twilek_guard/" + part);
            var bone = active.getBone(part).orElseThrow();
            check(expected.equals(bone.getModel().getItemMeta().getItemModel()), "Bone " + part + " expected " + expected);
            var display = renderer.getRendered().get(part);
            if (display == null) display = renderer.getSpawnQueue().get(part);
            check(display != null && !display.getModel().isEmpty() && display.getModel().values().stream().allMatch(data ->
                    expected.equals(data.getModel().get().getItemMeta().getItemModel())), "Renderer " + part);
        }
    }

    private void click(int slot) {
        var event = new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER, slot,
                ClickType.LEFT, InventoryAction.PICKUP_ALL);
        Bukkit.getPluginManager().callEvent(event);
        check(event.isCancelled(), "Menu locks slot " + slot);
    }

    private int slot(java.util.function.Predicate<ItemStack> filter) {
        var stacks = player.getOpenInventory().getTopInventory().getContents();
        for (int i = 0; i < stacks.length; i++) {
            if (stacks[i] != null && filter.test(stacks[i])) return i;
        }
        throw new AssertionError("Expected guide card is missing");
    }

    private String title() { return PLAIN.serialize(player.getOpenInventory().title()); }

    private static String name(ItemStack stack) {
        var meta = stack.getItemMeta();
        return meta != null && meta.hasDisplayName() ? PLAIN.serialize(meta.displayName()) : "";
    }

    private static List<String> lore(ItemStack stack) {
        return stack.lore().stream().map(PLAIN::serialize).toList();
    }

    private void finish(String result) {
        actors.close();
        getLogger().info("TWILEK PALETTES " + result + " " + checks);
        Bukkit.shutdown();
    }
}
