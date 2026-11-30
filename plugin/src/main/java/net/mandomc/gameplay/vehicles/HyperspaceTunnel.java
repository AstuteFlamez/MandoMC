package net.mandomc.gameplay.vehicles;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.key.Key;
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

/** Crew-only space scenery. The client animates the streak layers between sparse keyframes. */
final class HyperspaceTunnel implements AutoCloseable {
    private static final Key FONT = Key.key("mandomc:flight");
    private static final Display.Brightness FULL_BRIGHT = new Display.Brightness(15, 15);
    private static final int LAYERS = 3, STEP = 4, PERIOD = 48;
    private static final int PLANET_KEYFRAME_TICKS = 16;
    private static final float FACE_WIDTH = 128 * .025f;
    private static final float WIPE_HALF_WIDTH = 12f;
    private static final int[] PLANET_GLYPHS = {0, 1, 0, 1, 2, 2};
    private static final int[] PLANET_LIGHT = {234, 176, 157, 199, 255, 132};
    private final List<Display> entities = new ArrayList<>();
    private final List<BlockDisplay> backing = new ArrayList<>();
    private final TextDisplay[] sky = new TextDisplay[6];
    private final TextDisplay[] planet = new TextDisplay[6];
    private final TextDisplay[] trails = new TextDisplay[LAYERS];
    private final Plugin plugin;
    private final List<Player> viewers;
    private final Location anchor;
    private BlockDisplay wipe;
    private int skyShade = -1;
    private final boolean arriving;

    HyperspaceTunnel(Plugin plugin, Location anchor, List<Player> viewers, String planetId, boolean arriving,
                     int clock, double skyOpacity, double warp) {
        this.plugin = plugin;
        this.viewers = viewers;
        this.anchor = anchor.clone();
        this.arriving = arriving;

        try {
            var center = arriving ? anchor.clone().add(anchor.getDirection().multiply(13)).subtract(0,12,0) : anchor;
            if (arriving) backArrivalSky(plugin, viewers, center);
            for (int i = 0; i < sky.length; i++) {
                sky[i] = panel(plugin, viewers, center, String.valueOf((char)(0xe020+i)));
                sky[i].setRotation(anchor.getYaw() + 180 + (i < 4 ? -90*i : 0), i == 4 ? 90 : i == 5 ? -90 : 0);
                place(sky[i], arriving && i == 5 ? 38 : 44, 0, 27.9, 0);
            }
            for (int i = 0; i < trails.length; i++) trails[i] = panel(plugin, viewers, anchor.clone().add(0,2,0), wide(0xe004+i));
            if (arriving) {
                int glyph = planetId.equals("tatooine") ? 0xe030 : 0xe033;
                var centerPlanet = anchor.clone().add(0, 2, 0);
                for (int i = 0; i < planet.length; i++) {
                    int light = PLANET_LIGHT[i];
                    var face = String.valueOf((char)(glyph + PLANET_GLYPHS[i]));
                    planet[i] = panel(plugin, viewers, centerPlanet, face);
                    planet[i].text(Component.text(face).font(FONT)
                            .color(net.kyori.adventure.text.format.TextColor.color(light, light, light)));
                }
            }
            frame(clock, skyOpacity, warp, 0, 0, true);
        } catch (RuntimeException failure) {
            close();
            throw failure;
        }
    }

    private static String wide(int glyph) {
        return "" + (char)glyph + '\ue00f' + (char)(glyph + 16);
    }

