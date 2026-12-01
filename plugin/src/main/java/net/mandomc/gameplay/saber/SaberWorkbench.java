package net.mandomc.gameplay.saber;

import java.util.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.admin.StaffMode;
import net.mandomc.gameplay.clans.ClanService;
import net.mandomc.gameplay.enchantments.EnchantmentService;
import net.mandomc.gameplay.ilum.ParkourInventory;
import net.mandomc.gameplay.saber.SaberWorkbenchBlocks.Bench;
import net.mandomc.gameplay.saber.SaberWorkbenchDisplay.Action;
import net.mandomc.gameplay.tutorial.TutorialInventory;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

/** Owns each fitting session and its physical inputs. Holograms never hold or deliver actual items. */
public final class SaberWorkbench implements Listener, AutoCloseable {
    private static final int PAGE_SIZE = 3;
    private static final NamespacedKey HELD_INPUTS = new NamespacedKey("mandomc", "workbench_inputs");
    private static final NamespacedKey STAFF_INPUTS = new NamespacedKey("mandomc", "workbench_staff_inputs");
    private static final Map<String, Color> COLORS = Map.of(
            "blue_kyber", Color.fromRGB(0x43baff), "green_kyber", Color.fromRGB(0x66eb62),
            "yellow_kyber", Color.fromRGB(0xffde46), "purple_kyber", Color.fromRGB(0xc57cff),
            "orange_kyber", Color.fromRGB(0xffa248), "red_kyber", Color.fromRGB(0xff5555),
            "white_kyber", Color.fromRGB(0xf2fbff), "black_kyber", Color.fromRGB(0x45445a));

    private final MandoPlugin plugin;
    private final YamlConfiguration config;
    private final SaberDesigns designs;
    private final SaberWorkbenchBlocks blocks;
    private final BukkitTask task;
    private final Map<Block, Draft> drafts = new HashMap<>();
    private final Map<UUID, Draft> owners = new HashMap<>();
    private final Map<Block, SaberWorkbenchDisplay> displays = new HashMap<>();
    private final Map<UUID, SaberWorkbenchDisplay.Target> targets = new HashMap<>();
    private final Map<UUID, Integer> lastRightClick = new HashMap<>();

    private static final class Draft {
        final Player player;
        final Bench bench;
        final NamespacedKey inventoryKey;
        ItemStack hilt;
        ItemStack crystal;
        ItemStack saber;
        String selected;
        int page;
        List<String> missing = List.of();

        Draft(Player player, Bench bench, NamespacedKey inventoryKey) {
            this.player = player;
            this.bench = bench;
            this.inventoryKey = inventoryKey;
        }

        List<ItemStack> parts() {
            return java.util.stream.Stream.of(hilt, crystal, saber).filter(Objects::nonNull).toList();
        }
    }

