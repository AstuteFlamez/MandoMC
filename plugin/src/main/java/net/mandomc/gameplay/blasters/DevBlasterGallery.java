package net.mandomc.gameplay.blasters;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.items.ItemCatalog;
import net.mandomc.integrations.weapons.WeaponMechanicsItems;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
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

/** Temporary catalog displays and claims for the loopback playtest server. */
public final class DevBlasterGallery implements Listener {
    private static final NamespacedKey WORLD = NamespacedKey.minecraft("devworld");
    private static final List<String> TIERS = List.of("common", "uncommon", "rare", "epic", "legendary", "mythic");
    private static final List<NamedTextColor> COLORS = List.of(NamedTextColor.WHITE, NamedTextColor.GREEN,
            NamedTextColor.AQUA, NamedTextColor.LIGHT_PURPLE, NamedTextColor.GOLD, NamedTextColor.RED);
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final double SPACING = 3.2;
    private final JavaPlugin plugin;
    private final ItemCatalog catalog;
    private final List<Entity> displays = new ArrayList<>();
    private final Map<UUID, String> targets = new HashMap<>();
    private final Set<Chunk> tickets = new HashSet<>();
    private final Set<UUID> clicked = new HashSet<>();
    private int clickTick;
    private World world;

    private record Exhibit(String id, String name, int tier, ItemStack gun) { }

    public static DevBlasterGallery start(JavaPlugin plugin, ItemCatalog catalog) {
        if (!plugin.getConfig().getBoolean("dev-blaster-gallery.enabled")) return null;
        String address = plugin.getServer().getIp();
        if (!"127.0.0.1".equals(address) && !"::1".equals(address)) {
            plugin.getLogger().warning("Dev blaster gallery requires a loopback server bind.");
            return null;
        }
        var manager = plugin.getServer().getPluginManager();
        if (manager.getPlugin("DevBlasterGallery") != null) {
            plugin.getLogger().warning("Move the standalone DevBlasterGallery JAR out of plugins and restart to use the built-in gallery.");
            return null;
        }
        var gallery = new DevBlasterGallery(plugin, catalog);
        manager.registerEvents(gallery, plugin);
        plugin.getServer().getScheduler().runTaskLater(plugin, gallery::install, 40);
        return gallery;
    }

    private DevBlasterGallery(JavaPlugin plugin, ItemCatalog catalog) {
        this.plugin = plugin;
        this.catalog = catalog;
    }

    @EventHandler
    public void loaded(WorldLoadEvent event) {
        if (event.getWorld().getKey().equals(WORLD)) {
            plugin.getServer().getScheduler().runTask(plugin, this::install);
        }
    }

    private void install() {
        var dev = plugin.getServer().getWorld(WORLD);
        if (world != null || dev == null) return;
        try {
            open(dev);
        } catch (RuntimeException problem) {
            close();
            plugin.getLogger().log(Level.WARNING, "Could not open the dev blaster gallery.", problem);
        }
    }

    private void open(World dev) {
        var exhibits = new ArrayList<Exhibit>();
        for (var id : catalog.ids("weapons")) {
            if (!catalog.external(id)) continue;
            ItemStack gun = catalog.create(id);
            if (!WeaponMechanicsItems.isWeapon(gun)) continue;
            var meta = gun.getItemMeta();
            int tier = TIERS.indexOf(catalog.rarity(id));
            if (tier < 0) throw new IllegalArgumentException("Unknown rarity on " + id);
            var name = meta.hasDisplayName() ? meta.displayName() : meta.itemName();
            exhibits.add(new Exhibit(id, PLAIN.serialize(name), tier, gun));
        }
        exhibits.sort(Comparator.comparingInt(Exhibit::tier).thenComparing(Exhibit::name));
        if (exhibits.isEmpty()) throw new IllegalStateException("No player blasters in the loaded catalog");
        var spawn = dev.getSpawnLocation();
        var first = new Location(dev, spawn.getBlockX() + 0.5 - (exhibits.size() - 1) * SPACING / 2,
                spawn.getBlockY(), spawn.getBlockZ() - 9.5);
        world = dev;
        for (int i = 0; i < exhibits.size(); i++) {
            var exhibit = exhibits.get(i);
            var at = first.clone().add(i * SPACING, 0, 0);
            var chunk = at.getChunk();
            if (chunk.addPluginChunkTicket(plugin)) tickets.add(chunk);
            for (int y = 0; y < 4; y++) {
                if (!at.clone().add(0, y, 0).getBlock().isEmpty()) {
                    throw new IllegalStateException("Gallery space obstructed at " + at);
                }
            }
            if (i == 0 || exhibits.get(i - 1).tier() != exhibit.tier()) {
                int end = i + 1;
                while (end < exhibits.size() && exhibits.get(end).tier() == exhibit.tier()) end++;
                String tier = TIERS.get(exhibit.tier());
                var heading = Component.text(tier.substring(0, 1).toUpperCase(java.util.Locale.ROOT)
                        + tier.substring(1), COLORS.get(exhibit.tier()), TextDecoration.BOLD);
                label(at.clone().add((end - i - 1) * SPACING / 2, 3.05, 0), heading, 1.15f);
            }
            label(at.clone().add(0, 1.92, 0), Component.text(exhibit.name(), COLORS.get(exhibit.tier())), 0.84f);
            label(at.clone().add(0, 0.40, 0), Component.text("Right-click · claim blaster", NamedTextColor.WHITE), 0.65f);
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
        plugin.getLogger().info("Opened " + exhibits.size() + " blaster exhibits north of " + spawn);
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
        var gun = catalog.create(id);
        gun.setAmount(1);
        if (!inventory.addItem(gun).isEmpty()) {
            player.sendActionBar(Component.text("Make room for the blaster.", NamedTextColor.YELLOW));
            return;
        }
        player.sendActionBar(Component.text("Claimed blaster.", NamedTextColor.GREEN));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void unloading(WorldUnloadEvent event) { if (event.getWorld() == world) close(); }

    public void close() {
        displays.forEach(Entity::remove);
        displays.clear();
        targets.clear();
        clicked.clear();
        tickets.forEach(chunk -> chunk.removePluginChunkTicket(plugin));
        tickets.clear();
        world = null;
    }
}
