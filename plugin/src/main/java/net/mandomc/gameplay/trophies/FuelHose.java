package net.mandomc.gameplay.trophies;

import java.util.UUID;
import net.mandomc.integrations.paper.NozzleView;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MainHand;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Temporary hose visuals share an origin so all joints interpolate on the same client tick. */
final class FuelHose {
    private static final int LINKS = 10;
    private static final float WIDTH_SCALE = .15f;
    private static final ItemStack SLEEVE = PlacementPreviews.visual(new NamespacedKey("mandomc", "fuel/hose_span"));
    private static final ItemStack NOZZLE = nozzle();

    private static ItemStack nozzle() {
        var item = PlacementPreviews.visual(new NamespacedKey("mandomc", "fuel/nozzle"));
        item.editMeta(meta -> meta.itemName(net.kyori.adventure.text.Component.text("Fuel Nozzle")));
        return item;
    }
    final Location anchor;
    final boolean port;
    final int slot;
    UUID vehicle;
    Location parked;
    int delivered;
    private final Location outlet;
    private final double reach;
    private final ItemDisplay[] line = new ItemDisplay[LINKS];
    private ItemDisplay attached;
    private Vector intakeDirection;
    private Location lastTip;
    private int rewindStep;
    private int handFrames;
    private int flowTicks;

    FuelHose(Player player, Location anchor, boolean port, double reach) {
        this.anchor = anchor;
        this.port = port;
        this.reach = reach;
        slot = player.getInventory().getHeldItemSlot();
        outlet = anchor.clone().add(0, .64, 0);
        outlet.setYaw(0);
        outlet.setPitch(0);
        for (int i = 0; i < line.length; i++) {
            line[i] = display(SLEEVE);
        }
        equipment(player, NOZZLE);
        drawHand(player, false);
    }

    private ItemDisplay display(ItemStack item) {
        return outlet.getWorld().spawn(outlet, ItemDisplay.class, d -> {
            d.setItemStack(item);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setPersistent(false);
            d.setGravity(false);
            d.setShadowRadius(0);
            d.setInterpolationDuration(2);
            d.setDisplayWidth((float) reach * 2 + 2);
            d.setDisplayHeight((float) reach * 2 + 2);
        });
    }

    private void equipment(Player p, ItemStack item) {
        NozzleView.held(p, slot, item);
        for (var viewer : p.getTrackedBy()) viewer.sendEquipmentChange(p, EquipmentSlot.HAND, item);
    }

    void restoreHand(Player p) {
        ItemStack stack = p.getInventory().getItem(slot);
        equipment(p, stack == null ? ItemStack.empty() : stack);
    }

    void drawHand(Player p, boolean refreshEquipment) {
        if (handFrames++ < 4 || refreshEquipment) equipment(p, NOZZLE);
        Location eye = p.getEyeLocation();
        double yaw = Math.toRadians(eye.getYaw());
        double side = p.getMainHand() == MainHand.RIGHT ? 1 : -1;
        var wrist = eye.clone().add(-Math.cos(yaw) * .36 * side, -.34, -Math.sin(yaw) * .36 * side);
        draw(wrist.add(eye.getDirection().multiply(.31)));
    }

    boolean flowDue() {
        flowTicks += 2;
        if (flowTicks < 20) return false;
        flowTicks = 0;
        return true;
    }

    void attach(Player p, UUID id, Location body) {
        vehicle = id;
        parked = body.clone();
        restoreHand(p);
        // Keep the coupling on the same side of the hull after the operator walks away.
        Vector outward = outlet.toVector().subtract(body.toVector()).setY(0);
        intakeDirection = outward.lengthSquared() > .001 ? outward.normalize() : new Vector(1, 0, 0);
        attached = display(NOZZLE);
    }

