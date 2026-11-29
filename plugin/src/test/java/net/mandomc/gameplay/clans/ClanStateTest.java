package net.mandomc.gameplay.clans;

import java.nio.file.*;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Test;
import static org.junit.Assert.*;

public class ClanStateTest {
    private final ClanState state=new ClanState();
    private ClanState.Clan clan(String name){return state.create(name,UUID.randomUUID(),1000);}
    @Test public void invitationsCannotExceedFourMembersOrDuplicateMembership() {
        var a=clan("Alpha");for(int i=0;i<3;i++)state.join(a,UUID.randomUUID(),4,1000);
        assertEquals(4,a.members.size());
        assertThrows(IllegalArgumentException.class,()->state.join(a,UUID.randomUUID(),4,1000));
        var b=clan("Bravo");assertThrows(IllegalArgumentException.class,()->state.join(b,a.leader,4,1000));
    }
    @Test public void namesAreBoundedUniqueAndCaseInsensitive() {
        clan("Alpha");assertThrows(IllegalArgumentException.class,()->clan("alpha"));
        assertThrows(IllegalArgumentException.class,()->clan("<red>bad"));
        assertThrows(IllegalArgumentException.class,()->clan("ab"));
    }
    @Test public void fourClaimsMaximumIncludingAcrossWorlds() {
        var a=clan("Alpha");for(int i=0;i<4;i++)state.claims.put(new ClanState.Chunk("world"+i,0,0),a.id);
        assertThrows(IllegalArgumentException.class,()->state.claim(a,new ClanState.Chunk("fifth",0,0),4,c->true));
    }
    @Test public void rivalClaimsNeedOneWholeChunkIncludingDiagonalsAndNegativeCoordinates() {
        var a=clan("Alpha");var b=clan("Bravo");
        state.claim(a,new ClanState.Chunk("world",-1,-1),4,c->true);
        for(int x=-2;x<=0;x++)for(int z=-2;z<=0;z++) {
            var c=new ClanState.Chunk("world",x,z);
            assertThrows(IllegalArgumentException.class,()->state.claim(b,c,4,ignored->true));
        }
        state.claim(b,new ClanState.Chunk("world",1,1),4,c->true);
    }
    @Test public void fullForeignBufferIncludesDiagonalsWhileOwnLandTouchesEdges() {
        var a=clan("Alpha");var b=clan("Bravo");state.claim(a,new ClanState.Chunk("world",0,0),4,c->true);
        for(var chunk:List.of(new ClanState.Chunk("world",1,0),new ClanState.Chunk("world",1,1)))
            assertThrows(IllegalArgumentException.class,()->state.claim(b,chunk,4,c->true));
        state.claim(b,new ClanState.Chunk("world",2,0),4,c->true);assertEquals(b,state.owner(new ClanState.Chunk("world",2,0)));
        var local=new ClanState();var own=local.create("Own",UUID.randomUUID(),0);
        local.claim(own,new ClanState.Chunk("world",0,0),4,c->true);local.claim(own,new ClanState.Chunk("world",1,0),4,c->true);
        assertEquals(2,local.claims.size());
    }
    @Test public void ownAdjacentClaimsAllowedButStaticProtectionBuffersApply() {
        var a=clan("Alpha");state.claim(a,new ClanState.Chunk("world",0,0),4,c->true);
        state.claim(a,new ClanState.Chunk("world",1,0),4,c->true);
        assertThrows(IllegalArgumentException.class,()->state.claim(a,new ClanState.Chunk("world",2,0),4,c->c.x()!=3));
    }
    @Test public void claimsRequireAnEdgeInTheSameWorldAfterTheFirst() {
        for(int[] step:List.of(new int[]{1,0},new int[]{-1,0},new int[]{0,1},new int[]{0,-1})) {
            var local=new ClanState();var a=local.create("Alpha",UUID.randomUUID(),0);
            local.claim(a,new ClanState.Chunk("world",-4,-7),4,c->true);
            local.claim(a,new ClanState.Chunk("world",-4+step[0],-7+step[1]),4,c->true);
            assertEquals(2,local.claims.size());
        }
        var a=clan("Alpha");state.claim(a,new ClanState.Chunk("world",0,0),4,c->true);
        for(var chunk:List.of(new ClanState.Chunk("world",1,1),new ClanState.Chunk("world",-1,-1),
                new ClanState.Chunk("world",2,0),new ClanState.Chunk("other",1,0)))
            assertThrows(IllegalArgumentException.class,()->state.claim(a,chunk,4,c->true));
        assertEquals(1,state.claims.size());
    }
    @Test public void cardinalConnectedClaimsStillStopAtFour() {
        var a=clan("Alpha");for(int x=0;x<4;x++)state.claim(a,new ClanState.Chunk("world",x,0),4,c->true);
        assertThrows(IllegalArgumentException.class,()->state.claim(a,new ClanState.Chunk("world",4,0),4,c->true));
    }
    @Test public void unclaimCannotRemoveABridgeButEdgesAndLastChunkAreAllowed() {
        var a=clan("Alpha");for(int x=0;x<3;x++)state.claim(a,new ClanState.Chunk("world",x,0),4,c->true);
        assertThrows(IllegalArgumentException.class,()->state.unclaim(a,new ClanState.Chunk("world",1,0)));
        assertEquals(3,state.claims.size());state.unclaim(a,new ClanState.Chunk("world",0,0));
        state.unclaim(a,new ClanState.Chunk("world",1,0));state.unclaim(a,new ClanState.Chunk("world",2,0));assertTrue(state.claims.isEmpty());
    }
    @Test public void diagonalRemaindersDoNotCountAsConnectedAndSquaresCanLoseACorner() {
        var a=clan("Alpha");for(var c:List.of(new ClanState.Chunk("world",0,0),new ClanState.Chunk("world",1,0),new ClanState.Chunk("world",1,1)))state.claim(a,c,4,ignored->true);
        assertThrows(IllegalArgumentException.class,()->state.unclaim(a,new ClanState.Chunk("world",1,0)));
        state.claim(a,new ClanState.Chunk("world",0,1),4,c->true);state.unclaim(a,new ClanState.Chunk("world",1,0));assertEquals(3,state.claims.size());
    }
    @Test public void grandfatheredIslandsMayShrinkOrGrowButCannotBeSplitFurther() {
        var a=clan("Alpha");for(int x:List.of(0,1,2,10))state.claims.put(new ClanState.Chunk("world",x,0),a.id);
        assertThrows(IllegalArgumentException.class,()->state.unclaim(a,new ClanState.Chunk("world",1,0)));
        state.unclaim(a,new ClanState.Chunk("world",10,0));state.claim(a,new ClanState.Chunk("world",3,0),4,c->true);
        assertEquals(4,state.claims.size());
    }
    @Test public void sequentialAcceptancesAndLegacyOverLimitClansCannotExceedFour() {
        var a=clan("Alpha");for(int i=0;i<2;i++)state.join(a,UUID.randomUUID(),4,0);
        state.join(a,UUID.randomUUID(),4,0);assertThrows(IllegalArgumentException.class,()->state.join(a,UUID.randomUUID(),4,0));
        a.members.add(UUID.randomUUID());var retained=Set.copyOf(a.members);
        assertThrows(IllegalArgumentException.class,()->state.join(a,UUID.randomUUID(),4,0));assertEquals(retained,a.members);
    }
    @Test public void abandonedClansCannotRecruitOrClaim() {
        var a=clan("Alpha");a.abandonedAt=2000;
        assertThrows(IllegalArgumentException.class,()->state.join(a,UUID.randomUUID(),5,3000));
        assertThrows(IllegalArgumentException.class,()->state.claim(a,new ClanState.Chunk("world",0,0),4,c->true));
    }
    @Test public void disbandReleasesOnlyItsOwnClaimsAndEndsItsAlliance() {
        var a = clan("Alpha");
        var b = clan("Bravo");
        var first = new ClanState.Chunk("world", 0, 0);
        var second = new ClanState.Chunk("world", 2, 0);
        state.claim(a, first, 4, chunk -> true);
        state.claim(b, second, 4, chunk -> true);
        state.join(a, UUID.randomUUID(), 4, 1000);
        state.join(b, UUID.randomUUID(), 4, 1000);
        state.formAlliance(a, b);

        state.remove(a);
        assertNull(state.owner(first));
        assertNull(state.member(a.leader));
        assertNull(state.ally(b));
        assertEquals(b, state.owner(second));
    }
    @Test public void alliancesRequireExactlyFourAndShareTheirRecruitmentCapacity() {
        var a = clan("Alpha");
        var b = clan("Bravo");
        var c = clan("Charlie");
        assertEquals("ally-members", assertThrows(IllegalArgumentException.class,
                () -> state.formAlliance(a, b)).getMessage());
        var recruit = UUID.randomUUID();
        state.join(a, recruit, 4, 1000);
        state.join(b, UUID.randomUUID(), 4, 1000);
        state.join(b, UUID.randomUUID(), 4, 1000);
        assertEquals("ally-members", assertThrows(IllegalArgumentException.class,
                () -> state.formAlliance(a, b)).getMessage());
        state.kick(b, b.leader, b.members.stream().filter(id -> !id.equals(b.leader)).findFirst().orElseThrow());

        state.formAlliance(a, b);
        assertTrue(state.allied(a.id, b.id));
        assertTrue(state.allied(b.id, a.id));
        assertEquals("ally-limit", assertThrows(IllegalArgumentException.class,
                () -> state.formAlliance(a, c)).getMessage());
        assertEquals("ally-full", assertThrows(IllegalArgumentException.class,
                () -> state.checkRecruitment(a, 4)).getMessage());
        state.kick(a, a.leader, recruit);
        state.checkRecruitment(a, 4);
        state.checkRecruitment(b, 4);
        state.join(b, UUID.randomUUID(), 4, 2000);
        assertEquals("ally-full", assertThrows(IllegalArgumentException.class,
                () -> state.join(a, recruit, 4, 2001)).getMessage());
        assertTrue(state.endAlliance(a, b));
        state.join(a, recruit, 4, 2002);
    }

