package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemModel;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.resources.ResourceLocation;
import io.papermc.paper.datacomponent.DataComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemCustomModelData;
import com.github.retrooper.packetevents.protocol.color.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.mandomc.gameplay.blasters.BlasterMotion;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/** Follow the vendor's actual skin. Frames exist only in the owner's outgoing inventory view. */
final class BlasterPoseView {
    private static final String PREFIX = "mandomc:blasters/";
    private static final String MOTION = PREFIX + "motion/";
    private static final Set<String> MODELS = Set.of("e11", "se14c", "a280", "ee3", "jawa_ionization",
            "westar35", "ib94", "galaar15", "relbyv10", "cycler", "amban");
    private static final Set<String> SUPPORT_GRIPS = Set.of("galaar15", "cycler", "a280", "jawa_ionization",
            "ee3", "relbyv10", "amban");
    private static final long UNAVAILABLE = -1, READY = -2;
    private final Map<UUID, Hand[]> hands = new ConcurrentHashMap<>();

    private record Hand(int slot, String gun, BlasterMotion motion, long supportSince) {
        boolean matches(int otherSlot, String otherGun) { return slot == otherSlot && gun.equals(otherGun); }
    }

    private static int target(String skin) {
        return skin.endsWith("_scope") ? BlasterMotion.AIM : skin.endsWith("_sprint") ? BlasterMotion.SPRINT : 0;
    }

    private static String base(String skin, int target) {
        return target == 0 ? skin : skin.substring(0, skin.lastIndexOf('_'));
    }

    void tick(Player player) {
        var inv = player.getInventory();
        var id = player.getUniqueId();
        Hand[] previous = hands.get(id);
        int main = inv.getHeldItemSlot();
        Hand mainHand = advance(player, main, previous == null ? null : previous[0]);
        Hand off = advance(player, 40, previous == null ? null : previous[1]);
        if (previous != null && java.util.Objects.equals(mainHand, previous[0])
                && java.util.Objects.equals(off, previous[1])) return;
        if (mainHand == null && off == null) hands.remove(id);
        else hands.put(id, new Hand[]{mainHand, off});
        // Restore a holstered slot even if it still contains another copy of the same gun.
        if (previous != null && previous[0] != null && previous[0].slot != main) {
            int oldSlot = previous[0].slot;
            send(player, oldSlot);
        }
        if (mainHand != null && (previous == null || !mainHand.equals(previous[0]))) send(player, main);
        if (off != null && (previous == null || !off.equals(previous[1]))) send(player, 40);
    }

    private static void send(Player player, int slot) {
        var item = player.getInventory().getItem(slot);
        if (item != null) NozzleView.held(player, slot, item);
    }

    private Hand advance(Player player, int slot, Hand previous) {
        var item = player.getInventory().getItem(slot);
        if (item == null || item.getType() != org.bukkit.Material.DIAMOND_HOE) return null;
        var model = item.getData(DataComponentTypes.ITEM_MODEL);
        if (model == null || !model.asString().startsWith(PREFIX)) return null;
        var skin = model.asString().substring(PREFIX.length());
        int target = target(skin);
        var gun = base(skin, target);
        if (!MODELS.contains(gun)) return null;
        var motion = previous != null && previous.matches(slot, gun) ? previous.motion : BlasterMotion.IDLE;
        long now = player.getWorld().getGameTime();
        return new Hand(slot, gun, motion.advance(target, now), supportSince(player, slot, gun, previous, now));
    }

    private static long supportSince(Player player, int slot, String gun, Hand previous, long now) {
        if (slot == 40 || !SUPPORT_GRIPS.contains(gun) || !player.getInventory().getItemInOffHand().getType().isAir()) {
            return UNAVAILABLE;
        }
        if (previous == null || !previous.matches(slot, gun) || previous.supportSince == UNAVAILABLE) return now;
        return previous.supportSince >= 0 && now - previous.supportSince < 8 ? previous.supportSince : READY;
    }