    Location drawAttached(Location body, int capacity) {
        boolean speeder = capacity <= 250;
        Location inlet = body.clone().add(0, speeder ? .78 : 1.05, 0)
                .add(intakeDirection.clone().multiply(speeder ? .40 : 1.25));
        // The model's silver spout meets the tank and its rear ferrule meets the hose.
        float scale = .63f;
        Location center = inlet.clone().add(intakeDirection.clone().multiply(scale * .5));
        var rotation = new Quaternionf().rotationY((float)Math.atan2(intakeDirection.getX(), intakeDirection.getZ()));
        Location tail = inlet.clone().add(intakeDirection.clone().multiply(scale));
        if (lastTip == null || lastTip.distanceSquared(tail) > .00001
                || attached.getTicksLived() < 4) {
            transform(attached, relative(center), rotation, new Vector3f(scale));
        }
        draw(tail);
        return inlet;
    }

    private Vector3f relative(Location point) {
        return new Vector3f((float)(point.getX() - outlet.getX()), (float)(point.getY() - outlet.getY()),
                (float)(point.getZ() - outlet.getZ()));
    }

    private void draw(Location tip) {
        if (lastTip != null && lastTip.distanceSquared(tip) < .00001) return;
        lastTip = tip.clone();
        Vector3f end = relative(tip);
        float horizontal = (float)Math.hypot(end.x, end.z);
        float sag = (float)Math.min(.95, horizontal * .38) * (float)Math.max(.12, 1 - end.length() / (reach + 1));
        Vector3f from = new Vector3f();
        for (int i = 0; i < line.length; i++) {
            float t = (i + 1f) / line.length;
            float arch = 4 * t * (1 - t);
            var to = new Vector3f(end).mul(t);
            // Leave the top swivel horizontally before the weight of the slack takes over.
            to.y += arch * (.26f * (1 - t) * (1 - t) - sag);
            if (i + 1 < line.length) keepAboveGround(to);
            var delta = new Vector3f(to).sub(from);
            float length = delta.length();
            var rotation = length < .0001f ? new Quaternionf()
                    : new Quaternionf().rotationTo(0, 0, 1, delta.x / length, delta.y / length, delta.z / length);
            transform(line[i], new Vector3f(from).lerp(to, .5f), rotation,
                    new Vector3f(WIDTH_SCALE, WIDTH_SCALE, length + Math.min(.012f, length * .1f)));
            from = to;
        }
    }

    private void keepAboveGround(Vector3f point) {
        var at = outlet.clone().add(point.x, point.y - .04, point.z);
        var block = at.getBlock();
        if (block.isPassable()) return;
        double localX = at.getX() - block.getX(), localZ = at.getZ() - block.getZ();
        for (var box : block.getCollisionShape().getBoundingBoxes()) {
            double top = block.getY() + box.getMaxY();
            if (localX >= box.getMinX() && localX <= box.getMaxX() && localZ >= box.getMinZ() && localZ <= box.getMaxZ()
                    && top - at.getY() < .65)
                point.y = Math.max(point.y, (float)(top + .036 - outlet.getY()));
        }
    }

    private void transform(ItemDisplay display, Vector3f position, Quaternionf rotation, Vector3f scale) {
        display.setInterpolationDelay(0);
        display.setTransformation(new Transformation(position, rotation, scale, new Quaternionf()));
    }

    void beginRewind() {
        if (attached == null) attached = display(NOZZLE);
        drawReturningNozzle();
    }

    private void drawReturningNozzle() {
        Vector3f tail = relative(lastTip);
        Vector3f direction = new Vector3f(tail);
        if (direction.lengthSquared() < .001f) direction.set(0, 1, 0);
        direction.normalize();
        float size = .63f * (1 - rewindStep / 7f);
        var center = new Vector3f(tail).fma(size * .5f, direction);
        var rotation = new Quaternionf().rotationTo(0, 0, -1, direction.x, direction.y, direction.z);
        transform(attached, center, rotation, new Vector3f(size));
    }

    boolean rewind() {
        if (lastTip == null || ++rewindStep > 5) return true;
        draw(lastTip.clone().add(outlet.toVector().subtract(lastTip.toVector()).multiply(1.0 / (6 - rewindStep))));
        drawReturningNozzle();
        return false;
    }

    void remove() {
        for (var d : line) d.remove();
        if (attached != null) attached.remove();
    }
}