    @Test public void restartKeepsAnAllianceWithOpenRosterSlots() throws Exception {
        var a = clan("Alpha");
        var b = clan("Bravo");
        var recruit = UUID.randomUUID();
        state.join(a, recruit, 4, 1000);
        state.join(b, UUID.randomUUID(), 4, 1000);
        state.formAlliance(a, b);
        state.kick(a, a.leader, recruit);
        Path file = Files.createTempFile("clan-alliance-test", ".yml");
        try {
            Files.writeString(file, ClanStorage.encode(state));
            var loaded = ClanStorage.load(file);
            assertTrue(loaded.allied(a.id, b.id));
            loaded.join(loaded.clans.get(a.id), recruit, 4, 3000);
            assertEquals("ally-full", assertThrows(IllegalArgumentException.class,
                    () -> loaded.checkRecruitment(loaded.clans.get(b.id), 4)).getMessage());
        } finally { Files.deleteIfExists(file); }
    }

    @Test public void loadingOldStateDiscardsRaidsAndWarpointsAndPreservesClanData() throws Exception {
        var active = clan("Alpha");
        var ally = clan("Bravo");
        var inactive = clan("Charlie");
        var officer = UUID.randomUUID();
        state.join(active, officer, 4, 1000);
        active.roles.put(officer, ClanRole.OFFICER);
        state.join(ally, UUID.randomUUID(), 4, 1000);
        state.formAlliance(active, ally);
        state.claim(active, new ClanState.Chunk("minecraft:test", -2, 4), 4, chunk -> true);
        state.claim(inactive, new ClanState.Chunk("minecraft:test", 5, 4), 4, chunk -> true);
        active.home = new ClanState.Home("minecraft:test", -20.5, 65, 70.5, 90, 10);
        active.landing = new ClanState.Home("minecraft:test", -27.5, 70, 68.5, 90, 0);
        inactive.abandonedAt = 12345;

        var legacy = new YamlConfiguration();
        legacy.loadFromString(ClanStorage.encode(state));
        legacy.set("schema-version", 1);
        var attacking = ClanState.Pair.of(active.id, inactive.id);
        var scored = ClanState.Pair.of(ally.id, inactive.id);
        legacy.set("rivalries", List.of(
                Map.of("first", attacking.first().toString(), "second", attacking.second().toString(),
                        "score", 0, "attacker", active.id.toString(), "until", Long.MAX_VALUE),
                Map.of("first", scored.first().toString(), "second", scored.second().toString(),
                        "score", 10, "until", 0)));
        Path file = Files.createTempFile("clan-state-upgrade", ".yml");
        try {
            legacy.save(file.toFile());
            var loaded = ClanStorage.load(file);
            var updated = ClanStorage.encode(loaded);
            assertFalse(updated.contains("rivalries"));
            Files.writeString(file, updated);
            var restarted = ClanStorage.load(file);
            var clan = restarted.member(officer);
            assertEquals(active.id, clan.id);
            assertEquals(active.leader, clan.leader);
            assertEquals(active.members, clan.members);
            assertEquals(ClanRole.OFFICER, restarted.role(clan, officer));
            assertEquals(active.home, clan.home);
            assertEquals(active.landing, clan.landing);
            assertEquals(active.lastActive, clan.lastActive);
            assertTrue(restarted.allied(active.id, ally.id));
            assertEquals(inactive.abandonedAt, restarted.clans.get(inactive.id).abandonedAt);
            assertEquals(state.claims, restarted.claims);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test public void legacyReclamationDelayIsPreservedAcrossTheConfigRename() throws Exception {
        var defaults = new YamlConfiguration();
        try (var reader = new java.io.InputStreamReader(
                getClass().getResourceAsStream("/clans/settings.yml"), java.nio.charset.StandardCharsets.UTF_8)) {
            defaults.load(reader);
        }
        var config = new YamlConfiguration();
        config.setDefaults(defaults);
        assertEquals(86400000L, ClanSettings.read(config).reclamationDelayMillis());
        config.set("public-loot-seconds", 123);
        assertEquals(123000L, ClanSettings.read(config).reclamationDelayMillis());
        config.set("reclamation-delay-seconds", 234);
        assertEquals(234000L, ClanSettings.read(config).reclamationDelayMillis());
    }
}
