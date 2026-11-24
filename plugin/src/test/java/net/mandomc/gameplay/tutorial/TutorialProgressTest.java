package net.mandomc.gameplay.tutorial;

import org.junit.Test;
import static org.junit.Assert.*;
import static net.mandomc.gameplay.tutorial.TutorialProgress.*;

public class TutorialProgressTest {
    @Test public void sectionsStartDirectlyAndOnlyAdvanceAlongTheirOwnRoute() {
        route(Section.SURVIVAL, Step.MINING, Step.SMELTING, Step.CRAFTING);
        route(Section.CLANS, Step.MAP, Step.WILDERNESS, Step.CREATE, Step.CLAIM, Step.DISBAND);
        route(Section.SHOPS, Step.BUY, Step.SELL);
        route(Section.BLASTER, Step.COMBAT);
        route(Section.SABER, Step.SABER, Step.RECIPES);
        route(Section.VEHICLES, Step.FUEL, Step.PLACE, Step.BOARD, Step.FLIGHT, Step.RIGHT,
                Step.LEFT, Step.STOP, Step.TARGET, Step.LAND, Step.WARP);
    }
    private void route(Section section, Step... steps) {
        var progress = new TutorialProgress(section);
        for (Step step : steps) {
            assertEquals(step, progress.step());
            assertFalse(progress.advance(Step.COMPLETE));
            assertTrue(progress.advance(step));
        }
        assertEquals(Step.COMPLETE, progress.step());
        assertFalse(progress.advance(Step.COMPLETE));
    }
    @Test public void thirdBlasterTargetFinishesOnlyThatLesson() {
        var p = new TutorialProgress(Section.BLASTER);
        assertFalse(p.kill(3)); assertFalse(p.kill(3)); assertTrue(p.kill(3));
        assertEquals(Step.COMPLETE, p.step());
        assertFalse(p.kill(3));
    }
    @Test public void airborneTimeRequiresPilotingAndDoesNotCountServerStalls() {
        var p = new TutorialProgress(Section.VEHICLES); p.advance(Step.FUEL);
        assertFalse(p.fly(true, true, 250, 100)); p.advance(Step.PLACE); p.advance(Step.BOARD);
        assertFalse(p.fly(false, true, 200, 1000)); assertFalse(p.fly(true, false, 200, 1000));
        assertEquals(0, p.flightMillis()); assertFalse(p.fly(true, true, 60000, 1000));
        assertEquals(250, p.flightMillis());
        assertFalse(p.fly(true, true, 250, 1000)); assertFalse(p.fly(true, true, 250, 1000));
        assertTrue(p.fly(true, true, 250, 1000)); assertEquals(Step.RIGHT, p.step());
    }
    @Test public void clanNamesCannotInjectCommands() {
        assertTrue(TutorialProgress.clanName("Rebel_12")); assertFalse(TutorialProgress.clanName("ab"));
        assertFalse(TutorialProgress.clanName("rebel;op")); assertFalse(TutorialProgress.clanName("<red>Clan"));
    }
}
