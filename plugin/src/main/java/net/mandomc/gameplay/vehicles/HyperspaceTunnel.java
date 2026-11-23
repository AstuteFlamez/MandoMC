package net.mandomc.gameplay.vehicles;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.plugin.Plugin;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** A private camera-space starfield. Reusing a seed and clock carries the shot across the world change. */
final class HyperspaceTunnel implements AutoCloseable {
    private static final int COUNT = 72;
    private static final float DEPTH = 4.5f;
    private static final Display.Brightness FULL_BRIGHT = new Display.Brightness(15, 15);
    private static final Material[] COLORS = {Material.WHITE_CONCRETE, Material.LIGHT_BLUE_CONCRETE,
            Material.BLUE_ICE, Material.CYAN_CONCRETE};
    private final List<Display> entities = new ArrayList<>();
    private final List<Star> stars = new ArrayList<>();
    private final Quaternionf orientation;
    private final TextDisplay sky;

    private record Star(BlockDisplay entity, float x, float y, float offset, float rate, float width, float length) {}

    HyperspaceTunnel(Plugin plugin, Location eye, List<Player> viewers, long seed, int clock, double strength) {
        orientation = new Quaternionf().rotateY((float)Math.toRadians(-eye.getYaw()))
                .rotateX((float)Math.toRadians(eye.getPitch()));
        var world = eye.getWorld();
        var anchor = eye.clone();
        // The entity rotation stays neutral. All star geometry uses the camera frame exactly once.
        anchor.setYaw(0);
        anchor.setPitch(0);
        try {
            var back = eye.clone().add(eye.getDirection().multiply(DEPTH + .8));
            sky = world.spawn(back, TextDisplay.class, e -> {
                privateDisplay(e);
                e.text(Component.text("                "));
                e.setBillboard(Display.Billboard.CENTER);
                e.setDefaultBackground(false);
                e.setTransformationMatrix(new Matrix4f().translate(0,-12,0).scale(100));
                e.setBackgroundColor(Color.fromARGB(0, 4, 9, 27));
            });
            entities.add(sky);
            var random = new SplittableRandom(seed);
            for (int i = 0; i < COUNT; i++) {
                double angle = random.nextDouble(2 * Math.PI);
                double radius = .14 + 2.3 * Math.pow(random.nextDouble(), .8);
                var material = COLORS[i % COLORS.length];
                var star = world.spawn(anchor, BlockDisplay.class, e -> {
                    privateDisplay(e);
                    e.setBlock(material.createBlockData());
                });
                entities.add(star);
                stars.add(new Star(star, (float)(radius * Math.cos(angle)), (float)(radius * Math.sin(angle)),
                        (float)random.nextDouble(), (float)random.nextDouble(.010, .022),
                        (float)random.nextDouble(.009, .023), (float)random.nextDouble(.38, 1.18)));
            }
            frame(clock, strength, true);
            for (var viewer : viewers) for (var entity : entities) viewer.showEntity(plugin, entity);
        } catch (RuntimeException error) {
            close();
            throw error;
        }
    }

    private static void privateDisplay(Display e) {
        e.setVisibleByDefault(false);
        e.setPersistent(false);
        e.setGravity(false);
        e.setInvulnerable(true);
        e.setShadowRadius(0);
        e.setBrightness(FULL_BRIGHT);
        e.setViewRange(.65f);
    }

    void frame(int clock, double strength, boolean initial) {
        int alpha = (int)Math.round(255 * strength);
        sky.setBackgroundColor(Color.fromARGB(alpha, 4, 9, 27));
        for (var star : stars) {
            double travel = star.offset + star.rate * clock;
            double progress = travel - Math.floor(travel);
            float z = (float)((1 - progress) * DEPTH + .025);
            float width = Math.max(.0001f, star.width * (float)strength);
            float length = Math.max(.0001f, star.length * (float)(strength * (.45 + progress)));
            var transform = new Matrix4f().rotate(orientation)
                    .translate(star.x - width / 2, star.y - width / 2, z)
                    .scale(width, width, Math.min(length, DEPTH + .65f - z));
            // A recycled star reappears at the vanishing point without interpolating backwards.
            star.entity.setInterpolationDuration(initial || progress < 2 * star.rate ? 0 : 2);
            star.entity.setInterpolationDelay(0);
            star.entity.setTransformationMatrix(transform);
        }
    }

    boolean trackedBy(Player viewer) { return sky.isTrackedBy(viewer); }

    @Override public void close() {
        entities.forEach(Display::remove);
        entities.clear();
        stars.clear();
    }
}
