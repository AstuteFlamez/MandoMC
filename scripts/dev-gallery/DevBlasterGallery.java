package net.mandomc.dev;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import me.deecaad.weaponmechanics.WeaponMechanicsAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.items.ItemCatalog;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Installed separately on the loopback playtest server. All exhibits exist only while this plugin owns the chunks. */
public final class DevBlasterGallery extends JavaPlugin implements Listener {
    private static final NamespacedKey WORLD = NamespacedKey.minecraft("devworld");
    private static final List<String> TIERS = List.of("common", "uncommon", "rare", "epic", "legendary", "mythic");
    private static final List<NamedTextColor> COLORS = List.of(NamedTextColor.WHITE, NamedTextColor.GREEN,
            NamedTextColor.AQUA, NamedTextColor.LIGHT_PURPLE, NamedTextColor.GOLD, NamedTextColor.RED);
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final double SPACING = 3.2;
    private final List<Entity> displays = new ArrayList<>();
    private final Map<UUID, String> targets = new HashMap<>();
    private final HashSet<UUID> clicked = new HashSet<>();
    private int clickTick;
    private World world;
    private ItemCatalog catalog;

    private record Exhibit(String id, String name, int tier, ItemStack gun) { }

    @Override public void onEnable() {
        if (!List.of("127.0.0.1", "::1").contains(Bukkit.getIp())) {
            throw new IllegalStateException("The dev gallery requires a loopback server bind.");
        }
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskLater(this, this::install, 40);
    }

    @EventHandler public void loaded(WorldLoadEvent event) {
        if (event.getWorld().getKey().equals(WORLD)) Bukkit.getScheduler().runTask(this, this::install);
    }

    private void install() {
        var dev = Bukkit.getWorld(WORLD);
        if (world != null || dev == null) return;
        catalog = JavaPlugin.getPlugin(MandoPlugin.class).items();
        var exhibits = new ArrayList<Exhibit>();
        for (var id : catalog.ids("weapons")) {
            ItemStack gun = catalog.create(id);
            if (WeaponMechanicsAPI.getWeaponTitle(gun) == null) continue;
            var meta = gun.getItemMeta();
            var badge = PLAIN.serialize(meta.lore().getFirst());
            int tier = TIERS.stream().filter(t -> PLAIN.serialize(catalog.badges(t, "weapons")).equals(badge))
                    .mapToInt(TIERS::indexOf).findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown rarity on " + id));
            ammo(gun); // Validate the complete selection before adding its first exhibit.
            exhibits.add(new Exhibit(id, PLAIN.serialize(meta.hasDisplayName() ? meta.displayName() : meta.itemName()), tier, gun));
        }
        exhibits.sort(Comparator.comparingInt(Exhibit::tier).thenComparing(Exhibit::name));
        if (exhibits.isEmpty()) throw new IllegalStateException("No player blasters in the loaded catalog");
        var spawn = dev.getSpawnLocation();
        var first = new Location(dev, spawn.getBlockX() + 0.5 - (exhibits.size() - 1) * SPACING / 2,
                spawn.getBlockY(), spawn.getBlockZ() - 9.5);
        world = dev;
        try {
            for (int i = 0; i < exhibits.size(); i++) {
                var exhibit = exhibits.get(i);
                var at = first.clone().add(i * SPACING, 0, 0);
                dev.addPluginChunkTicket(at.getBlockX() >> 4, at.getBlockZ() >> 4, this);
                for (int y = 0; y < 4; y++) {
                    if (!at.clone().add(0, y, 0).getBlock().isEmpty()) {
                        throw new IllegalStateException("Gallery space obstructed at " + at);
                    }
                }
                if (i == 0 || exhibits.get(i - 1).tier() != exhibit.tier()) {
                    int end = i + 1;
                    while (end < exhibits.size() && exhibits.get(end).tier() == exhibit.tier()) end++;
                    String tier = TIERS.get(exhibit.tier());
                    label(at.clone().add((end - i - 1) * SPACING / 2, 3.05, 0),
                            Component.text(tier.substring(0, 1).toUpperCase() + tier.substring(1), COLORS.get(exhibit.tier()),
                                    TextDecoration.BOLD), 1.15f);
                }
                label(at.clone().add(0, 1.92, 0), Component.text(exhibit.name(), COLORS.get(exhibit.tier())), 0.84f);
                label(at.clone().add(0, 0.40, 0), Component.text("Right-click · gun + ammo", NamedTextColor.WHITE), 0.65f);
                var gun = dev.spawn(at.clone().add(0, 1.30, 0), ItemDisplay.class, entity -> {
                    prepare(entity, 1.6f);
                    entity.setItemStack(exhibit.gun());
                    entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                });
                displays.add(gun);
                var hit = dev.spawn(at.clone().add(0, 0.34, 0), Interaction.class, entity -> {
                    entity.setPersistent(false);
                    entity.setInteractionWidth(2.0f);
                    entity.setInteractionHeight(1.86f);
                    entity.setResponsive(true);
                });
                displays.add(hit);
                targets.put(hit.getUniqueId(), exhibit.id());
            }
            getLogger().info("Opened " + exhibits.size() + " blaster exhibits north of " + spawn);
        } catch (RuntimeException problem) {
            clear();
            throw problem;
        }
    }

