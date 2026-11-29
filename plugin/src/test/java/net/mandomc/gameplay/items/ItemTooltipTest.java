package net.mandomc.gameplay.items;

import static org.junit.Assert.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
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
                        style.actions("reload").stream()).toList(), true, null);
        assertEquals(List.of("badge", "", "Imperial rifle.", "", "[Base Damage] 2 HP", "",
                "[key.attack] Fire", "[key.use] Aim", "[key.drop] Reload"), lines(view));
        assertTrue(hasColor(stat, 0x83cfeb));
        assertTrue(hasColor(stat, 0xd8f2fb));
    }

    @Test public void materialEndsAtDescriptionAndControlsWorkWithCustomKeybindings() {
        var empty = style.render(badge, List.of(Component.empty(), description), List.of(), List.of(), false, null);
        assertEquals(List.of("badge", "", "Imperial rifle."), lines(empty));
        var controls = style.render(badge, List.of(description, Component.text("[Right Click] Throw"),
                Component.text("Ammo: 1 Fire Charge / burst.")), List.of(), List.of(), false, null);
        assertEquals(List.of("badge", "", "Imperial rifle.", "", "[Ammo] 1 Fire Charge / burst.", "",
                "[key.use] Throw"), lines(controls));
    }

    @Test public void legacyAndConfiguredWeaponRowsUseTheActiveProfile() {
        var view = style.render(badge, List.of(description, Component.text("Loaded 2/30"),
                        Component.text("Blaster Stats"), Component.text("[Q] Reload"), Component.text("Takes cells.")),
                List.of(style.weaponDetailRow(Component.text("Damage 2 HP per bolt")),
                        style.weaponDetailRow(Component.text("Shots to overheat 20"))),
                List.of(style.weaponDetailRow(Component.text("[Q] Vent"))), true, "E11");
        assertEquals(List.of("badge", "", "Standard-issue Imperial blaster rifle.", "", "[Base Damage] 2 HP per bolt",
                "[Shots to Overheat] 20", "", "[Q] Vent"), lines(view));
    }

    @Test public void multiParagraphFlavorStaysVisible() {
        var view = style.render(badge, List.of(description, Component.empty(), Component.text("Second paragraph.")),
                List.of(), List.of(), false, null);
        assertEquals(List.of("badge", "", "Imperial rifle.", "", "Second paragraph."), lines(view));
    }

    @Test public void menuActionsAndAcquisitionNotesStayInTheLavenderFooter() {
        var give = ItemTooltip.menuFooter(Component.text("Click: 1 · Shift-click: max stack"));
        var source = ItemTooltip.menuFooter(Component.text("Tatooine: Banthas drop 1–3 hides."));
        var recipe = ItemTooltip.menuFooter(Component.text("Click to view the recipe."));
        var view = style.render(badge, List.of(description, give, source, recipe,
                        Component.text("Ammo: 1 Fire Charge / burst.")), List.of(), style.actions("use"), false, "E11");
        assertEquals(List.of("badge", "", "Standard-issue Imperial blaster rifle.", "",
                "[Ammo] 1 Fire Charge / burst.", "", "[key.use] Use", "",
                "Click: 1 · Shift-click: max stack", "Tatooine: Banthas drop 1–3 hides.",
                "Click to view the recipe."), lines(view));
        assertTrue(hasColor(give, 0xd8a8de));
        assertTrue(hasColor(give, 0xeacfea));
    }

    @Test public void itemTitlesUseRarityColorAndRegularText() {
        var name = Component.text("Gaffi ", TextColor.color(0xffff55), TextDecoration.BOLD)
                .append(Component.text("Stick", TextColor.color(0xff5555), TextDecoration.ITALIC));
        var title = style.title(name, "uncommon", true);
        assertEquals("Gaffi Stick", lines(List.of(title)).getFirst());
        assertEquals(TextColor.color(0x00cf18), title.color());
        assertEquals(TextColor.color(0x00cf18), title.children().getFirst().color());
        assertEquals(TextDecoration.State.FALSE, title.decoration(TextDecoration.BOLD));
        assertEquals(TextDecoration.State.FALSE, title.decoration(TextDecoration.ITALIC));
        assertEquals(TextDecoration.State.FALSE, title.children().getFirst().decoration(TextDecoration.ITALIC));

        var saber = style.title(name, null, true);
        assertEquals(name.color(), saber.color());
        assertEquals(name.children().getFirst().color(), saber.children().getFirst().color());
        assertEquals(TextDecoration.State.FALSE, saber.decoration(TextDecoration.BOLD));
    }

    @Test public void buybackUsesTheConfiguredBundleAndShowsUpAfterControls() {
        var prices = new net.mandomc.gameplay.jawa.JawaSellPrices(List.of(
                new net.mandomc.gameplay.jawa.JawaSettings.Offer("sand", "minecraft:sand", 64, 250)), 1);
        var priced = new ItemTooltip(new YamlConfiguration(), prices);
        assertEquals(List.of("[Price] $2.50 per 64", "Sell to Jawas in the Tatooine wilderness."),
                lines(priced.price("minecraft:sand")));
        assertEquals("[Price] $0.01 each", lines(priced.price("westar35")).getFirst());
        var view = style.render(badge, List.of(description, ItemTooltip.menuFooter(Component.text("Click to view recipe."))),
                List.of(), style.actions("use"), false, "", priced.price("minecraft:sand"));
        assertEquals(List.of("[key.use] Use", "", "[Price] $2.50 per 64", "Sell to Jawas in the Tatooine wilderness.",
                "", "Click to view recipe."), lines(view).subList(4, view.size()));
    }
}
