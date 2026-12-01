package net.mandomc.gameplay.saber;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.mandomc.bootstrap.MandoPlugin;
import net.mandomc.gameplay.saber.SaberWorkbenchBlocks.Bench;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Physical hilt and clickable world-space controls. Every entity is disposable. */
final class SaberWorkbenchDisplay implements AutoCloseable {
    enum Action { FIT, DESIGN, PREVIOUS, NEXT, CONFIRM, REMOVE_HILT, REMOVE_CRYSTAL, RETURN_ALL }

    record Target(Bench bench, Action action, String design) { }

    private final MandoPlugin plugin;
    private final Bench bench;
    private final Map<UUID, Target> targets;
    private final List<Entity> entities = new ArrayList<>();

    SaberWorkbenchDisplay(MandoPlugin plugin, Bench bench, Map<UUID, Target> targets) {
        this.plugin = plugin;
        this.bench = bench;
        this.targets = targets;
    }

    void prompt(Player owner, Component title) {
        var at = bench.at(0, 1.77, .03);
        label(owner, at, title, .92f);
        hit(owner, at.clone().add(0, -.14, 0), 1.05f, .31f, Action.FIT, null);
    }

    void notice(Player owner, Component message) {
        label(owner, bench.at(0, 1.51, .03), message, .72f);
    }

    void hilt(ItemStack item) {
        // Lay the 2D hilt on the two-block axis. The final block model can use the same center.
        float yaw = (float) Math.atan2(-bench.right().getModZ(), bench.right().getModX());
        var rotation = new Quaternionf().rotationY(yaw)
                .rotateX((float) Math.PI / 2).rotateZ((float) Math.PI / 2);
        var transform = new Transformation(new Vector3f(), rotation, new Vector3f(1.32f), new Quaternionf());
        item(null, bench.at(0, 1.09, 0), item, ItemDisplay.ItemDisplayTransform.NONE, transform);
    }

    void looseCrystal(ItemStack item) {
        var transform = new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(.35f), new Quaternionf());
        item(null, bench.at(.35, 1.19, 0), item, ItemDisplay.ItemDisplayTransform.GROUND, transform);
    }

    void option(Player owner, double x, ItemStack item, SaberVariant variant, Component title, String id) {
        float scale = (float) (.62 / (2 * variant.halfLength()));
        var rotation = new Quaternionf().rotationZ(-.39f);
        var offset = rotation.transform(variant.center().mul(-scale));
        var transform = new Transformation(offset, rotation, new Vector3f(scale), new Quaternionf());
        var at = bench.at(x, 2.79, .05);
        item(owner, at, item, ItemDisplay.ItemDisplayTransform.FIXED, transform);
        label(owner, bench.at(x, 2.39, .05), title, .62f);
        hit(owner, bench.at(x, 2.23, .05), .72f, .86f, Action.DESIGN, id);
    }

    void action(Player owner, double x, double y, double z, float width, Action action, Component title) {
        var at = bench.at(x, y, z);
        label(owner, at, title, .70f);
        hit(owner, at.clone().add(0, -.13, 0), width, .25f, action, null);
    }

    private void label(Player owner, Location at, Component title, float scale) {
        var display = at.getWorld().spawn(at, TextDisplay.class, entity -> {
            setup(entity, owner);
            entity.setBillboard(Display.Billboard.CENTER);
            entity.setLineWidth(130);
            entity.setShadowed(true);
            entity.setDefaultBackground(false);
            entity.setBackgroundColor(Color.fromARGB(130, 9, 21, 29));
            entity.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale),
                    new Quaternionf()));
            entity.text(title);
        });
        show(owner, display);
    }

    private void item(Player owner, Location at, ItemStack item, ItemDisplay.ItemDisplayTransform context,
                      Transformation transform) {
        var display = at.getWorld().spawn(at, ItemDisplay.class, entity -> {
            setup(entity, owner);
            entity.setBillboard(owner == null ? Display.Billboard.FIXED : Display.Billboard.VERTICAL);
            entity.setItemDisplayTransform(context);
            entity.setTransformation(transform);
            entity.setItemStack(item);
            if (owner != null) entity.setBrightness(new Display.Brightness(15, 15));
        });
        show(owner, display);
    }

    private void hit(Player owner, Location at, float width, float height, Action action, String design) {
        var target = at.getWorld().spawn(at, Interaction.class, entity -> {
            setup(entity, owner);
            entity.setInteractionWidth(width);
            entity.setInteractionHeight(height);
        });
        targets.put(target.getUniqueId(), new Target(bench, action, design));
        target.addScoreboardTag("mandomc_workbench_" + action.name().toLowerCase(java.util.Locale.ROOT));
        show(owner, target);
    }

    private static void setup(Entity entity, Player owner) {
        entity.setPersistent(false);
        entity.setGravity(false);
        if (!(entity instanceof Interaction)) entity.setInvulnerable(true);
        if (owner != null) entity.setVisibleByDefault(false);
        entity.addScoreboardTag("mandomc_saber_workbench");
    }

    private void show(Player owner, Entity entity) {
        entities.add(entity);
        if (owner != null) owner.showEntity(plugin, entity);
    }

    @Override public void close() {
        for (var entity : entities) {
            targets.remove(entity.getUniqueId());
            entity.remove();
        }
        entities.clear();
    }
}