    public SaberWorkbench(MandoPlugin plugin, YamlConfiguration config, SaberDesigns designs) {
        this.plugin = plugin;
        this.config = config;
        this.designs = designs;
        if (config.getInt("schema-version") != 1) {
            throw new IllegalArgumentException("saber-workbench.yml: schema-version 1 required");
        }
        blocks = new SaberWorkbenchBlocks(plugin);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::refresh, 1, 10);
    }

    private Component text(String key, String... replacements) {
        var tags = new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[replacements.length / 2];
        for (int index = 0; index < tags.length; index++) {
            tags[index] = Placeholder.unparsed(replacements[2 * index], replacements[2 * index + 1]);
        }
        return MiniMessage.miniMessage().deserialize(config.getString("text." + key, key), tags)
                .decoration(TextDecoration.ITALIC, false);
    }

    void notice(Player player, String key, String... replacements) {
        player.sendActionBar(text(key, replacements));
    }

    public boolean station(Block block) { return block != null && blocks.marked(block); }

    private static NamespacedKey inventoryKey(Player player) {
        if (TutorialInventory.active(player) || ParkourInventory.stored(player)) return null;
        if (StaffMode.active(player)) return player.getGameMode() == GameMode.CREATIVE ? STAFF_INPUTS : null;
        return switch (player.getGameMode()) {
            case SURVIVAL, ADVENTURE -> HELD_INPUTS;
            default -> null;
        };
    }

    private boolean allowed(Player player, Bench bench, NamespacedKey inventoryKey) {
        if (player.getWorld() != bench.anchor().getWorld() || player.isDead() || player.isInsideVehicle()
                || player.getEyeLocation().distanceSquared(bench.at(0, 1, 0)) > 36
                || plugin.combat().tagged(player) || plugin.sabers().busy(player) || inventoryKey == null) return false;
        if (STAFF_INPUTS.equals(inventoryKey)) return true;
        var clans = Bukkit.getServicesManager().load(ClanService.class);
        return List.of(bench.anchor(), bench.other()).stream().allMatch(block ->
                plugin.territories().interactions(block.getLocation())
                && (clans == null || clans.canEdit(player, block.getLocation())));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void use(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null) return;
        var action = event.getAction();
        if (action != org.bukkit.event.block.Action.LEFT_CLICK_BLOCK
                && action != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        var bench = blocks.resolve(event.getClickedBlock());
        if (bench == null) return;
        boolean right = action == org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK;
        var player = event.getPlayer();
        if (!right && !component(id(player.getInventory().getItemInMainHand()))) return;
        if (event.useInteractedBlock() == Event.Result.DENY) return;
        event.setCancelled(true);
        fit(player, bench);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interact(PlayerInteractEntityEvent event) { rightClick(event); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void interactAt(PlayerInteractAtEntityEvent event) { rightClick(event); }

    private void rightClick(PlayerInteractEntityEvent event) {
        var target = targets.get(event.getRightClicked().getUniqueId());
        if (target == null) return;
        if (!event.isCancelled() && event.getHand() == EquipmentSlot.HAND) {
            var player = event.getPlayer();
            int tick = Bukkit.getCurrentTick();
            if (!Objects.equals(lastRightClick.put(player.getUniqueId(), tick), tick)) activate(player, target);
        }
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void attack(EntityDamageByEntityEvent event) {
        var target = targets.get(event.getEntity().getUniqueId());
        if (target == null) return;
        if (!event.isCancelled() && event.getDamager() instanceof Player player) activate(player, target);
        event.setCancelled(true);
    }

    private void activate(Player player, SaberWorkbenchDisplay.Target target) {
        var bench = target.bench();
        var inventoryKey = inventoryKey(player);
        if (!bench.equals(blocks.resolve(bench.anchor())) || !allowed(player, bench, inventoryKey)) {
            notice(player, "unsafe");
            return;
        }
        var draft = drafts.get(bench.anchor());
        if (target.action() == Action.FIT) {
            fit(player, bench);
            return;
        }
        if (draft == null || !draft.player.equals(player)) return;
        if (!draft.inventoryKey.equals(inventoryKey)) {
            release(draft);
            return;
        }
        switch (target.action()) {
            case DESIGN -> select(draft, target.design());
            case PREVIOUS -> page(draft, -1);
            case NEXT -> page(draft, 1);
            case CONFIRM -> assemble(draft);
            case REMOVE_HILT, REMOVE_CRYSTAL, RETURN_ALL -> {
                if (!player.getInventory().getItemInMainHand().isEmpty()) notice(player, "empty-hand");
                else if (target.action() == Action.RETURN_ALL) release(draft);
                else remove(draft, target.action() == Action.REMOVE_HILT);
            }
            case FIT -> throw new IllegalStateException("Fit handled separately");
        }
    }

    private String id(ItemStack item) { return plugin.items().identify(item); }

    private boolean component(String id) {
        return id != null && (SaberDesigns.HILTS.contains(id) || designs.crystal(id) || designs.design(id) != null);
    }

    private void fit(Player player, Bench bench) {
        var inventoryKey = inventoryKey(player);
        if (!allowed(player, bench, inventoryKey)) {
            notice(player, "unsafe");
            return;
        }
        Draft draft = drafts.get(bench.anchor());
        if (draft != null && !draft.player.equals(player)) {
            notice(player, "occupied");
            return;
        }
        if (draft != null && !draft.inventoryKey.equals(inventoryKey)) {
            release(draft);
            draft = null;
        }
        var inventory = player.getInventory();
        var held = inventory.getItemInMainHand();
        String id = id(held);
        if (!component(id)) {
            if (!displays.containsKey(bench.anchor())) draw(bench);
            notice(player, draft == null ? "hold-hilt" : "hold-part");
            return;
        }
        if (draft == null) {
            var last = owners.get(player.getUniqueId());
            if (last != null) release(last);
            if (!recover(player, inventoryKey)) {
                notice(player, "waiting-parts");
                return;
            }
            draft = new Draft(player, bench, inventoryKey);
            held = inventory.getItemInMainHand();
        }

        ItemStack hilt = draft.hilt;
        ItemStack kyber = draft.crystal;
        ItemStack saber = draft.saber;
        var storage = inventory.getStorageContents();
        int hand = inventory.getHeldItemSlot();
        storage[hand] = remaining(held);
        var returning = new ArrayList<ItemStack>(2);
        if (designs.crystal(id)) {
            String fitted = hiltId(draft);
            if (fitted == null) {
                notice(player, "hold-hilt");
                return;
            }
            if (designs.choices(fitted, id).isEmpty()) {
                notice(player, "incompatible", "colors", colors(fitted));
                return;
            }
            if (kyber != null) returning.add(kyber);
            kyber = held.asOne();
        } else {
            if (hilt != null) returning.add(hilt);
            if (saber != null) returning.add(saber);
            hilt = SaberDesigns.HILTS.contains(id) ? held.asOne() : null;
            saber = hilt == null ? held.asOne() : null;
            String fitted = hilt == null ? designs.design(id).hilt() : id;
            if (kyber != null && designs.choices(fitted, id(kyber)).isEmpty()) {
                returning.add(kyber);
                kyber = null;
            }
        }
        if (returning.stream().anyMatch(item -> !store(storage, item))) {
            notice(player, "no-space");
            return;
        }
        inventory.setStorageContents(storage);
        draft.hilt = hilt;
        draft.crystal = kyber;
        draft.saber = saber;
        draft.selected = null;
        draft.page = 0;
        drafts.put(bench.anchor(), draft);
        owners.put(player.getUniqueId(), draft);
        save(player, draft.inventoryKey, draft.parts());
        draw(bench);
        player.playSound(player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, .55f, 1.3f);
    }

    private String hiltId(Draft draft) {
        return draft.saber == null ? id(draft.hilt) : designs.design(id(draft.saber)).hilt();
    }

    private String crystalId(Draft draft) {
        if (draft.crystal != null) return id(draft.crystal);
        return draft.saber == null ? null
                : EnchantmentService.fittedKyber(draft.saber, designs.design(id(draft.saber)).crystal());
    }

    private List<SaberDesigns.Design> choices(Draft draft) {
        return EnchantmentService.isStarterSaber(draft.saber) ? List.of()
                : designs.choices(hiltId(draft), crystalId(draft));
    }

    private void select(Draft draft, String design) {
        var options = choices(draft);
        if (options.stream().noneMatch(option -> option.id().equals(design))) return;
        draft.selected = design;
        draw(draft.bench);
        draft.player.playSound(draft.player, Sound.BLOCK_AMETHYST_BLOCK_CHIME, .4f, 1.6f);
    }

    private void page(Draft draft, int offset) {
        int next = draft.page + offset;
        if (next < 0 || next * PAGE_SIZE >= choices(draft).size()) return;
        draft.page = next;
        draft.selected = null;
        draw(draft.bench);
    }

    private boolean sameFit(Draft draft, SaberDesigns.Design design) {
        return draft.saber != null && design.id().equals(id(draft.saber))
                && design.crystal().equals(EnchantmentService.fittedKyber(draft.saber, design.crystal()));
    }

    private void assemble(Draft draft) {
        var design = choices(draft).stream().filter(option -> option.id().equals(draft.selected))
                .findFirst().orElse(null);
        if (design == null || sameFit(draft, design)) return;
        var inventory = draft.player.getInventory();
        var storage = inventory.getStorageContents();
        ItemStack target;
        if (draft.saber == null) {
            if (!missing(draft).isEmpty()) {
                notice(draft.player, "missing-parts", "parts", String.join(", ", missing(draft)));
                draw(draft.bench);
                return;
            }
            for (String part : designs.parts()) consume(storage, part);
            target = plugin.items().create(design.id());
        } else {
            String sourceId = id(draft.saber);
            String oldCrystal = EnchantmentService.fittedKyber(draft.saber, designs.design(sourceId).crystal());
            target = plugin.enchantments().restyleSaber(draft.saber, sourceId, design.id());
            String returned = !oldCrystal.equals(design.crystal()) ? oldCrystal : id(draft.crystal);
            if (returned != null && !store(storage, plugin.items().create(returned))) {
                notice(draft.player, "no-space");
                return;
            }
        }
        if (!store(storage, target)) {
            notice(draft.player, "no-space");
            return;
        }
        inventory.setStorageContents(storage);
        finish(draft, List.of());
        notice(draft.player, "assembled", "saber", plain(target.effectiveName()));
        draft.player.playSound(draft.player, Sound.BLOCK_SMITHING_TABLE_USE, .8f, 1);
    }

    private void remove(Draft draft, boolean removeHilt) {
        var part = removeHilt ? draft.saber == null ? draft.hilt : draft.saber : draft.crystal;
        if (part == null) return;
        var inventory = draft.player.getInventory();
        var storage = inventory.getStorageContents();
        if (!store(storage, part, inventory.getHeldItemSlot())) {
            notice(draft.player, "no-space");
            return;
        }
        inventory.setStorageContents(storage);
        if (removeHilt) {
            draft.hilt = null;
            draft.saber = null;
        } else draft.crystal = null;
        draft.selected = null;
        draft.page = 0;
        if (draft.parts().isEmpty()) finish(draft, List.of());
        else {
            save(draft.player, draft.inventoryKey, draft.parts());
            draw(draft.bench);
        }
    }

    private static ItemStack remaining(ItemStack item) {
        return item.getAmount() <= 1 ? null : item.asQuantity(item.getAmount() - 1);
    }

    private void consume(ItemStack[] storage, String id) {
        for (int slot = 0; slot < storage.length; slot++) {
            if (!id.equals(id(storage[slot]))) continue;
            storage[slot] = remaining(storage[slot]);
            return;
        }
        throw new IllegalStateException("Validated saber part disappeared");
    }

    private static boolean store(ItemStack[] storage, ItemStack item) {
        return store(storage, item, -1);
    }

    private static boolean store(ItemStack[] storage, ItemStack item, int avoid) {
        for (int slot = 0; slot < storage.length; slot++) {
            var stack = storage[slot];
            if (stack != null && stack.isSimilar(item) && stack.getAmount() < stack.getMaxStackSize()) {
                storage[slot] = stack.asQuantity(stack.getAmount() + 1);
                return true;
            }
        }
        for (int slot = 0; slot < storage.length; slot++) {
            if (slot != avoid && (storage[slot] == null || storage[slot].isEmpty())) {
                storage[slot] = item;
                return true;
            }
        }
        if (avoid < 0 || storage[avoid] != null && !storage[avoid].isEmpty()) return false;
        storage[avoid] = item;
        return true;
    }

    private List<String> missing(Draft draft) {
        if (draft.saber != null) return List.of();
        var storage = draft.player.getInventory().getStorageContents();
        return designs.parts().stream().filter(part -> Arrays.stream(storage).noneMatch(stack -> part.equals(id(stack))))
                .map(part -> plain(plugin.items().create(part).effectiveName())).toList();
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private String colors(String hilt) {
        return String.join(", ", designs.supportedCrystals(hilt).stream().map(id -> id.split("_", 2)[0]).toList());
    }

    private void draw(Bench bench) {
        hide(bench.anchor());
        if (!bench.equals(blocks.resolve(bench.anchor()))) return;
        var display = new SaberWorkbenchDisplay(plugin, bench, targets);
        displays.put(bench.anchor(), display);
        var draft = drafts.get(bench.anchor());
        if (draft == null) {
            display.prompt(null, text("fit-hilt"));
            display.fitHint(null, text("click-hilt"));
            return;
        }
        var player = draft.player;
        String hilt = hiltId(draft);
        String crystal = crystalId(draft);
        if (hilt == null) {
            display.prompt(player, text("fit-hilt"));
            if (draft.crystal != null) {
                display.looseCrystal(draft.crystal);
                display.action(player, Action.REMOVE_CRYSTAL, text("remove-kyber"));
            }
            display.action(player, Action.RETURN_ALL, text("return-all"));
            return;
        }
        var fitted = plugin.items().create(hilt);
        var tint = crystal == null ? null : COLORS.get(crystal);
        if (tint != null) fitted.editMeta(meta -> {
            var data = meta.getCustomModelDataComponent();
            data.setFlags(List.of(true));
            data.setColors(List.of(tint));
            meta.setCustomModelDataComponent(data);
        });
        display.hilt(fitted);
        var options = choices(draft);
        if (options.isEmpty()) {
            display.prompt(player, text(EnchantmentService.isStarterSaber(draft.saber) ? "training" : "fit-kyber"));
            display.fitHint(player, text("compatible-colors", "colors", colors(hilt)));
        } else {
            int start = draft.page * PAGE_SIZE;
            var page = options.subList(start, Math.min(start + PAGE_SIZE, options.size()));
            for (int index = 0; index < page.size(); index++) {
                var option = page.get(index);
                var preview = plugin.items().create(option.id());
                var variant = plugin.sabers().settings().variants().get(option.id());
                var name = option.id().equals(draft.selected)
                        ? text("selected", "saber", plain(preview.effectiveName())) : preview.effectiveName();
                display.option(player, index, page.size(), preview, variant, name, option.id());
            }
            if (draft.page > 0) display.action(player, Action.PREVIOUS, text("previous"));
            if (start + PAGE_SIZE < options.size()) {
                display.action(player, Action.NEXT, text("next"));
            }
            var chosen = options.stream().filter(option -> option.id().equals(draft.selected)).findFirst().orElse(null);
            if (chosen == null) display.prompt(player, text("choose"));
            else if (sameFit(draft, chosen)) display.prompt(player, text("already-fitted"));
            else {
                actualConfirm(display, draft);
            }
        }
        display.action(player, Action.REMOVE_HILT,
                text(draft.saber == null ? "remove-hilt" : "remove-saber"));
        if (draft.crystal != null) {
            display.action(player, Action.REMOVE_CRYSTAL, text("remove-kyber"));
        }
        display.action(player, Action.RETURN_ALL, text("return-all"));
    }

    private void actualConfirm(SaberWorkbenchDisplay display, Draft draft) {
        draft.missing = missing(draft);
        if (!draft.missing.isEmpty()) {
            display.assemblyHint(draft.player, text("missing-parts", "parts", String.join(", ", draft.missing)));
        }
        display.action(draft.player, Action.CONFIRM,
                text(draft.saber == null ? "assemble" : "apply"));
    }

    private void hide(Block anchor) {
        var current = displays.remove(anchor);
        if (current != null) current.close();
    }

    private void refresh() {
        for (var draft : List.copyOf(drafts.values())) {
            var inventoryKey = inventoryKey(draft.player);
            if (!draft.inventoryKey.equals(inventoryKey) || !draft.bench.equals(blocks.resolve(draft.bench.anchor()))
                    || !allowed(draft.player, draft.bench, inventoryKey)) {
                release(draft);
            } else if (draft.selected != null && !draft.missing.equals(missing(draft))) draw(draft.bench);
        }
        for (var anchor : List.copyOf(displays.keySet())) {
            if (!blocks.anchors().contains(anchor) || blocks.resolve(anchor) == null) hide(anchor);
        }
        for (var anchor : blocks.anchors()) {
            if (displays.containsKey(anchor)) continue;
            var bench = blocks.resolve(anchor);
            if (bench != null) draw(bench);
        }
        for (var player : Bukkit.getOnlinePlayers()) {
            var inventoryKey = inventoryKey(player);
            if (inventoryKey != null && !owners.containsKey(player.getUniqueId())) recover(player, inventoryKey);
        }
    }

    private void release(Draft draft) { finish(draft, draft.parts()); }

    private void finish(Draft draft, List<ItemStack> refund) {
        closeDraft(draft);
        save(draft.player, draft.inventoryKey, refund);
        if (!refund.isEmpty() && draft.inventoryKey.equals(inventoryKey(draft.player))
                && !recover(draft.player, draft.inventoryKey) && draft.player.isOnline()) {
            notice(draft.player, "waiting-parts");
        }
        draw(draft.bench);
    }

    private void closeDraft(Draft draft) {
        owners.remove(draft.player.getUniqueId(), draft);
        drafts.remove(draft.bench.anchor(), draft);
    }

    private static void save(Player player, NamespacedKey inventoryKey, List<ItemStack> items) {
        var data = player.getPersistentDataContainer();
        if (items.isEmpty()) data.remove(inventoryKey);
        else data.set(inventoryKey, PersistentDataType.BYTE_ARRAY,
                ItemStack.serializeItemsAsBytes(items.toArray(ItemStack[]::new)));
    }

    /** Retry returns only in the inventory that supplied the parts. */
    private boolean recover(Player player, NamespacedKey inventoryKey) {
        var data = player.getPersistentDataContainer();
        var saved = data.get(inventoryKey, PersistentDataType.BYTE_ARRAY);
        if (saved == null) return true;
        var storage = player.getInventory().getStorageContents();
        var items = ItemStack.deserializeItemsFromBytes(saved);
        List<ItemStack> waiting = new ArrayList<>();
        for (var item : items) {
            if (!store(storage, item)) waiting.add(item);
        }
        if (waiting.size() < items.length) {
            player.getInventory().setStorageContents(storage);
            save(player, inventoryKey, waiting);
        }
        return waiting.isEmpty();
    }

    private void leave(Player player) {
        lastRightClick.remove(player.getUniqueId());
        var draft = owners.get(player.getUniqueId());
        if (draft != null) release(draft);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void join(PlayerJoinEvent event) {
        var player = event.getPlayer();
        var inventoryKey = inventoryKey(player);
        if (inventoryKey != null) recover(player, inventoryKey);
    }

    @EventHandler
    public void quit(PlayerQuitEvent event) { leave(event.getPlayer()); }

    @EventHandler
    public void world(PlayerChangedWorldEvent event) { leave(event.getPlayer()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void death(PlayerDeathEvent event) {
        var draft = owners.get(event.getEntity().getUniqueId());
        if (draft == null) return;
        if (event.getKeepInventory() || !HELD_INPUTS.equals(draft.inventoryKey)
                || !draft.inventoryKey.equals(inventoryKey(draft.player))) release(draft);
        else {
            event.getDrops().addAll(draft.parts());
            closeDraft(draft);
            save(draft.player, draft.inventoryKey, List.of());
            draw(draft.bench);
        }
    }

    @Override public void close() {
        task.cancel();
        for (var draft : List.copyOf(drafts.values())) release(draft);
        for (var anchor : List.copyOf(displays.keySet())) hide(anchor);
        blocks.close();
        HandlerList.unregisterAll(this);
    }
}
