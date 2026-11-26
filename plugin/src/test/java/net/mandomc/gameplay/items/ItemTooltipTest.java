package net.mandomc.gameplay.items;

import static org.junit.Assert.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;

public class ItemTooltipTest {
    private final ItemTooltip style = new ItemTooltip(YamlConfiguration.loadConfiguration(new InputStreamReader(
            getClass().getResourceAsStream("/language/item-tooltips.yml"), StandardCharsets.UTF_8)));
    private final Component badge = Component.text("badge");
    private final Component description = Component.text("Imperial rifle.");
    private static List<String> lines(List<Component> rows) {
        return rows.stream().map(PlainTextComponentSerializer.plainText()::serialize).toList();
    }
    private boolean hasColor(Component c, int hex) {
        return TextColor.color(hex).equals(c.color()) || c.children().stream().anyMatch(child -> hasColor(child, hex));
    }

    @Test public void blasterSectionsAndColors() {
        assertEquals("1.6", ItemTooltip.number(4.0 - (double) 2.4f));
        var stat = style.stat("Base Damage", "2 HP");
        var view = style.render(badge, List.of(Component.empty(), description, Component.empty(),
                Component.text("[Q] Reload"), Component.text("Takes Standard Plasma Cells.")),
                List.of(stat), java.util.stream.Stream.concat(style.actions("blaster").stream(),
                        style.actions("reload").stream()).toList(), true, true, null);
        assertEquals(List.of("badge", "", "Imperial rifle.", "", "[Shift + Right Click] for Expanded Information"),
                lines(view.summary()));
        assertEquals(List.of("badge", "", "Imperial rifle.", "", "[Base Damage] 2 HP", "",
                "[key.attack] Fire", "[key.use] Aim", "[key.drop] Reload", "",
                "[Shift + Right Click] to Collapse Information"), lines(view.full()));
        assertTrue(hasColor(stat, 0x83cfeb));
        assertTrue(hasColor(stat, 0xd8f2fb));
        assertTrue(hasColor(view.summary().getLast(), 0xd8a8de));
    }

    @Test public void materialEndsAtDescriptionAndControlsWorkWithCustomKeybindings() {
        var empty = style.render(badge, List.of(Component.empty(), description), List.of(), List.of(), false, true, null);
        assertFalse(empty.hasDetails());
        assertEquals(List.of("badge", "", "Imperial rifle."), lines(empty.summary()));
        assertEquals(empty.full(), empty.summary());
        var controls = style.render(badge, List.of(description, Component.text("[Right Click] Throw"),
                Component.text("Ammo: 1 Fire Charge / burst.")), List.of(), List.of(), false, false, null);
        assertEquals(List.of("badge", "", "Imperial rifle.", "", "[Ammo] 1 Fire Charge / burst.", "",
                "[key.use] Throw"), lines(controls.full()));
    }

    @Test public void legacyAndConfiguredWeaponRowsUseTheActiveProfile() {
        var view = style.render(badge, List.of(description, Component.text("Loaded 2/30"),
                        Component.text("Blaster Stats"), Component.text("[Q] Reload"), Component.text("Takes cells.")),
                List.of(style.weaponDetailRow(Component.text("Damage 2 HP per bolt")),
                        style.weaponDetailRow(Component.text("Shots to overheat 20"))),
                List.of(style.weaponDetailRow(Component.text("[Q] Vent"))), true, true, "E11");
        assertEquals(List.of("badge", "", "Standard-issue Imperial blaster rifle.", "", "[Base Damage] 2 HP per bolt",
                "[Shots to Overheat] 20", "", "[Q] Vent", "", "[Shift + Right Click] to Collapse Information"),
                lines(view.full()));
    }

    @Test public void multiParagraphFlavorStaysVisibleWithoutAnEmptyToggle() {
        var view = style.render(badge, List.of(description, Component.empty(), Component.text("Second paragraph.")),
                List.of(), List.of(), false, true, null);
        assertFalse(view.hasDetails());
        assertEquals(List.of("badge", "", "Imperial rifle.", "", "Second paragraph."), lines(view.summary()));
    }
}