    void fired(Player player, boolean mainHand, org.bukkit.inventory.ItemStack item) {
        var model = item.getData(DataComponentTypes.ITEM_MODEL);
        if (model == null || !model.asString().startsWith(PREFIX)) return;
        String skin = model.asString().substring(PREFIX.length());
        String gun = base(skin, target(skin));
        if (!MODELS.contains(gun)) return;
        int index = mainHand ? 0 : 1;
        int slot = mainHand ? player.getInventory().getHeldItemSlot() : 40;
        var pair = hands.get(player.getUniqueId());
        var updated = pair == null ? new Hand[2] : pair.clone();
        var prior = updated[index];
        boolean same = prior != null && prior.matches(slot, gun);
        long now = player.getWorld().getGameTime();
        var motion = same ? prior.motion : BlasterMotion.IDLE.advance(target(skin), now);
        updated[index] = new Hand(slot, gun, motion.fire(now), supportSince(player, slot, gun, prior, now));
        hands.put(player.getUniqueId(), updated);
        send(player, slot);
    }

    ItemStack present(UUID id, int rawSlot, ItemStack stack) {
        if (id == null || rawSlot < 36 || rawSlot > 45) return stack;
        Hand[] pair = hands.get(id);
        if (pair == null) return stack;
        int slot = rawSlot == 45 ? 40 : rawSlot - 36;
        var hand = pair[slot == 40 ? 1 : 0];
        if (hand == null || hand.slot != slot) return stack;
        var model = stack.getComponent(ComponentTypes.ITEM_MODEL);
        if (model.isEmpty()) return stack;
        String key = model.get().getModelLocation().toString();
        if (!key.startsWith(PREFIX)) return stack;
        var skin = key.substring(PREFIX.length());
        int target = target(skin);
        if (!hand.gun.equals(base(skin, target))) return stack;
        boolean support = hand.supportSince != UNAVAILABLE && (hand.motion.target() == BlasterMotion.SPRINT
                || hand.motion.startQuarter() < 0 || hand.motion.velocityHalf() < 0);
        if (!support && !hand.motion.moving() && hand.motion.target() == target) return stack;
        var original = stack.getComponent(ComponentTypes.CUSTOM_MODEL_DATA_LISTS);
        var data = original.orElseGet(() -> new ItemCustomModelData(List.of(), List.of(), List.of(), List.of()));
        var colors = new ArrayList<Color>();
        colors.add(new Color(hand.motion.color()));
        if (support) {
            int armColor = hand.supportSince == READY ? hand.motion.color() : hand.motion.supportColor(hand.supportSince);
            colors.add(new Color(armColor));
        }
        colors.addAll(data.getColors());
        String view = (support ? "/support_" : "/") + (original.isPresent() ? "live" : "bare");
        var copy = model(stack, MOTION + skin + view);
        copy.setComponent(ComponentTypes.CUSTOM_MODEL_DATA_LISTS,
                new ItemCustomModelData(data.getFloats(), data.getFlags(), data.getStrings(), colors));
        return copy;
    }

    ItemStack restore(ItemStack stack) {
        var key = stack.getComponent(ComponentTypes.ITEM_MODEL).map(m -> m.getModelLocation().toString()).orElse("");
        if (!key.startsWith(MOTION)) return stack;
        int end = key.lastIndexOf('/');
        if (end < MOTION.length()) return stack;
        var copy = model(stack, PREFIX + key.substring(MOTION.length(), end));
        String view = key.substring(end + 1);
        if (view.equals("bare") || view.equals("support_bare")) copy.unsetComponent(ComponentTypes.CUSTOM_MODEL_DATA_LISTS);
        else if (view.equals("live") || view.equals("support_live")) copy.getComponent(ComponentTypes.CUSTOM_MODEL_DATA_LISTS).ifPresent(data -> {
            int count = view.equals("support_live") ? 2 : 1;
            if (data.getColors().size() >= count) copy.setComponent(ComponentTypes.CUSTOM_MODEL_DATA_LISTS,
                    new ItemCustomModelData(data.getFloats(), data.getFlags(), data.getStrings(),
                            data.getColors().subList(count, data.getColors().size())));
        });
        return copy;
    }

    private static ItemStack model(ItemStack stack, String key) {
        var copy = stack.copy();
        copy.setComponent(ComponentTypes.ITEM_MODEL, new ItemModel(new ResourceLocation(key)));
        return copy;
    }

    void forget(UUID player) { hands.remove(player); }
}