    private void label(Location location, Component text, float scale) {
        displays.add(world.spawn(location, TextDisplay.class, entity -> {
            prepare(entity, scale);
            entity.text(text);
            entity.setLineWidth(260);
            entity.setBackgroundColor(Color.fromARGB(165, 20, 23, 29));
            entity.setShadowed(true);
        }));
    }

    private void prepare(Display entity, float scale) {
        entity.setPersistent(false);
        entity.setBillboard(Display.Billboard.VERTICAL);
        entity.setBrightness(new Display.Brightness(15, 15));
        var transform = entity.getTransformation();
        transform.getScale().set(scale);
        entity.setTransformation(transform);
    }

    private static ItemStack ammo(ItemStack gun) {
        var type = WeaponMechanicsAPI.getCurrentAmmo(gun);
        if (type == null) throw new IllegalStateException("No reload ammo on " + WeaponMechanicsAPI.getWeaponTitle(gun));
        var stack = WeaponMechanicsAPI.generateAmmo(type.getAmmoTitle(), false);
        stack.setAmount(stack.getMaxStackSize());
        return stack;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void interact(PlayerInteractEntityEvent event) { claim(event); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void interactAt(PlayerInteractAtEntityEvent event) { claim(event); }

    private void claim(PlayerInteractEntityEvent event) {
        String id = targets.get(event.getRightClicked().getUniqueId());
        if (id == null) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        var player = event.getPlayer();
        int tick = Bukkit.getCurrentTick();
        if (tick != clickTick) {
            clicked.clear();
            clickTick = tick;
        }
        if (!clicked.add(player.getUniqueId())) return;
        var inventory = player.getInventory();
        var storage = inventory.getStorageContents();
        var trial = Bukkit.createInventory(null, storage.length);
        trial.setContents(Arrays.stream(storage).map(s -> s == null ? null : s.clone()).toArray(ItemStack[]::new));
        var gun = catalog.create(id);
        if (!trial.addItem(gun, ammo(gun)).isEmpty()) {
            player.sendActionBar(Component.text("Make room for the gun and one stack of ammo.", NamedTextColor.YELLOW));
            return;
        }
        inventory.setStorageContents(trial.getContents());
        player.sendActionBar(Component.text("Claimed gun and ammo.", NamedTextColor.GREEN));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void unloading(WorldUnloadEvent event) { if (event.getWorld() == world) clear(); }
    @Override public void onDisable() { clear(); }

    private void clear() {
        displays.forEach(Entity::remove);
        displays.clear();
        targets.clear();
        clicked.clear();
        if (world != null) world.removePluginChunkTickets(this);
        world = null;
    }
}