    private void backArrivalSky(Plugin plugin, List<Player> viewers, Location center) {
        // Text glyphs share a translucent render pass. Give them an opaque surface to blend against.
        // The lower face sits above the sand and below the ship throughout its original descent.
        int radius = 46, bottom = -39, top = 46, width = 2*radius, height = top-bottom;
        int[][] walls = {
            {-radius,bottom,radius, width,height,1}, {-radius,bottom,-radius-1, width,height,1},
            {radius,bottom,-radius, 1,height,width}, {-radius-1,bottom,-radius, 1,height,width},
            {-radius,top,-radius, width,1,width}, {-radius,bottom-1,-radius, width,1,width}
        };
        for (var wall : walls) {
            var block = center.getWorld().spawn(center, BlockDisplay.class, e -> {
                e.setBlock(Material.BLACK_CONCRETE.createBlockData());
                e.setPersistent(false);
                e.setVisibleByDefault(false);
                e.setGravity(false);
                e.setBrightness(new Display.Brightness(0,0));
                e.setViewRange(2);
                e.setTransformationMatrix(new Matrix4f().translate(wall[0],wall[1],wall[2])
                        .scale(wall[3],wall[4],wall[5]));
            });
            backing.add(block);
            for (var viewer : viewers) viewer.showEntity(plugin, block);
        }
    }

    private TextDisplay panel(Plugin plugin, List<Player> viewers, Location at, String glyph) {
        // Text faces the viewer. Offset its render matrix, keeping the tracked entity in the crew's chunk.
        var e = anchor.getWorld().spawn(at, TextDisplay.class, display -> {
            display.setRotation(anchor.getYaw()+180, 0);
            display.setPersistent(false);
            display.setVisibleByDefault(false);
            display.setInvulnerable(true);
            display.setGravity(false);
            display.setShadowed(false);
            display.setBrightness(FULL_BRIGHT);
            display.setDefaultBackground(false);
            display.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            display.setBillboard(Display.Billboard.FIXED);
            display.setLineWidth(4096);
            display.setViewRange(2);
            display.setTextOpacity((byte)0);
            display.text(Component.text(glyph).font(FONT));
        });
        entities.add(e);
        for (var viewer : viewers) viewer.showEntity(plugin, e);
        return e;
    }

    // Fixed billboard local +Z faces the reader. Turn the panel towards the stern of the ship.
    private static void place(TextDisplay e, double z, double y, double scale, int duration) {
        e.setInterpolationDuration(duration);
        e.setInterpolationDelay(0);
        e.setTransformationMatrix(new Matrix4f().translate(0, (float)(y - scale * .075), (float)-z)
                .scale((float)scale));
    }

    private static void opacity(TextDisplay e, double alpha) {
        byte value = (byte)Math.round(255 * Math.clamp(alpha, 0, 1));
        if (e.getTextOpacity() != value) e.setTextOpacity(value);
    }

    private void placePlanet(double z, double y, double scale, int duration) {
        // Scale the box before orienting the panels, so adjacent faces share the same edges.
        float size = (float)scale * .78f;
        var box = new Matrix4f().translate(0, (float)y, (float)-z - size * FACE_WIDTH * .26f)
                .rotateY((float)Math.toRadians(-27)).rotateX((float)Math.toRadians(17))
                .scale(size, size * .90f, size * .70f);
        for (int i = 0; i < planet.length; i++) {
            var face = new Matrix4f(box);
            if (i < 4) face.rotateY(i * (float)(Math.PI / 2));
            else face.rotateX(i == 4 ? -(float)(Math.PI / 2) : (float)(Math.PI / 2));
            // Center the full-width bitmap glyph in the panel's local text coordinates.
            face.translate(-.0125f, -.05f, FACE_WIDTH / 2);
            planet[i].setInterpolationDuration(duration);
            planet[i].setInterpolationDelay(0);
            planet[i].setTransformationMatrix(face);
        }
    }

