package net.mandomc.gameplay.trophies;

import java.util.UUID;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.kyori.adventure.text.Component;
import net.mandomc.integrations.paper.NozzleView;

/** All equipment is cosmetic. The server keeps the operator's actual stack in its original slot. */
final class FuelHose {
    final Location anchor;
    final boolean port;
    final int slot;
    UUID vehicle;
    Location parked;
    private final BlockDisplay[] line = new BlockDisplay[2];
    private final ItemStack nozzle = PlacementPreviews.visual(new NamespacedKey("mandomc", "fuel/nozzle"));
    private ItemDisplay attached;

    FuelHose(Player player, Location anchor, boolean port) {
        this.anchor = anchor;
        this.port = port;
        slot = player.getInventory().getHeldItemSlot();
        for (int i = 0; i < line.length; i++) {
            line[i] = anchor.getWorld().spawn(anchor, BlockDisplay.class, e -> {
                e.setBlock(Material.BLACK_CONCRETE.createBlockData());
                e.setPersistent(false); e.setTeleportDuration(2); e.setInterpolationDuration(2);
            });
        }
        draw(player, null);
    }
    void attach(Player player, UUID vehicle, Location location) {
        this.vehicle = vehicle;
        parked = location.clone();
        equipment(player, player.getInventory().getItemInMainHand());
        attached = location.getWorld().spawn(location.clone().add(0,.55,0), ItemDisplay.class, d -> {
            d.setPersistent(false); d.setItemStack(nozzle); d.setTeleportDuration(2);
        });
    }
    private void equipment(Player p, ItemStack item) {
        NozzleView.held(p, slot, item);
        for (var viewer : p.getTrackedBy()) viewer.sendEquipmentChange(p, EquipmentSlot.HAND, item);
    }
    void draw(Player p, Location tip) {
        if (tip == null) {
            equipment(p, nozzle);
            var ahead = p.getLocation().getDirection().setY(0);
            if (ahead.lengthSquared() < .001) ahead = new Vector(0,0,1);
            ahead.normalize();
            double side = p.getMainHand() == org.bukkit.inventory.MainHand.RIGHT ? 1 : -1;
            tip = p.getEyeLocation().add(-ahead.getZ() * .30 * side, -.41, ahead.getX() * .30 * side).add(ahead.multiply(.42));
        } else attached.teleport(tip);
        var mid = anchor.clone().add(tip.toVector().subtract(anchor.toVector()).multiply(.5));
        mid.setY(Math.min(tip.getY(), anchor.getY()) - .18);
        segment(line[0], anchor, mid);
        segment(line[1], mid, tip);
    }
    private static void segment(BlockDisplay display, Location from, Location to) {
        Vector3f delta = to.toVector().subtract(from.toVector()).toVector3f();
        float length = delta.length();
        if (length < .001f) return;
        var rotation = new Quaternionf().rotationTo(new Vector3f(0,0,1), delta.normalize());
        var offset = rotation.transform(new Vector3f(-.028f,-.028f,0));
        var location = from.clone(); location.setYaw(0); location.setPitch(0);
        display.teleport(location);
        display.setInterpolationDelay(0);
        display.setTransformation(new Transformation(offset, rotation, new Vector3f(.056f,.056f,length), new Quaternionf()));
    }
    void close(Player p) {
        for (var d : line) d.remove();
        if (attached != null) attached.remove();
        equipment(p, p.getInventory().getItem(slot) == null ? ItemStack.empty() : p.getInventory().getItem(slot));
        p.updateInventory();
        p.sendActionBar(Component.empty());
    }
}
