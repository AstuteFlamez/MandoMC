package net.mandomc.verification;

import com.ticxo.modelengine.api.ModelEngineAPI;
import com.ticxo.modelengine.api.model.render.DisplayRenderer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.mobs.TwilekPalette;
import net.mandomc.integrations.mobs.MythicMobAccess;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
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
    private final List<LivingEntity> guards = new ArrayList<>();
    private MythicMobAccess mythic;
    private NativeProbePlayers actors;
    private Player player;
    private Location at;
    private ArmorStand decor;
    private int checks;

    @FunctionalInterface
    private interface Step { void run() throws Exception; }

    @Override
    public void onEnable() {
        if (Bukkit.getPort() != 25597) throw new IllegalStateException("Disposable loopback fixture only");
        later(110, this::start);
    }

    private void later(long ticks, Step step) {
        Bukkit.getScheduler().runTaskLater(this, () -> {
            try {
                step.run();
            } catch (Throwable failure) {
                getLogger().log(java.util.logging.Level.SEVERE, "TWILEK PALETTES FAILED", failure);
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
        player = actors.create(at);
        player.setGameMode(GameMode.SURVIVAL);
        player.setGravity(false);
        if (Files.exists(SAVED)) {
            later(40, this::restored);
            return;
        }
        for (int i = 0; i < 24; i++) {
            var guard = mythic.spawn(TwilekPalette.MOB, at.clone().add(1 + i % 5, 0, 3 + i / 5), 1);
            guard.setAI(false);
            guard.setGravity(false);
            guards.add(guard);
        }
        decor = world.spawn(at.clone().add(-2, 0, 3), ArmorStand.class, stand -> stand.setGravity(false));
        var decoration = ModelEngineAPI.getOrCreateModeledEntity(decor);
        decoration.addModel(ModelEngineAPI.createActiveModel(TwilekPalette.MODEL), false);
        later(34, this::spawned);
    }

    private void spawned() throws Exception {
        var rolled = new HashSet<String>();
        var pool = TwilekPalette.AVAILABLE.stream().map(TwilekPalette::id).toList();
        for (var guard : guards) {
            String id = guard.getPersistentDataContainer().get(PALETTE, PersistentDataType.STRING);
            check(id != null && pool.contains(id), "Fresh guard chose an approved palette, got " + id);
            rolled.add(id);
            assertModel(guard, id);
        }
        check(rolled.size() > 1, "Independent guard spawns vary");
        check(!decor.getPersistentDataContainer().has(PALETTE), "Decorative Twi'lek is outside the random pool");
        assertModel(decor, null);

        player.getPersistentDataContainer().remove(KNOWN);
        check(Bukkit.dispatchCommand(player, "tg"), "Tactical Guide opens");
        click(10);
        later(2, () -> {
            int locked = slot(stack -> stack.getType() == Material.GRAY_DYE
                    && lore(stack).stream().anyMatch(line -> line.contains("Mesa Outliers")));
            click(locked);
            later(2, () -> {
                check(title().equals("All Mobs"), "Undiscovered guard does not open the gallery");
                Bukkit.getPluginManager().callEvent(new PlayerInteractEntityEvent(player, guards.getFirst()));
                Bukkit.dispatchCommand(player, "tg");
                click(10);
                later(2, () -> gallery(locked));
            });
        });
    }

    private void gallery(int slot) {
        var card = player.getOpenInventory().getTopInventory().getItem(slot);
        check(name(card).equals("Twi'lek Guard"), "Same Tactical Guide entry unlocks");
        check(lore(card).stream().anyMatch(line -> line.contains("A280")), "The card still shows its drops");
        check(lore(card).contains("Click to view 6 color variants"), "The guide labels the gallery action");
        click(slot);
        later(2, () -> {
            check(title().equals("Twi'lek Guard · Color Variants"), "Color gallery opens");
            check(player.getOpenInventory().getTopInventory().getSize() == 36, "Compact gallery size");
            for (int i = 0; i < TwilekPalette.AVAILABLE.size(); i++) {
                var palette = TwilekPalette.AVAILABLE.get(i);
                var portrait = player.getOpenInventory().getTopInventory().getItem(11 + i / 3 * 9 + i % 3 * 2);
                check(palette.portrait().equals(portrait.getItemMeta().getItemModel()), "Portrait for " + palette.id());
            }
            click(11);
            later(2, () -> {
                check(title().contains("Color Variants"), "Portraits cannot be taken");
                click(27);
                later(2, () -> {
                    check(title().equals("All Mobs"), "Back returns to the source list");
                    check(player.getPersistentDataContainer().get(KNOWN, PersistentDataType.LIST.strings())
                            .equals(List.of("twilek_guard")), "All six appearances use a single discovery");
                    retainedBiomeButton();
                });
            });
        });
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
        var savedGuard = guards.removeFirst();
        mythic.persist(savedGuard);
        savedGuard.setPersistent(true);
        for (var guard : guards) mythic.remove(guard);
        decor.remove();
        Files.writeString(SAVED, savedGuard.getUniqueId() + "\n"
                + savedGuard.getPersistentDataContainer().get(PALETTE, PersistentDataType.STRING) + "\n");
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
        finish("PASSED");
    }

    private void assertModel(LivingEntity entity, String palette) {
        var active = ModelEngineAPI.getModeledEntity(entity).getModel(TwilekPalette.MODEL).orElseThrow();
        var renderer = (DisplayRenderer) active.getModelRenderer();
        for (String part : List.of("head", "torso", "left_arm", "right_arm", "left_leg", "right_leg", "rifle")) {
            boolean recolored = palette != null && !part.endsWith("_leg") && !part.equals("rifle");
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

    private static String name(ItemStack stack) { return PLAIN.serialize(stack.getItemMeta().displayName()); }

    private static List<String> lore(ItemStack stack) {
        return stack.lore().stream().map(PLAIN::serialize).toList();
    }

    private void finish(String result) {
        actors.close();
        getLogger().info("TWILEK PALETTES " + result + " " + checks);
        Bukkit.shutdown();
    }
}
