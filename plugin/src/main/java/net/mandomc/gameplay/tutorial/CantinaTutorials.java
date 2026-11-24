package net.mandomc.gameplay.tutorial;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.mandomc.gameplay.tutorial.TutorialProgress.Section;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One public sign per NPC group. The label and every member use the same registered command. */
public final class CantinaTutorials implements Listener, AutoCloseable {
    private record Icon(ItemStack item, ItemDisplay.ItemDisplayTransform context, float scale, float tilt) {}
    private record Station(List<String> members, double height, float width, Component label, double iconHeight, Icon icon) {}
    private final Map<Section, Station> stations = new EnumMap<>(Section.class);
    private final Map<String, Section> members = new HashMap<>();
    private final Map<UUID, Section> targets = new HashMap<>();
    private final List<Entity> signs = new ArrayList<>();
    private final PluginCommand command;

    CantinaTutorials(JavaPlugin plugin, ConfigurationSection config) {
        command = Objects.requireNonNull(plugin.getCommand("tutorial"));
        var mini = MiniMessage.miniMessage();
        var hint = mini.deserialize(Objects.requireNonNull(config.getString("station-hint")));
        for (Section section : Section.values()) {
            var settings = Objects.requireNonNull(config.getConfigurationSection("stations." + section.id()));
            var ids = settings.getStringList("members");
            if (ids.isEmpty()) throw new IllegalArgumentException("Missing tutorial NPCs for " + section);
            for (String id : ids) {
                if (members.putIfAbsent(id, section) != null) throw new IllegalArgumentException("Duplicate tutorial NPC " + id);
            }
            var label = mini.deserialize(Objects.requireNonNull(settings.getString("title")));
            if (settings.isString("subtitle"))
                label = label.append(Component.newline()).append(mini.deserialize(settings.getString("subtitle")));
            Icon icon = null;
            if (settings.isString("icon.model")) {
                var model = Objects.requireNonNull(NamespacedKey.fromString(settings.getString("icon.model")), "Invalid station model");
                var item = new ItemStack(Material.PAPER);
                item.editMeta(meta -> meta.setItemModel(model));
                icon = new Icon(item, ItemDisplay.ItemDisplayTransform.valueOf(settings.getString("icon.context", "GUI")),
                        (float) settings.getDouble("icon.scale", 1), (float) Math.toRadians(settings.getDouble("icon.tilt")));
            }
            stations.put(section, new Station(ids, settings.getDouble("height"), (float) settings.getDouble("width", 2),
                    label.append(Component.newline()).append(hint), settings.getDouble("icon.height", 1), icon));
        }
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    public void place(Map<String, Location> anchors) {
        clear();
        try {
            for (var entry : stations.entrySet()) {
                var station = entry.getValue();
                var points = station.members.stream().map(anchors::get).filter(Objects::nonNull).toList();
                if (points.isEmpty()) continue;
                var center = points.getFirst().clone();
                for (var point : points) {
                    if (point.getWorld() != center.getWorld()) throw new IllegalArgumentException("Tutorial NPC group spans worlds");
                }
                center.setX(points.stream().mapToDouble(Location::getX).average().orElseThrow());
                center.setZ(points.stream().mapToDouble(Location::getZ).average().orElseThrow());
                center.setY(points.stream().mapToDouble(Location::getY).max().orElseThrow() + station.height);
                signs.add(center.getWorld().spawn(center, TextDisplay.class, display -> {
                    display.text(station.label);
                    display.setBillboard(Display.Billboard.VERTICAL);
                    display.setAlignment(TextDisplay.TextAlignment.CENTER);
                    display.setLineWidth(210);
                    display.setDefaultBackground(false);
                    display.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                    display.setShadowed(true);
                    display.setBrightness(new Display.Brightness(15, 15));
                    display.setViewRange(.55f);
                    display.setPersistent(false);
                }));
                if (station.icon != null) {
                    var icon = station.icon;
                    signs.add(center.getWorld().spawn(center.clone().add(0, station.iconHeight, 0), ItemDisplay.class, display -> {
                        display.setItemStack(icon.item);
                        display.setItemDisplayTransform(icon.context);
                        display.setTransformation(new Transformation(new Vector3f(), new Quaternionf().rotateZ(icon.tilt),
                                new Vector3f(icon.scale), new Quaternionf()));
                        display.setBillboard(Display.Billboard.VERTICAL);
                        display.setBrightness(new Display.Brightness(15, 15));
                        display.setViewRange(.55f);
                        display.setPersistent(false);
                    }));
                }
                var hit = center.getWorld().spawn(center, Interaction.class, entity -> {
                    entity.setInteractionWidth(station.width);
                    entity.setInteractionHeight(station.icon == null ? .8f : (float) station.iconHeight + .55f);
                    entity.setResponsive(true);
                    entity.setPersistent(false);
                });
                signs.add(hit);
                targets.put(hit.getUniqueId(), entry.getKey());
            }
        } catch (RuntimeException error) {
            clear();
            throw error;
        }
    }

    public boolean useNpc(Player player, String id) {
        Section section = members.get(id);
        if (section == null) return false;
        join(player, section);
        return true;
    }
    private void join(Player player, Section section) {
        if (player.getGameMode() != GameMode.SPECTATOR && command.testPermission(player))
            command.execute(player, command.getName(), new String[]{section.id()});
    }
    private void click(Player player, Entity entity, Section section) {
        if (player.getWorld() == entity.getWorld() && player.getEyeLocation().distanceSquared(entity.getLocation()) <= 36)
            join(player, section);
    }
    @EventHandler public void interact(PlayerInteractEntityEvent event) {
        var entity = event.getRightClicked();
        var section = targets.get(entity.getUniqueId());
        if (section == null) return;
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) click(event.getPlayer(), entity, section);
    }
    @EventHandler public void attack(EntityDamageByEntityEvent event) {
        var section = targets.get(event.getEntity().getUniqueId());
        if (section == null) return;
        event.setCancelled(true);
        if (event.getDamager() instanceof Player player) click(player, event.getEntity(), section);
    }
    private void clear() {
        signs.forEach(Entity::remove);
        signs.clear();
        targets.clear();
    }
    @Override public void close() { clear(); HandlerList.unregisterAll(this); }
}
