package net.mandomc.integrations.paper;

import com.github.retrooper.packetevents.protocol.attribute.AttributeOperation;
import com.github.retrooper.packetevents.protocol.component.ComponentTypes;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemLore;
import com.github.retrooper.packetevents.protocol.component.builtin.item.ItemTooltipDisplay;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.nbt.NBTByte;
import com.github.retrooper.packetevents.protocol.nbt.NBTCompound;
import com.github.retrooper.packetevents.protocol.nbt.NBTInt;
import com.github.retrooper.packetevents.protocol.nbt.NBTList;
import com.github.retrooper.packetevents.protocol.nbt.NBTString;
import com.github.retrooper.packetevents.util.adventure.AdventureSerializer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.mandomc.gameplay.explosions.BlastSettings;
import net.mandomc.gameplay.items.ItemCatalog;
import net.mandomc.gameplay.items.ItemTooltip;
import net.mandomc.gameplay.mobs.DioxisSettings;
import net.mandomc.gameplay.saber.SaberSettings;
import net.mandomc.gameplay.trophies.RhydoniumBarrel;
import net.mandomc.integrations.weapons.WeaponTooltipStats;

/** Reads packet components only. Menu rendering runs on the connection thread. */
final class InventoryItemTooltips {
    private static final String ORIGINAL = "mandomc:inventory_tooltip_source";

    private final ItemTooltip style;
    private final ItemCatalog catalog;
    private final WeaponTooltipStats weapons;
    private final SaberSettings sabers;
    private final Map<String, Integer> seats;
    private final List<Component> blasterControls;
    private final List<Component> reloadControl;
    private final List<Component> speederControls;
    private final List<Component> flightControls;
    private final List<Component> selectFire;
    private final List<Component> thermalStats;
    private final Map<String, List<Component>> stationControls;

    InventoryItemTooltips(ItemTooltip style, WeaponTooltipStats weapons, SaberSettings sabers, BlastSettings blasts,
            Map<String, Integer> seats, ItemCatalog catalog) {
        this.style = style;
        this.catalog = catalog;
        this.weapons = weapons;
        this.sabers = sabers;
        this.seats = Map.copyOf(seats);
        blasterControls = style.actions("blaster");
        reloadControl = style.actions("reload");
        speederControls = style.actions("speeder");
        flightControls = style.actions("aircraft");
        selectFire = style.actions("select-fire");
        // Paper's native explosion reaches twice its strength. At full exposure and zero distance,
        // ExplosionDamageCalculator gives 7 HP per block of that radius, plus 1 HP.
        int damageRadius = 2 * blasts.radius();
        int peakDamage = 7 * damageRadius + 1;
        thermalStats = List.of(
                style.stat("Base Damage", "Up to " + peakDamage + " HP (" + ItemTooltip.number(peakDamage / 2.0) + " hearts)"),
                style.stat("Damage Radius", damageRadius + " blocks"),
                style.stat("Falloff", "Distance and cover reduce damage"),
                style.stat("Throw Range", "Up to " + DioxisSettings.PLAYER_THROW_RANGE + " blocks horizontally"),
                style.stat("Crater", blasts.radius() + "-block radius, up to " + blasts.maxBlocks() + " blocks"),
                style.stat("Terrain Repair", "Starts after " + blasts.restoreSeconds() + " s"));
        stationControls = Map.of("rhydonium_drill", style.actions("drill"), "rhydonium_pump", style.actions("pump"));
    }

