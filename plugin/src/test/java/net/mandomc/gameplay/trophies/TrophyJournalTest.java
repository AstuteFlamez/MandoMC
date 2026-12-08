package net.mandomc.gameplay.trophies;

import java.nio.file.*;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static net.mandomc.gameplay.trophies.TrophyJournal.*;

public class TrophyJournalTest {
    private Entry entry(){return new Entry(UUID.randomUUID(),UUID.randomUUID(),new Cell("minecraft:devworld",1,2,3),90,"YWJj",Phase.PREPARED);}
    @Test public void completeTransfersSurviveReloadAndKeepExactMetadata()throws Exception {
        var file=Files.createTempDirectory("trophy").resolve("data.yml");var journal=new TrophyJournal(file,20);var entry=entry();journal.reserve(entry);
        assertEquals(entry,new TrophyJournal(file,20).entries().get(entry.id()));var placed=entry.placed();journal.replace(entry,placed);
        assertEquals(placed,new TrophyJournal(file,20).at(entry.cell()));var recipient=UUID.randomUUID();var returned=placed.returning(recipient);journal.replace(placed,returned);
        var restored=new TrophyJournal(file,20);assertNull(restored.at(entry.cell()));assertEquals(recipient,restored.entries().get(entry.id()).owner());assertEquals(entry.item(),returned.item());
        restored.remove(returned);assertTrue(new TrophyJournal(file,20).entries().isEmpty());
    }
    @Test public void duplicateCellsAndReplayedTransfersCannotProduceExtraItems()throws Exception {
        var journal=new TrophyJournal(Files.createTempDirectory("trophy").resolve("data.yml"),20);var first=entry();journal.reserve(first);
        var other=new Entry(UUID.randomUUID(),UUID.randomUUID(),first.cell(),0,"YWJj",Phase.PREPARED);
        assertThrows(IllegalStateException.class,()->journal.reserve(other));journal.replace(first,first.placed());
        assertThrows(IllegalStateException.class,()->journal.replace(first,first.returning(first.owner())));
        assertThrows(IllegalStateException.class,()->journal.remove(first.placed()));assertEquals(1,journal.entries().size());
    }
    @Test public void failedDiskSaveCannotPublishTransfer()throws Exception {
        var file=Files.createTempDirectory("trophy").resolve("data.yml");var journal=new TrophyJournal(file,20);var entry=entry();journal.reserve(entry);
        Files.delete(file);Files.createDirectory(file);Files.writeString(file.resolve("occupied"),"keep");
        assertThrows(Exception.class,()->journal.replace(entry,entry.placed()));assertEquals(entry,journal.at(entry.cell()));
    }
    @Test public void successfulBreakRetiresPlacementAndCannotBeReplayedAfterRestart() throws Exception {
        var path = Files.createTempDirectory("trophy-break").resolve("journal.yml");
        var journal = new TrophyJournal(path, 20);
        var prepared = entry();
        var placed = prepared.placed();
        journal.reserve(prepared);
        assertThrows(IllegalStateException.class, () -> journal.breakPlaced(prepared));
        journal.replace(prepared, placed);
        var updated = journal.updateItem(placed, "ZGVm");
        assertThrows(IllegalStateException.class, () -> journal.breakPlaced(placed));
        journal.breakPlaced(updated);
        var restored = new TrophyJournal(path, 20);
        assertNull(restored.at(placed.cell()));
        assertTrue(restored.entries().isEmpty());
        assertThrows(IllegalStateException.class, () -> restored.breakPlaced(updated));
    }
    @Test public void changingAPlacedBarrelInvalidatesOldPickupAndKeepsLatestPayloadAfterRestart() throws Exception {
        var file = Files.createTempDirectory("station-custody").resolve("journal.yml");
        var journal = new TrophyJournal(file, 10);
        var prepared = entry();
        var placed = prepared.placed();
        journal.reserve(prepared);
        journal.replace(prepared, placed);
        var filled = journal.updateItem(placed, java.util.Base64.getEncoder().encodeToString(new byte[]{42}));
        assertThrows(IllegalStateException.class, () -> journal.replace(placed, placed.returning(placed.owner())));
        var restored = new TrophyJournal(file, 10);
        assertEquals(filled, restored.at(placed.cell()));
        restored.replace(filled, filled.returning(filled.owner()));
        assertEquals(filled.item(), restored.entries().get(filled.id()).item());
    }
    @Test public void abortBeforeConsumptionAndReturnAfterConsumptionAreDifferentDurableStates()throws Exception {
        var file=Files.createTempDirectory("trophy").resolve("data.yml");var journal=new TrophyJournal(file,20);var entry=entry();journal.reserve(entry);journal.remove(entry);assertTrue(journal.entries().isEmpty());
        journal.reserve(entry);journal.replace(entry,entry.returning(entry.owner()));assertEquals(Phase.RETURNING,new TrophyJournal(file,20).entries().get(entry.id()).phase());
        assertNotEquals(entry.placeReceipt(),entry.returnReceipt());
    }
    @Test public void activeLimitAndInvalidOwnershipTransitionsFailClosed()throws Exception {
        var journal=new TrophyJournal(Files.createTempDirectory("trophy").resolve("data.yml"),1);var e=entry();journal.reserve(e);
        assertThrows(IllegalStateException.class,()->journal.reserve(new Entry(UUID.randomUUID(),e.owner(),new Cell("minecraft:devworld",9,2,3),0,"YWJj",Phase.PREPARED)));
        assertThrows(IllegalStateException.class,()->journal.replace(e,new Entry(e.id(),UUID.randomUUID(),e.cell(),e.yaw(),e.item(),Phase.PLACED)));
        assertThrows(IllegalArgumentException.class,()->new Entry(e.id(),e.owner(),e.cell(),45,e.item(),Phase.PREPARED));
    }
    @Test public void legacyFloorJournalKeepsYawAndMigratesWithoutChangingCustody()throws Exception {
        var file=Files.createTempDirectory("trophy").resolve("data.yml");var e=entry();var y=new org.bukkit.configuration.file.YamlConfiguration();y.set("schema-version",1);String p="entries."+e.id()+".";y.set(p+"owner",e.owner().toString());y.set(p+"world",e.cell().world());y.set(p+"x",e.cell().x());y.set(p+"y",e.cell().y());y.set(p+"z",e.cell().z());y.set(p+"yaw",e.yaw());y.set(p+"item",e.item());y.set(p+"phase","PLACED");Files.writeString(file,y.saveToString());
        var journal=new TrophyJournal(file,20);var restored=journal.at(e.cell());assertEquals(Face.UP,restored.face());assertEquals(e.yaw(),restored.yaw());assertEquals(e.item(),restored.item());journal.replace(restored,restored.returning(e.owner()));assertEquals(Face.UP,new TrophyJournal(file,20).entries().get(e.id()).face());assertEquals(6,org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file.toFile()).getInt("schema-version"));
    }
    @Test public void allSixFacesPersistAndCannotChangeDuringCustodyTransfer()throws Exception {
        for(var face:Face.values()){
            var file=Files.createTempDirectory("trophy-face").resolve("data.yml");var journal=new TrophyJournal(file,20);var old=entry();var e=new Entry(old.id(),old.owner(),old.cell(),old.yaw(),face,old.item(),old.phase());journal.reserve(e);journal.replace(e,e.placed());var restored=new TrophyJournal(file,20).at(e.cell());assertEquals(face,restored.face());assertEquals(face,restored.returning(e.owner()).face());
            var wrong=new Entry(e.id(),e.owner(),e.cell(),e.yaw(),face==Face.UP?Face.DOWN:Face.UP,e.item(),Phase.RETURNING);assertThrows(IllegalStateException.class,()->journal.replace(restored,wrong));
        }
    }
    @Test public void wideSignReservesEveryCellAndRestoresAcrossChunkBoundaries()throws Exception {
        for(int width:new int[]{3,5})for(int yaw:new int[]{0,90,180,270}){
            var file=Files.createTempDirectory("sign").resolve("data.yml");var journal=new TrophyJournal(file,20);
            var e=new Entry(UUID.randomUUID(),UUID.randomUUID(),new Cell("minecraft:devworld",15,80,15),yaw,Face.SOUTH,"YWJj",Phase.PREPARED,width);
            journal.reserve(e);assertEquals(width,e.cells().size());assertTrue(e.cells().contains(e.cell()));
            for(var cell:e.cells()){
                assertEquals(e,new TrophyJournal(file,20).at(cell));
                assertEquals(80,cell.y());if(yaw%180==0)assertEquals(15,cell.z());else assertEquals(15,cell.x());
                var overlap=new Entry(UUID.randomUUID(),e.owner(),cell,yaw,e.item(),Phase.PREPARED);
                assertThrows(IllegalStateException.class,()->journal.reserve(overlap));
            }
            journal.replace(e,e.placed());var placed=new TrophyJournal(file,20).at(e.cell());assertEquals(width,placed.width());
            var changed=new Entry(e.id(),e.owner(),e.cell(),yaw,e.face(),e.item(),Phase.RETURNING,1);
            assertThrows(IllegalStateException.class,()->journal.replace(placed,changed));
            journal.replace(placed,placed.returning(e.owner()));for(var cell:e.cells())assertNull(journal.at(cell));
        }
    }
    @Test public void schemaTwoSingleBlockRecordsKeepTheirFootprint()throws Exception {
        var file=Files.createTempDirectory("old-decoration").resolve("data.yml");var journal=new TrophyJournal(file,20);var e=entry();journal.reserve(e);
        var yaml=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file.toFile());yaml.set("schema-version",2);yaml.set("entries."+e.id()+".width",null);Files.writeString(file,yaml.saveToString());
        var restored=new TrophyJournal(file,20).at(e.cell());assertEquals(1,restored.width());assertEquals(List.of(e.cell()),restored.cells());
    }
    @Test public void tallSignsReserveEveryLevelAndRejectFootprintChanges()throws Exception {
        var file=Files.createTempDirectory("tall-sign").resolve("data.yml");
        var journal=new TrophyJournal(file,20);
        var e=new Entry(UUID.randomUUID(),UUID.randomUUID(),new Cell("minecraft:devworld",15,80,15),90,Face.SOUTH,"YWJj",Phase.PREPARED,1,4);
        journal.reserve(e);
        assertEquals(List.of(80,81,82,83),e.cells().stream().map(Cell::y).toList());
        for(var cell:e.cells()) {
            assertEquals(e,new TrophyJournal(file,20).at(cell));
            var overlap=new Entry(UUID.randomUUID(),e.owner(),cell,0,e.item(),Phase.PREPARED);
            assertThrows(IllegalStateException.class,()->journal.reserve(overlap));
        }
        journal.replace(e,e.placed());
        var placed=new TrophyJournal(file,20).at(e.cell());
        var changed=new Entry(e.id(),e.owner(),e.cell(),e.yaw(),e.face(),e.item(),Phase.RETURNING,1,1);
        assertThrows(IllegalStateException.class,()->journal.replace(placed,changed));
        journal.replace(placed,placed.returning(e.owner()));
        assertEquals(4,new TrophyJournal(file,20).entries().get(e.id()).height());
        for(var cell:e.cells())assertNull(journal.at(cell));
    }
    @Test public void schemaThreeCratesKeepTheirOriginalCells()throws Exception {
        var file=Files.createTempDirectory("old-sign").resolve("data.yml");var journal=new TrophyJournal(file,20);
        var e=new Entry(UUID.randomUUID(),UUID.randomUUID(),new Cell("minecraft:devworld",15,80,15),0,Face.SOUTH,"YWJj",Phase.PREPARED,3);
        journal.reserve(e);
        var yaml=org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file.toFile());
        yaml.set("schema-version",3);yaml.set("entries."+e.id()+".height",null);Files.writeString(file,yaml.saveToString());
        assertEquals(e,new TrophyJournal(file,20).at(e.cell()));
    }
    @Test public void cannonKeepsItsSweepAcrossChunkBoundariesAndRestart() throws Exception {
        var path = Files.createTempDirectory("cannon").resolve("journal.yml");
        var journal = new TrophyJournal(path, 20);
        var anchor = new Cell("minecraft:devworld", 16, 80, 0);
        var e = new Entry(UUID.randomUUID(), UUID.randomUUID(), anchor, 90, Face.UP, "YWJj", Phase.PREPARED, 2, 2, 2);
        assertEquals(8, new HashSet<>(e.cells()).size());
        assertEquals(4, e.cells().stream().filter(e::hasCarrier).count());
        journal.reserve(e);
        journal.replace(e, e.placed());
        var restored = new TrophyJournal(path, 20);
        var placed = restored.at(anchor);
        for (var cell : e.cells()) {
            assertEquals(placed, restored.at(cell));
            assertEquals(cell.y() == anchor.y(), placed.hasCarrier(cell));
            assertThrows(IllegalStateException.class, () -> restored.reserve(
                    new Entry(UUID.randomUUID(), UUID.randomUUID(), cell, 0, "YWJj", Phase.PREPARED)));
        }
        restored.replace(placed, placed.returning(e.owner()));
        for (var cell : e.cells()) assertNull(restored.at(cell));
    }

    @Test public void schemaFourBarrelsKeepTheirTwoCellColumn() throws Exception {
        var path = Files.createTempDirectory("old-barrel").resolve("journal.yml");
        var e = new Entry(UUID.randomUUID(), UUID.randomUUID(), new Cell("minecraft:devworld", 0, 5, 0),
                0, Face.UP, "YWJj", Phase.PREPARED, 1, 2);
        new TrophyJournal(path, 20).reserve(e);
        var yaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(path.toFile());
        yaml.set("schema-version", 4);
        yaml.set("entries." + e.id() + ".depth", null);
        Files.writeString(path, yaml.saveToString());
        var restored = new TrophyJournal(path, 20).at(e.cell());
        assertEquals(e, restored);
        assertEquals(2, restored.cells().stream().filter(restored::hasCarrier).count());
    }

    @Test public void destroyedCannonCannotBeRefundedOrRemoveItsReplacementAfterRestart() throws Exception {
        var path = Files.createTempDirectory("cannon-loss").resolve("journal.yml");
        var journal = new TrophyJournal(path, 20);
        var point = new Cell("minecraft:devworld", 16, 80, 0);
        var old = new Entry(UUID.randomUUID(), UUID.randomUUID(), point, 90, Face.UP, "YWJj", Phase.PREPARED, 2, 2, 2);
        journal.reserve(old);
        var placed = old.placed();
        journal.replace(old, placed);
        journal.replace(placed, placed.destroyed());

        var restored = new TrophyJournal(path, 20);
        var destroyed = restored.entries().get(old.id());
        assertEquals(Phase.DESTROYED, destroyed.phase());
        assertEquals(4, destroyed.cells().stream().filter(destroyed::hasCarrier)
                .map(c -> List.of(c.x() >> 4, c.z() >> 4)).distinct().count());
        for (var cell : destroyed.cells()) assertNull(restored.at(cell));
        assertThrows(IllegalStateException.class, () -> restored.replace(destroyed, destroyed.returning(old.owner())));
        assertThrows(IllegalStateException.class, () -> restored.returnCannon(placed, old.owner(), old.item()));
        var replacement = new Entry(UUID.randomUUID(), UUID.randomUUID(), point, 0, Face.UP, "YWJj", Phase.PREPARED, 2, 2, 2);
        restored.reserve(replacement);
        restored.remove(destroyed);
        var cleaned = new TrophyJournal(path, 20);
        for (var cell : replacement.cells()) assertEquals(replacement, cleaned.at(cell));
    }

    @Test public void packingDamagedCannonAtomicallyRetainsRecipientAndNewItemBytes() throws Exception {
        var path = Files.createTempDirectory("cannon-packing").resolve("journal.yml");
        var journal = new TrophyJournal(path, 20);
        var cannon = new Entry(UUID.randomUUID(), UUID.randomUUID(), new Cell("minecraft:devworld", 0, 70, 0),
                0, Face.UP, "YWJj", Phase.PREPARED, 2, 2, 2);
        journal.reserve(cannon);
        var placed = cannon.placed();
        journal.replace(cannon, placed);
        var recipient = UUID.randomUUID();
        var damagedItem = Base64.getEncoder().encodeToString(new byte[]{4, 2});
        journal.returnCannon(placed, recipient, damagedItem);
        var restored = new TrophyJournal(path, 20);
        var pending = restored.entries().get(placed.id());
        assertEquals(Phase.RETURNING, pending.phase());
        assertEquals(recipient, pending.owner());
        assertEquals(damagedItem, pending.item());
        assertThrows(IllegalStateException.class, () -> restored.returnCannon(placed, recipient, cannon.item()));
        assertThrows(IllegalStateException.class, () -> restored.replace(placed, placed.destroyed()));
        restored.remove(pending);
        assertTrue(new TrophyJournal(path, 20).entries().isEmpty());
    }
}
