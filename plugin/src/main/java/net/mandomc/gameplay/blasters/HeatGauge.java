package net.mandomc.gameplay.blasters;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.configuration.ConfigurationSection;

public final class HeatGauge {
    private static final Key FONT = Key.key("mandomc", "heat");
    private static final int STEPS = 30;
    private static final int HIGH_HEAT = BlasterHeat.MAX * 4 / 5;
    private static final TextColor BLUE = TextColor.color(0x52cdef);
    private static final TextColor GOLD = TextColor.color(0xffd55a);
    private static final Component DIVIDER = Component.text(" · ", NamedTextColor.DARK_GRAY);

    private final Map<String, Component> labels = new HashMap<>();
    private final Map<BlasterHeat.Window, Component> timing = new EnumMap<>(BlasterHeat.Window.class);

    public HeatGauge(ConfigurationSection language) {
        var mini = MiniMessage.miniMessage();
        for (var key : List.of("heating", "high", "cooling", "venting", "missed", "bonus", "ready")) {
            labels.put(key, mini.deserialize(Objects.requireNonNull(language.getString(key), key)));
        }
        labels.put("overheated", mini.deserialize(language.getString("overheated", "<#ff9287>Overheated")));
        var template = Objects.requireNonNull(language.getString("timing"), "timing");
        // Keep the cursor in place during the sweep. Only the color and underline change.
        for (var window : BlasterHeat.Window.values()) {
            boolean blue = window == BlasterHeat.Window.BLUE;
            boolean gold = window == BlasterHeat.Window.GOLD;
            timing.put(window, mini.deserialize(template,
                    Placeholder.styling("prompt", blue ? BLUE : gold ? GOLD : NamedTextColor.GRAY),
                    Placeholder.styling("blue_window", BLUE, TextDecoration.UNDERLINED.withState(blue)),
                    Placeholder.styling("gold_window", GOLD, TextDecoration.UNDERLINED.withState(gold))));
        }
    }

    public Component display(BlasterHeat heat, long now) {
        int value = heat.remaining(now);
        int start = switch (heat.phase()) {
            case FIRING -> 0;
            case OVERHEATED -> STEPS;
            case MISSED -> 3 * STEPS;
            case GOLD -> 4 * STEPS;
            case MANUAL -> 5 * STEPS;
        };
        long elapsed = now - heat.since();
        int frame = heat.phase() == BlasterHeat.Phase.OVERHEATED
                ? (int)Math.clamp(elapsed / heat.ventTimeMultiplier(), 0, BlasterHeat.COOL_TIME - 1)
                : Math.round((STEPS - 1) * value / (float)BlasterHeat.MAX);
        int glyph = value == 0 ? 0 : start + frame;
        var row = row(glyph);
        if (value == 0) return row.append(labels.get("ready"));
        if (heat.phase() == BlasterHeat.Phase.OVERHEATED) {
            return row.append(timing.get(heat.window(now)));
        }
        if (heat.phase() == BlasterHeat.Phase.MISSED) {
            return detail(row, "missed", seconds(heat.coolingTicks(BlasterHeat.COOL_TIME) - elapsed));
        }
        if (heat.phase() == BlasterHeat.Phase.GOLD) {
            return detail(row, "bonus", seconds(BlasterHeat.GOLD_TIME - elapsed));
        }
        if (heat.phase() == BlasterHeat.Phase.MANUAL) {
            return detail(row, "venting", seconds(heat.coolingTicks(BlasterHeat.MANUAL_TIME) - elapsed));
        }

        String label;
        if (elapsed > heat.coolingTicks(BlasterHeat.PASSIVE_DELAY)) label = "cooling";
        else label = value >= HIGH_HEAT ? "high" : "heating";
        int percent = Math.clamp(Math.round(value * 100f / BlasterHeat.MAX), 1, 99);
        return detail(row, label, percent + "%");
    }

    /** Fixed emplacements use the plain fill and red cooldown frames from the shared heat font. */
    public Component automatic(double fill, boolean cooling, int lockedTicks) {
        int frame = (int) Math.round(fill * (STEPS - 1));
        if (lockedTicks > 0) return detail(row(3 * STEPS + frame), "overheated", seconds(lockedTicks));
        if (fill <= 0) return row(0).append(labels.get("ready"));
        String label = cooling ? "cooling" : fill >= .8 ? "high" : "heating";
        int percent = Math.clamp((int) Math.round(fill * 100), 1, 99);
        return detail(row(frame), label, percent + "%");
    }

    private Component row(int glyph) {
        var bar = Component.text(String.valueOf((char)(0xe000 + glyph))).font(FONT);
        return Component.empty().append(bar).append(Component.text("  "));
    }

    private Component detail(Component row, String label, String value) {
        return row.append(labels.get(label)).append(DIVIDER).append(Component.text(value, NamedTextColor.GRAY));
    }

    private static String seconds(long ticks) {
        long tenths = Math.ceilDiv(ticks, 2);
        return tenths / 10 + "." + tenths % 10 + "s";
    }
}
