package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.protocol.attribute.AttributeOperation;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemTooltipDisplay;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.nbt.NBTCompound;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.mandomc.gameplay.items.ItemTooltip;
import net.mandomc.gameplay.saber.SaberSettings;
import net.mandomc.gameplay.trophies.RhydoniumBarrel;
import net.mandomc.integrations.weapons.WeaponTooltipStats;

/** Reads packet components only. Menu rendering runs on the connection thread. */
final class InventoryItemTooltips {
    record Layout(String identity, ItemTooltip.View view, boolean hideAttributes) {
        ItemStack apply(ItemStack original, boolean full) {
            List<Component> lines = full ? view.full() : view.summary();
            var stack = original.copy();
            stack.setComponent(ComponentTypes.LORE, new com.github.retrooper.packetevents.protocol.component.builtin.item.ItemLore(lines));
            if (hideAttributes) {
                var hidden = new HashSet<>(stack.getComponent(ComponentTypes.TOOLTIP_DISPLAY)
                        .map(ItemTooltipDisplay::getHiddenComponents).orElse(Set.of()));
                hidden.add(ComponentTypes.ATTRIBUTE_MODIFIERS);
                stack.setComponent(ComponentTypes.TOOLTIP_DISPLAY, new ItemTooltipDisplay(false, hidden));
            }
            return stack;
        }
    }

    private final ItemTooltip style;
    private final WeaponTooltipStats weapons;
    private final SaberSettings sabers;
    private final Map<String, Integer> seats;
    private final List<Component> blasterControls;
    private final List<Component> reloadControl;
    private final List<Component> speederControls;
    private final List<Component> flightControls;
    private final List<Component> selectFire;
    private final Map<String, List<Component>> stationControls;

    InventoryItemTooltips(ItemTooltip style, WeaponTooltipStats weapons, SaberSettings sabers, Map<String, Integer> seats) {
        this.style = style;
        this.weapons = weapons;
        this.sabers = sabers;
        this.seats = Map.copyOf(seats);
        blasterControls = style.actions("blaster");
        reloadControl = style.actions("reload");
        speederControls = style.actions("speeder");
        flightControls = style.actions("aircraft");
        selectFire = style.actions("select-fire");
        stationControls = Map.of("rhydonium_drill", style.actions("drill"), "rhydonium_pump", style.actions("pump"));
    }

