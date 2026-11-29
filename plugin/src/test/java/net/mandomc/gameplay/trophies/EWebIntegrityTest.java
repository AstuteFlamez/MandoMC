package net.mandomc.gameplay.trophies;

import java.util.UUID;
import net.mandomc.gameplay.clans.ClanState;
import org.junit.Test;
import static org.junit.Assert.*;

public class EWebIntegrityTest {
    @Test public void onlyThePlacerCanDamageTheirCannonInsideTheirOwnClanClaim() {
        var placer = UUID.randomUUID();
        var teammate = UUID.randomUUID();
        var enemy = UUID.randomUUID();
        var claim = new ClanState.Clan(UUID.randomUUID(), "Home", placer, 0);
        claim.members.add(teammate);
        assertTrue(EWebIntegrity.claimAllows(placer, placer, claim));
        assertFalse(EWebIntegrity.claimAllows(placer, teammate, claim));
        assertFalse(EWebIntegrity.claimAllows(placer, enemy, claim));
        assertFalse(EWebIntegrity.claimAllows(enemy, enemy, claim));
        assertTrue(EWebIntegrity.claimAllows(placer, enemy, null));
    }

    @Test public void intactHullIsClearAndCriticalDamageProducesTheMostSmoke() {
        var hull = new EWebIntegrity.Settings(100, 6, 24);
        assertEquals(0, hull.smokeCount(100));
        assertTrue(hull.smokeCount(75) > 0);
        assertTrue(hull.smokeCount(25) > hull.smokeCount(75));
        assertTrue(hull.smokeCount(1) > hull.smokeCount(25));
    }
}
