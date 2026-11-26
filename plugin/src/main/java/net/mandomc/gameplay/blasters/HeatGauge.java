package net.mandomc.gameplay.blasters;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

public final class HeatGauge {
    private static final Key FONT = Key.key("mandomc", "heat");
    private static final int STEPS = 30;

    private HeatGauge() {}

    public static Component display(BlasterHeat heat, long now) {
        int value = heat.remaining(now);
        if (value == 0) return Component.empty();
        int start = switch (heat.phase()) {
            case FIRING -> 0;
            case OVERHEATED -> STEPS;
            case MISSED -> 3 * STEPS;
            case GOLD -> 4 * STEPS;
            case MANUAL -> 5 * STEPS;
        };
        // The timing cursor uses elapsed ticks so the displayed colored windows match input boundaries.
        int frame = heat.phase() == BlasterHeat.Phase.OVERHEATED
                ? (int)Math.clamp(now - heat.since(), 0, BlasterHeat.COOL_TIME - 1)
                : Math.round((STEPS - 1) * value / (float)BlasterHeat.MAX);
        var bar = Component.text(String.valueOf((char)(0xe000 + start + frame))).font(FONT);
        if (heat.phase() != BlasterHeat.Phase.OVERHEATED) return bar;
        return bar.append(Component.space().font(Key.key("minecraft:default")))
                .append(Component.keybind("key.drop").font(Key.key("minecraft:default")).color(NamedTextColor.WHITE));
    }
}