    Layout describe(ItemStack stack, String id, NBTCompound tags, Component badge, List<Component> original,
                    boolean personal) {
        String weapon = tags == null ? null : tags.getStringTagValueOrNull("weaponmechanics:weapon-title");
        String model = stack.getComponent(ComponentTypes.ITEM_MODEL).map(m -> m.getModelLocation().toString()).orElse("");
        boolean blaster = weapon != null && model.startsWith("mandomc:blasters/");
        String kind = id == null ? "" : id;
        if (kind.isEmpty() && model.startsWith("mandomc:legacy/rhydonium_barrel")) kind = RhydoniumBarrel.ITEM;
        if (kind.isEmpty() && !model.startsWith("mandomc:") && !blaster && !original.isEmpty()
                && (tags == null || tags.getTagNames().stream().noneMatch(key -> key.startsWith("mandomc:")))
                && original.stream().noneMatch(c -> c.insertion() != null && c.insertion().startsWith("mandomc:"))) return null;

        var facts = new ArrayList<Component>();
        var controls = new ArrayList<Component>();
        boolean hideAttributes = false;
        if (blaster) {
            var profile = weapons.get(weapon);
            if (profile == null) return null; // Loaded weapon settings may still be starting.
            if (profile.authoredStats().isEmpty()) facts.add(style.stat("Base Damage", ItemTooltip.number(profile.damage()) + " HP"));
            else profile.authoredStats().forEach(line -> facts.add(style.weaponDetailRow(line)));
            if (profile.reloadTicks() > 0) facts.add(style.stat("Reload Time", ItemTooltip.number(profile.reloadTicks() / 20.0) + " s"));
            if (!profile.ammo().isEmpty()) facts.add(style.stat("Ammo", String.join(" / ", profile.ammo())));
            controls.addAll(blasterControls);
            if (profile.reloadTicks() > 0) controls.addAll(reloadControl);
            profile.authoredActions().forEach(line -> controls.add(style.weaponDetailRow(line)));
            if (profile.selectFire()) controls.addAll(selectFire);
        } else {
            hideAttributes = attributes(stack, facts);
            if (sabers.variants().containsKey(kind)) {
                facts.add(style.stat("Throw Range", ItemTooltip.number(sabers.range()) + " blocks"));
                facts.add(style.stat("Throw Cooldown", ItemTooltip.number(sabers.cooldown() / 20.0) + " s"));
            }
            stack.getComponent(ComponentTypes.FOOD).ifPresent(food ->
                    facts.add(style.stat("Nutrition", food.getNutrition() + " hunger")));
            if (seats.containsKey(kind)) {
                facts.add(style.stat("Seats", Integer.toString(seats.get(kind))));
                controls.addAll(kind.equals("speederbike") ? speederControls : flightControls);
            }
            if (RhydoniumBarrel.ITEM.equals(kind) && tags != null) {
                Number units = tags.getNumberTagValueOrNull("mandomc:current_fuel");
                if (units != null) facts.add(style.stat("Fuel", units + " / " + RhydoniumBarrel.CAPACITY));
            }
            if (kind.equals("rhydonium_drill")) {
                int level = tags == null ? 1 : tags.getNumberTagValueOrDefault("mandomc:drill_level", 1).intValue();
                facts.add(style.stat("Level", Integer.toString(level)));
            }
            controls.addAll(stationControls.getOrDefault(kind, List.of()));
        }
        if (kind.isEmpty() && !blaster && original.isEmpty() && facts.isEmpty()) return null;
        var layout = style.render(badge, original, facts, controls, blaster, personal, blaster ? weapon : kind);
        String identity = blaster ? "wm:" + weapon : kind.isEmpty() ? stack.getType().getName() + "/" + model : kind;
        return new Layout(identity, layout, hideAttributes);
    }

    /** Convert standard equipment modifiers as a group. Leave bespoke modifier displays to the client. */
    private boolean attributes(ItemStack stack, List<Component> facts) {
        if (stack.getComponent(ComponentTypes.TOOLTIP_DISPLAY)
                .filter(d -> d.getHiddenComponents().contains(ComponentTypes.ATTRIBUTE_MODIFIERS)).isPresent()) return false;
        var attributes = stack.getComponent(ComponentTypes.ATTRIBUTE_MODIFIERS);
        if (attributes.isEmpty()) return false;
        var lines = new ArrayList<Component>();
        for (var entry : attributes.get().getModifiers()) {
            var modifier = entry.getModifier();
            var key = modifier.getNameKey();
            if (key == null || modifier.getOperation() != AttributeOperation.ADDITION) return false;
            String name = key.toString();
            String attribute = entry.getAttribute().getName().getKey();
            double value = modifier.getValue();
            if (name.equals("minecraft:base_attack_damage") || name.equals("mandomc:item_damage")) {
                lines.add(style.stat("Base Damage", ItemTooltip.number(1 + value) + " HP"));
            } else if (name.equals("minecraft:base_attack_speed") || name.equals("mandomc:item_speed")) {
                lines.add(style.stat("Attack Speed", ItemTooltip.number(4 + value) + " / s"));
            } else if (name.startsWith("minecraft:armor.") && attribute.equals("armor")) {
                lines.add(style.stat("Armor", ItemTooltip.number(value)));
            } else if (name.startsWith("minecraft:armor.") && attribute.equals("armor_toughness")) {
                if (value != 0) lines.add(style.stat("Armor Toughness", ItemTooltip.number(value)));
            } else if (name.startsWith("minecraft:armor.") && attribute.equals("knockback_resistance")) {
                if (value != 0) lines.add(style.stat("Knockback Resistance", ItemTooltip.number(100 * value) + "%"));
            } else return false;
        }
        facts.addAll(lines);
        return !lines.isEmpty();
    }
}