    void frame(int clock, double skyOpacity, double warp, int approachTick, double planetAlpha, boolean initial) {
        // The three perspective layers wrap at zero opacity.
        int shade = (int)Math.round(12*warp);
        for (int i = 0; i < sky.length; i++) {
            opacity(sky[i], skyOpacity);
            if (skyShade != shade) {
                int v = 255 - 13*shade;
                sky[i].text(Component.text(String.valueOf((char)(0xe020+i))).font(FONT)
                        .color(net.kyori.adventure.text.format.TextColor.color(v,v,Math.min(255,v+shade))));
            }
        }
        skyShade = shade;
        for (int i = 0; i < LAYERS; i++) {
            int phase = Math.floorMod(clock + i * PERIOD / LAYERS, PERIOD);
            double t = phase / (double)PERIOD;
            double edge = FlightPath.ease(Math.min(t, 1-t) * 7);
            double alpha = warp * edge;
            opacity(trails[i], alpha);
            // Vanilla interpolates opacity as a signed byte. Sample fades directly to avoid
            // wrapping through transparent/opaque when alpha crosses 127/128.
            if (!initial && alpha == 0) continue;
            boolean keyframe = !initial && alpha == 1;
            if (!keyframe || phase % STEP == 0) {
                double next = Math.min(1, (phase + (keyframe ? STEP : 0)) / (double)PERIOD);
                // A constant forward speed projects as 1/depth on the image plane.
                double scale = 16 / (1 - .80 * next);
                place(trails[i], 28 + i*.12, 1, scale, keyframe ? STEP : 0);
            }
        }
        if (!arriving) return;
        for (var face : planet) opacity(face, planetAlpha);
        int start = FlightPath.PLANET_FADE_IN;
        int end = FlightPath.PLANET_PASS;
        // Opacity and matrix share a client interpolation clock. Keep a fixed pose during
        // the fade-in, then let the camera close on the full-sized cuboid during the pass.
        if (initial) {
            placePlanet(32, 1, 1.8, 0);
        } else if (approachTick == end) {
            for (var face : planet) face.setInterpolationDuration(0);
        } else if (approachTick >= start && approachTick < end && (approachTick - start) % PLANET_KEYFRAME_TICKS == 0) {
            // Sample the authored curve at the next endpoint. Let the client finish each
            // blend one tick before retargeting so it cannot rewind an unfinished blend.
            int span = Math.min(PLANET_KEYFRAME_TICKS, end - approachTick);
            double progress = FlightPath.ramp(approachTick + span, 0, FlightPath.APPROACH);
            placePlanet(32 - 4 * progress, 1 - 32 * progress, 1.8 + 24 * progress * progress,
                    Math.max(1, span - 1));
        }
    }

    boolean trackedBy(Player viewer) { return sky[0].isTrackedBy(viewer); }

    void wipeFrame(Location camera, int tick) {
        // By the crossing, every seat shares the aft camera. Align the pane with that view.
        var pose = camera.clone();
        pose.setYaw(camera.getYaw() + 180);
        pose.setPitch(-camera.getPitch());
        var transform = new Matrix4f().translate((float)FlightPath.wipeLeft(tick) * WIPE_HALF_WIDTH, -6, -2)
                .scale(2 * WIPE_HALF_WIDTH, 12, .01f);
        if (wipe == null) {
            wipe = pose.getWorld().spawn(pose, BlockDisplay.class, display -> {
                display.setBlock(Material.BLACK_CONCRETE.createBlockData());
                display.setPersistent(false);
                display.setVisibleByDefault(false);
                display.setGravity(false);
                display.setBrightness(new Display.Brightness(0, 0));
                display.setViewRange(2);
                display.setTeleportDuration(FlightPath.CAMERA_BLEND);
                display.setInterpolationDuration(1);
                display.setTransformationMatrix(transform);
            });
            for (var viewer : viewers) viewer.showEntity(plugin, wipe);
            return;
        }
        if (!wipe.teleport(pose)) throw new IllegalStateException("Hyperspace wipe movement cancelled");
        wipe.setInterpolationDelay(0);
        wipe.setTransformationMatrix(transform);
    }

    void endWipe() {
        if (wipe == null) return;
        wipe.remove();
        wipe = null;
    }

    void uncoverTerrain() {
        backing.forEach(Display::remove);
        backing.clear();
        entities.forEach(Display::remove);
        entities.clear();
    }

    @Override public void close() {
        uncoverTerrain();
        endWipe();
    }
}
