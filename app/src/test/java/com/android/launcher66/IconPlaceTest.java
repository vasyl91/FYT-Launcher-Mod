package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class IconPlaceTest {

    private static final IconPlace.Box CELL = new IconPlace.Box(10, 20, 400, 300);

    @Test
    void aStepGoesToTheNextPlaceAndStopsAtTheEdges() {
        int centre = 4;
        assertEquals(0, IconPlace.moved(centre, -1, -1));
        assertEquals(centre, IconPlace.moved(0, 1, 1), "back by the arrow to the lower right");
        assertEquals(3, IconPlace.moved(0, 0, 1));
        assertEquals(IconPlace.TOP, IconPlace.moved(centre, 0, -1));
        assertEquals(0, IconPlace.moved(0, -1, 0));
        assertEquals(0, IconPlace.moved(0, -1, 1), "no place to the left of the first column");
        assertEquals(8, IconPlace.moved(8, 1, 1));
    }

    @Test
    void anIconWithoutItsNameReachesTheCornersAndTheMiddles() {
        assertEquals(new IconPlace.Box(10, 20, 100, 100), IconPlace.box(CELL, 100, 0, 0, 0));
        assertEquals(new IconPlace.Box(160, 20, 100, 100), IconPlace.box(CELL, 100, 0, 0, 1));
        assertEquals(new IconPlace.Box(160, 120, 100, 100), IconPlace.box(CELL, 100, 0, 0, 4));
        assertEquals(new IconPlace.Box(310, 220, 100, 100), IconPlace.box(CELL, 100, 0, 0, 8));
    }

    @Test
    void theNameBelongsToTheIconAndHasRoomForAWord() {
        IconPlace.Box box = IconPlace.box(CELL, 100, 6, 28, 8);
        assertEquals(168, box.width());
        assertEquals(100 + 6 + 42, box.height());
        assertEquals(CELL.x() + CELL.width(), box.x() + box.width());
        assertEquals(CELL.y() + CELL.height(), box.y() + box.height());
        assertEquals(200, IconPlace.box(CELL, 200, 0, 28, 0).width(), "an icon wider than the name's room");
    }

    @Test
    void aCellWithoutRoomToSpareLeavesTheIconWhereItIs() {
        IconPlace.Box small = new IconPlace.Box(0, 0, 90, 120);
        for (int place = 0; place < 9; place++) {
            assertEquals(small, IconPlace.box(small, 100, 0, 28, place));
        }
    }

    @Test
    void thePlacesOfARowOrColumnLineUp() {
        for (int place = 0; place < 9; place++) {
            IconPlace.Box box = IconPlace.box(CELL, 100, 0, 28, place);
            assertEquals(IconPlace.box(CELL, 100, 0, 28, IconPlace.column(place)).x(), box.x());
            assertEquals(IconPlace.box(CELL, 100, 0, 28, 3 * IconPlace.row(place)).y(), box.y());
            assertTrue(box.x() >= CELL.x() && box.x() + box.width() <= CELL.x() + CELL.width());
        }
    }
}
