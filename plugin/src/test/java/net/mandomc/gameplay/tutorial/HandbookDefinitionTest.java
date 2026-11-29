package net.mandomc.gameplay.tutorial;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class HandbookDefinitionTest {
    private YamlConfiguration config(){return YamlConfiguration.loadConfiguration(new InputStreamReader(
            getClass().getResourceAsStream("/language/handbook.yml"),StandardCharsets.UTF_8));}
    @Test public void approvedTenTopicsKeepJawaShopsThirdAndCombineEvents() {
        var book=HandbookDefinition.read(config());
        assertEquals(10,book.pages().size());
        assertEquals(List.of("travel","combat_weapons","jawas","mining_materials","crafting","credits_auctions",
                "clans_claims","events","vehicles","ilum_crates"),book.pages().stream().map(HandbookDefinition.Page::id).toList());
        assertEquals("Jawa Shops",book.pages().get(2).heading());
        assertEquals("Jawa Shops",book.pages().get(2).topic());
        assertTrue(book.pages().get(2).body().contains("Brown Jawas on Tatooine"));
        assertTrue(book.pages().get(2).body().contains("confirm the price to sell"));
        assertFalse(book.pages().stream().anyMatch(page->page.id().equals("armor_repairs")));
        assertEquals(1,book.pages().stream().filter(page->page.id().equals("jawas")).count());
        assertEquals("Events",book.pages().get(7).heading());
        assertTrue(book.pages().get(7).body().contains("Beskar Breakout"));
        assertTrue(book.pages().get(7).body().contains("Tatooine"));
        assertFalse(book.pages().stream().anyMatch(page->List.of("koth","jabba").contains(page.id())));
        for(var page:book.pages()) {
            int lines=BookPageLayout.wrap(page.heading(),true).size()+1+BookPageLayout.wrap(page.body(),false).size();
            assertTrue(page.id()+" overflows: "+lines,lines<=14);
            for(var line:BookPageLayout.wrap(page.body(),false))assertTrue(BookPageLayout.width(line,false)<=114);
        }
    }
    @Test public void installedElevenPageConfigurationSkipsTheRetiredTopic() {
        var installed=config();
        var pages=new java.util.ArrayList<>(installed.getMapList("pages"));
        pages.add(7, java.util.Map.of("id", "raids_warpoints", "topic", "Old topic", "heading", "Old heading", "body", "Old rules"));
        installed.set("pages", pages);
        installed.set("page-count", pages.size());
        assertEquals(HandbookDefinition.read(config()).pages(), HandbookDefinition.read(installed).pages());
    }
    @Test public void combinedCombatPageIncludesAllFourRequestedSubjects() {
        var body=HandbookDefinition.read(config()).pages().get(1).body();
        for(var text:List.of("Death","combat","Blaster","Saber"))assertTrue(body.contains(text));
        assertFalse(body.contains("Q ")); // Action names respect custom keybindings.
    }
    @Test public void longCommandsWrapAtWordsWithoutBeingTruncated() {
        var lines=BookPageLayout.wrap("/ah sell <price> [amount]",false);
        assertEquals("/ah sell <price> [amount]",String.join(" ",lines));
        lines.forEach(line->assertTrue(BookPageLayout.width(line,false)<=114));
    }
    @Test public void oversizedPagesAndUnbreakableWordsAreRejectedInsteadOfSilentlyCutOff() {
        assertThrows(IllegalArgumentException.class,()->BookPageLayout.validate("Title","one\n".repeat(15)));
        assertThrows(IllegalArgumentException.class,()->BookPageLayout.wrap("W".repeat(40),false));
    }
    @Test public void versionAndTopicCountAreValidatedBeforeCreatingAnyBook() {
        var count=config();count.set("page-count",13);
        assertThrows(IllegalArgumentException.class,()->HandbookDefinition.read(count));
        var version=config();version.set("schema-version",2);
        assertThrows(IllegalArgumentException.class,()->HandbookDefinition.read(version));
    }
}
