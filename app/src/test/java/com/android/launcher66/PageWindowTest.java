package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Which pages of the drawer hold their icons. */
class PageWindowTest {

    private static String held(int current, int count, boolean infinite) {
        return IntStream.range(0, count).filter(i -> PageWindow.holds(i, current, count, 2, infinite))
                .mapToObj(Integer::toString).collect(Collectors.joining(" "));
    }

    @Test void theNeighboursOnEitherSide() {
        assertEquals("2 3 4 5 6", held(4, 9, false));
        assertEquals("0 1 2", held(0, 9, false));
    }

    @Test void withInfiniteScrollThePagesPastTheEndsToo() {
        assertEquals("0 1 2 7 8", held(0, 9, true));
        assertEquals("0 1 2 3 8", held(1, 9, true));
        assertEquals("2 3 4 5 6", held(4, 9, true));
        assertEquals("0 1 6 7 8", held(8, 9, true));
    }
}
