package net.mandomc.gameplay.blasters;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.KeybindComponent;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class HeatGaugeTest {
    private final HeatGauge gauge = new HeatGauge(YamlConfiguration.loadConfiguration(new InputStreamReader(
            getClass().getResourceAsStream("/language/messages.yml"), StandardCharsets.UTF_8)).getConfigurationSection("blaster-heat"));
    private final BlasterHeat hot = BlasterHeat.COLD.fire(100, 1);

    private static String text(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test public void firingCoolingAndRecoveryHaveDistinctCues() {
        var warm = BlasterHeat.COLD.fire(100, 5);
        assertTrue(text(gauge.display(warm, 100)).endsWith("Heating · 20%"));
        assertTrue(text(gauge.display(warm, 136)).endsWith("Heating · 20%"));
        assertTrue(text(gauge.display(warm, 137)).endsWith("Cooling · 18%"));
        var vent = warm.vent(101);
        assertTrue(text(gauge.display(vent, 101)).endsWith("Venting · 2.0s"));
        assertTrue(text(gauge.display(vent, 121)).endsWith("Venting · 1.0s"));
        assertTrue(text(gauge.display(vent, 140)).endsWith("Venting · 0.1s"));
        assertTrue(text(gauge.display(vent, 141)).endsWith("Ready"));
        assertTrue(text(gauge.display(new BlasterHeat(BlasterHeat.Phase.FIRING, 100, 8000), 100)).endsWith("High heat · 80%"));
        assertTrue(text(gauge.display(hot.vent(120), 120)).endsWith("Ready"));
        assertTrue(text(gauge.display(hot.vent(145), 151)).endsWith("Vent missed · 2.7s"));
        assertEquals(0xe000 + 119, text(gauge.display(hot.vent(145), 145)).charAt(0));
        assertTrue(text(gauge.display(hot.vent(145), 145)).endsWith("Vent missed · 3.0s"));
        assertTrue(text(gauge.display(hot.vent(140), 150)).endsWith("Heat-free fire · 2.5s"));
        assertTrue(text(gauge.display(hot, 160)).endsWith("Ready"));
    }

    @Test public void fixedTurretUsesPlainFillAndAutomaticOverheatWithoutAKeyPrompt() {
        assertTrue(text(gauge.automatic(.125, false, 0)).endsWith("Heating · 13%"));
        assertTrue(text(gauge.automatic(.875, false, 0)).endsWith("High heat · 88%"));
        assertTrue(text(gauge.automatic(.25, true, 0)).endsWith("Cooling · 25%"));
        var overheat = gauge.automatic(1, false, 40);
        assertEquals(0xe000 + 119, text(overheat).charAt(0));
        assertTrue(text(overheat).endsWith("Overheated · 2.0s"));
        assertTrue(text(gauge.automatic(.5, true, 20)).endsWith("Overheated · 1.0s"));
        assertTrue(text(gauge.automatic(0, true, 0)).endsWith("Ready"));
        for (var part : overheat.iterable(ComponentIteratorType.DEPTH_FIRST)) assertFalse(part instanceof KeybindComponent);
    }

    @Test public void extendedVentUsesRealSecondsAndStretchesTheSweep() {
        var warm = BlasterHeat.cold(5).fire(100, 2);
        assertTrue(text(gauge.display(warm.vent(140), 140)).endsWith("Venting · 10.0s"));
        assertTrue(text(gauge.display(warm.vent(140), 339)).endsWith("Venting · 0.1s"));
        var overheated = warm.fire(140, 2);
        assertEquals(0xe000 + 30 + 18, text(gauge.display(overheated, 230)).charAt(0));
        assertTrue(text(gauge.display(overheated.vent(141), 141)).endsWith("Vent missed · 15.0s"));
    }

    @Test public void sameWidthTimingCueHighlightsOnlyTheCurrentlyPlayableWindow() {
        var waiting = gauge.display(hot, 100).children().getLast();
        var blue = gauge.display(hot, 118).children().getLast();
        var gold = gauge.display(hot, 139).children().getLast();
        assertEquals(text(waiting), text(blue));
        assertEquals(text(blue), text(gold));
        assertNotEquals(waiting, blue);
        assertNotEquals(blue, gold);
        assertEquals(blue, gauge.display(hot, 125).children().getLast());
        assertEquals(waiting, gauge.display(hot, 126).children().getLast());
        assertEquals(gold, gauge.display(hot, 144).children().getLast());
        for (var part : waiting.iterable(ComponentIteratorType.DEPTH_FIRST))
            if (part instanceof KeybindComponent key && key.keybind().equals("key.drop")) return;
        fail("The vent prompt must use the player's bound drop key");
    }
}
