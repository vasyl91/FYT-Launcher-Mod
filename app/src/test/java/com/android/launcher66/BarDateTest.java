package com.android.launcher66;

import static com.android.launcher66.BarDate.Part.DATE;
import static com.android.launcher66.BarDate.Part.TIME;
import static com.android.launcher66.BarDate.Part.WEEKDAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.BarDate.Part;
import com.android.launcher66.settings.Keys;

import org.junit.jupiter.api.Test;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

class BarDateTest {
    @Test
    void existingBarsKeepTheirTwoLinesAndTimeStartsIn24HourFormat() {
        BarDate lines = new BarDate(null);
        assertEquals("date,weekday,-time", lines.encode());
        assertEquals("MM-dd", DATE.pattern(null));
        assertEquals("EEE", WEEKDAY.pattern(null));
        assertEquals("HH:mm", TIME.pattern(null));
        assertTrue(CreatorKeys.contains(Keys.BAR_DATE_WIDGET));
        assertTrue(CreatorKeys.contains(Keys.BAR_DATE_LINES));
        for (Part part : Part.values()) {
            assertTrue(CreatorKeys.contains(part.formatKey));
            assertEquals(part.pattern(null), part.pattern("invalid"));
            for (String pattern : part.patterns) {
                assertFalse(new SimpleDateFormat(part.pattern(pattern), Locale.US).format(new Date()).isEmpty());
            }
        }
    }

    @Test
    void everyOrderSurvivesEveryNonemptySelectionAndTheLastTickIsProtected() {
        for (Part first : Part.values()) {
            for (Part second : Part.values()) {
                if (first == second) continue;
                for (int mask = 1; mask < 8; mask++) {
                    BarDate lines = new BarDate(null);
                    lines.setShown(TIME, true);
                    lines.moveShown(lines.order().indexOf(first), 0);
                    lines.moveShown(lines.order().indexOf(second), 1);
                    for (Part part : Part.values()) {
                        if ((mask & (1 << part.ordinal())) == 0) assertTrue(lines.setShown(part, false));
                    }
                    BarDate restored = new BarDate(lines.encode());
                    assertEquals(first, restored.order().get(0));
                    assertEquals(second, restored.order().get(1));
                    assertEquals(lines.order(), restored.order());
                    for (Part part : Part.values()) {
                        assertEquals((mask & (1 << part.ordinal())) != 0, restored.shown(part));
                        if (restored.shown(part) && Integer.bitCount(mask) == 1) {
                            assertFalse(restored.canToggle(part));
                            assertFalse(restored.setShown(part, false));
                            assertTrue(restored.shown(part));
                        }
                    }
                }
            }
        }
    }

    @Test
    void anInvalidImportCannotDuplicateLinesOrLeaveAnEmptyWidget() {
        for (String stored : Arrays.asList("", "unknown", "-date,-time,-weekday", "weekday,weekday,other")) {
            BarDate lines = new BarDate(stored);
            assertEquals(3, lines.order().size());
            assertTrue(lines.order().containsAll(Arrays.asList(Part.values())));
            assertTrue(lines.order().stream().anyMatch(lines::shown));
        }
    }
}
