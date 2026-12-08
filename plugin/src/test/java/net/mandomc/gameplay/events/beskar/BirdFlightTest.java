package net.mandomc.gameplay.events.beskar;

import static org.junit.Assert.*;
import org.bukkit.util.Vector;
import org.junit.Test;

public class BirdFlightTest {
    @Test public void aVolleyFansOutWindsAroundTheChordAndConverges() {
        Vector start = new Vector(4, 3, -2);
        for (var offset : new Vector[]{new Vector(0, 0, 18), new Vector(0, 14, 0)}) {
            Vector end = start.clone().add(offset);
            var birds = new BirdFlight[3];
            for (int i = 0; i < birds.length; i++) {
                birds[i] = new BirdFlight(start, end, i, 0.4, 1);
                assertEquals(start, birds[i].point(0, end));
                assertEquals(end, birds[i].point(65, end));
            }
            for (int tick = 5; tick < 16; tick++)
                for (int a = 0; a < birds.length; a++)
                    assertTrue(birds[a].point(tick,end).distance(birds[(a+1)%3].point(tick,end)) > 0.65);
            var right = new Vector(1,0,0);
            double early = birds[0].point(2,end).subtract(start).dot(right);
            double later = birds[0].point(10,end).subtract(start).dot(right);
            assertTrue("trail circles the target chord", early * later < 0);
        }
    }

    @Test public void neighboringTrailsSeparateWithoutSpeedingUpAlongTheChord() {
        Vector point = new Vector(0.1,0,2), neighbor = new Vector(0,0,2);
        var bird = new BirdFlight(new Vector(), new Vector(0,0,12), 0, 0, 1);
        bird.separate(point, neighbor, new Vector(0,0,1));
        assertTrue(point.getX() > 0.4);
        assertEquals(2, point.getZ(), 0.0001);
        Vector crossing = neighbor.clone();
        bird.separate(crossing, neighbor, new Vector(0,0,1));
        assertTrue(crossing.distance(neighbor) > 0.4);
    }
}
