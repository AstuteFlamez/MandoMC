package net.mandomc.gameplay.territory;

import java.util.UUID;
import net.kyori.adventure.text.format.NamedTextColor;
import net.mandomc.gameplay.clans.ClanState;
import org.junit.Test;
import static org.junit.Assert.*;

public class TerritoryIdentityTest {
    @Test public void alliesUseTheSamePerspectiveAndColorInChatAndTerritory() {
        var state = new ClanState();
        var first = state.create("First", UUID.randomUUID(), 0);
        var second = state.create("Second", UUID.randomUUID(), 0);
        var third = state.create("Third", UUID.randomUUID(), 0);
        state.join(first, UUID.randomUUID(), 4, 0);
        state.join(second, UUID.randomUUID(), 4, 0);
        state.formAlliance(first, second);
        var wild = TerritoryPolicy.Zone.WILDERNESS;
        assertEquals(NamedTextColor.GREEN, TerritoryIdentity.read(wild, first, first, state).relation().color());
        assertEquals(NamedTextColor.RED, TerritoryIdentity.read(wild, first, third, state).relation().color());
        var alliedClaim = TerritoryIdentity.read(wild, first, second, state).relation();
        assertEquals(NamedTextColor.BLUE, alliedClaim.color());
        assertEquals(alliedClaim, TerritoryIdentity.clanRelation(second.id, first.id, true));
    }
    @Test public void identityIgnoresChunkButChangesForOwnerMembershipAndStaticZones() {
        var state = new ClanState();var a=state.create("First",UUID.randomUUID(),0);var b=state.create("Second",UUID.randomUUID(),0);
        var wild=TerritoryPolicy.Zone.WILDERNESS;
        assertEquals(TerritoryIdentity.Relation.OTHER, TerritoryIdentity.read(wild, a, null, state).relation());
        assertNotEquals(TerritoryIdentity.read(wild,a,null,state),TerritoryIdentity.read(wild,b,null,state));
        assertNotEquals(TerritoryIdentity.read(wild,a,null,state),TerritoryIdentity.read(wild,a,a,state));
        for(var zone:java.util.List.of(TerritoryPolicy.Zone.SAFEZONE,TerritoryPolicy.Zone.WARZONE)) {
            var identity=TerritoryIdentity.read(zone,a,a,state);assertNull(identity.owner());assertEquals(TerritoryIdentity.Relation.NONE,identity.relation());
        }
    }
}