    ItemStack present(ItemStack stack, String id, NBTCompound tags, Component badge, List<Component> original, boolean menuIcon) {
        String weapon = tags == null ? null : tags.getStringTagValueOrNull("weaponmechanics:weapon-title");
        String model = stack.getComponent(ComponentTypes.ITEM_MODEL).map(m -> m.getModelLocation().toString()).orElse("");
        boolean blaster = weapon != null && model.startsWith("mandomc:blasters/");
        String material = stack.getType().getName().toString();
        String kind = id == null ? "" : id;
        if (id == null && material.equals("minecraft:echo_shard") && RhydoniumBarrel.legacy(
                tags != null && tags.getTagOfTypeOrNull("mandomc:current_fuel", NBTInt.class) != null
                        && tags.getTagOfTypeOrNull("mandomc:max_fuel", NBTInt.class) != null, model,
                stack.getComponent(ComponentTypes.CUSTOM_MODEL_DATA_LISTS).map(data -> data.getFloats()).orElse(List.of()),
                stack.getComponent(ComponentTypes.CUSTOM_NAME).orElse(null))) kind = RhydoniumBarrel.ITEM;
        if (menuIcon && kind.isEmpty() && !model.startsWith("mandomc:") && !blaster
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
            if (kind.equals("thermal_detonator")) facts.addAll(thermalStats);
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
        var ids = catalog.saleIds();
        String saleId = kind.isEmpty() ? null : kind;
        if (saleId == null && material.equals("minecraft:enchanted_book")) {
            var enchants = stack.getComponent(ComponentTypes.STORED_ENCHANTMENTS).orElse(null);
            if (enchants != null && enchants.getEnchantmentCount() == 1) {
                var entry = enchants.iterator().next();
                saleId = ids.book(entry.getKey().getName().toString(), entry.getValue());
            }
        }
        String priceId = ids.resolve(material, saleId, weapon,
                tags == null ? null : tags.getStringTagValueOrNull("weaponmechanics:ammo-name"));
        var lines = style.render(badge, original, facts, controls, blaster, blaster ? weapon : kind, style.price(priceId));
        return project(stack, lines, hideAttributes);
    }

    static boolean projected(ItemStack stack) {
        return stack.getComponent(ComponentTypes.CUSTOM_DATA).filter(data -> data.contains(ORIGINAL)).isPresent();
    }

    ItemStack title(ItemStack stack, String itemId, String rarity) {
        var type = stack.hasComponent(ComponentTypes.CUSTOM_NAME) ? ComponentTypes.CUSTOM_NAME : ComponentTypes.ITEM_NAME;
        var name = stack.getComponent(type).orElse(null);
        if (name == null) return stack;
        boolean customName = type == ComponentTypes.CUSTOM_NAME;
        String model = stack.getComponent(ComponentTypes.ITEM_MODEL).map(m -> m.getModelLocation().toString()).orElse("");
        boolean authoredColor = itemId != null && (sabers.variants().containsKey(itemId) || itemId.endsWith("_kyber"))
                || model.startsWith("mandomc:sabers/")
                || model.startsWith("mandomc:legacy/") && model.endsWith("_kyber");
        var title = style.title(name, authoredColor ? null : rarity, customName);
        if (title.equals(name)) return stack;

        var data = viewData(stack);
        var source = data.getCompoundTagOrThrow(ORIGINAL);
        source.setTag(customName ? "custom_title" : "item_title", new NBTString(AdventureSerializer.toJson(name)));
        var view = stack.copy();
        view.setComponent(ComponentTypes.CUSTOM_DATA, data);
        view.setComponent(type, title);
        return view;
    }

    // The Creative client sends whole stacks back when moving or copying items. Keep enough data to undo the view.
    static ItemStack project(ItemStack original, List<Component> lines, boolean hideAttributes) {
        var lore = original.getComponent(ComponentTypes.LORE);
        if (!hideAttributes && lore.filter(value -> value.getLines().equals(lines)).isPresent()) return original;

        var data = viewData(original);
        var source = data.getCompoundTagOrThrow(ORIGINAL);
        if (lore.isPresent()) {
            var saved = NBTList.createStringList();
            for (var line : lore.get().getLines()) saved.addTag(new NBTString(AdventureSerializer.toJson(line)));
            source.setTag("lore", saved);
        } else {
            source.setTag("lore", new NBTByte(false));
        }
        var display = original.getComponent(ComponentTypes.TOOLTIP_DISPLAY);
        if (hideAttributes) source.setTag("display", new NBTByte(display.isPresent()));

        var view = original.copy();
        view.setComponent(ComponentTypes.CUSTOM_DATA, data);
        view.setComponent(ComponentTypes.LORE, new ItemLore(lines));
        if (hideAttributes) {
            var hidden = new HashSet<>(display.map(ItemTooltipDisplay::getHiddenComponents).orElse(Set.of()));
            hidden.add(ComponentTypes.ATTRIBUTE_MODIFIERS);
            view.setComponent(ComponentTypes.TOOLTIP_DISPLAY, new ItemTooltipDisplay(false, hidden));
        }
        return view;
    }

    private static NBTCompound viewData(ItemStack stack) {
        var customData = stack.getComponent(ComponentTypes.CUSTOM_DATA);
        var data = customData.map(NBTCompound::copy).orElseGet(NBTCompound::new);
        if (!data.contains(ORIGINAL)) {
            var source = new NBTCompound();
            if (customData.filter(NBTCompound::isEmpty).isPresent()) source.setTag("empty_data", new NBTByte(true));
            data.setTag(ORIGINAL, source);
        }
        return data;
    }

    static ItemStack restore(ItemStack stack) {
        var data = stack.getComponent(ComponentTypes.CUSTOM_DATA).orElse(null);
        var source = data == null ? null : data.getCompoundTagOrNull(ORIGINAL);
        if (source == null) return stack;

        var original = stack.copy();
        var restoredData = data.copy();
        restoredData.removeTag(ORIGINAL);
        if (restoredData.isEmpty() && !source.getBooleanOr("empty_data", false)) {
            original.unsetComponent(ComponentTypes.CUSTOM_DATA);
        } else {
            original.setComponent(ComponentTypes.CUSTOM_DATA, restoredData);
        }
        if (source.getTagOfTypeOrNull("lore", NBTByte.class) != null) {
            original.unsetComponent(ComponentTypes.LORE);
        } else if (source.contains("lore")) {
            var saved = source.getStringListTagOrNull("lore");
            var lore = saved == null ? List.<Component>of() : saved.getTags().stream()
                    .map(line -> AdventureSerializer.parseComponent(line.getValue())).toList();
            original.setComponent(ComponentTypes.LORE, new ItemLore(lore));
        }
        String customTitle = source.getStringTagValueOrNull("custom_title");
        if (customTitle != null) {
            original.setComponent(ComponentTypes.CUSTOM_NAME, AdventureSerializer.parseComponent(customTitle));
        }
        String itemTitle = source.getStringTagValueOrNull("item_title");
        if (itemTitle != null) {
            original.setComponent(ComponentTypes.ITEM_NAME, AdventureSerializer.parseComponent(itemTitle));
        }
        var display = source.getTagOfTypeOrNull("display", NBTByte.class);
        if (display != null) {
            if (display.getAsBool()) {
                original.getComponent(ComponentTypes.TOOLTIP_DISPLAY).ifPresent(value -> {
                    var hidden = new HashSet<>(value.getHiddenComponents());
                    hidden.remove(ComponentTypes.ATTRIBUTE_MODIFIERS);
                    original.setComponent(ComponentTypes.TOOLTIP_DISPLAY,
                            new ItemTooltipDisplay(value.isHideTooltip(), hidden));
                });
            } else {
                original.unsetComponent(ComponentTypes.TOOLTIP_DISPLAY);
            }
        }
        return original;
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
