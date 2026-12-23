package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.BarWeather.Part;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

class BarWeatherTest {
    private static final EnumSet<Part> NONE = EnumSet.noneOf(Part.class);

    @Test
    void theDefaultIsTheLayoutTheBarHasWithoutTheUsersOrder() {
        List<BarWeather.Row> rows = new BarWeather(null).rows(true, NONE);
        assertEquals(3, rows.size());
        assertEquals(List.of(Part.ICON), rows.get(0).parts());
        assertEquals(List.of(Part.CONDITIONS), rows.get(1).parts());
        assertEquals(List.of(Part.CITY, Part.TEMPERATURE), rows.get(2).parts());
        // The shares of custom_layout_two_user: 40, 25 and 25 percent with four equal gaps
        assertEquals(.4f, rows.get(0).height(), 1e-4f);
        assertEquals(.25f, rows.get(1).height(), 1e-4f);
        assertEquals(.25f, rows.get(2).height(), 1e-4f);
        assertEquals(.025f, rows.get(0).top(), 1e-4f);
        assertEquals(.45f, rows.get(1).top(), 1e-4f);
        assertEquals(.725f, rows.get(2).top(), 1e-4f);
        assertEquals(.7f, BarWeather.width(rows.get(2), Part.CITY), 1e-4f);
        assertEquals(.3f, BarWeather.width(rows.get(2), Part.TEMPERATURE), 1e-4f);
    }

    @Test
    void theCityAndTheTemperatureShareARowOnlyAsNeighbours() {
        assertEquals(List.of(Part.TEMPERATURE, Part.CITY),
                new BarWeather("temperature,city,icon,conditions").rows(true, NONE).get(0).parts());
        assertEquals(4, new BarWeather("city,icon,temperature,conditions").rows(true, NONE).size());
        assertEquals(4, new BarWeather(null).rows(false, NONE).size());
        // A hidden element between them does not part them
        assertEquals(2, new BarWeather("city,-conditions,temperature,icon").rows(true, NONE).size());
        BarWeather alone = new BarWeather("icon,conditions,city,-temperature");
        BarWeather.Row last = alone.rows(true, NONE).get(2);
        assertEquals(1f, BarWeather.width(last, Part.CITY), 0f);
    }

    @Test
    void theRowsNeverLeaveTheWidgetAndAFittedTextGetsMoreOfIt() {
        for (String order : new String[] {null, "city", "temperature,conditions,-icon,city", "icon,-city,-conditions,-temperature"}) {
            for (boolean together : new boolean[] {false, true}) {
                for (EnumSet<Part> fitted : List.of(NONE, EnumSet.of(Part.CITY), EnumSet.allOf(Part.class))) {
                    float bottom = 0f, filled = 0f;
                    for (BarWeather.Row row : new BarWeather(order).rows(together, fitted)) {
                        assertTrue(row.top() > bottom);
                        bottom = row.top() + row.height();
                        filled += row.height();
                    }
                    assertTrue(bottom < 1f);
                    assertEquals(BarWeather.FILLED, filled, 1e-4f);
                }
            }
        }
        assertTrue(new BarWeather(null).rows(true, EnumSet.of(Part.CONDITIONS)).get(1).height() > .25f);
    }

    @Test
    void oneElementAlwaysStaysAndTheHiddenKeepTheirPlaces() {
        BarWeather weather = new BarWeather("icon,-conditions,city,-temperature");
        assertEquals(List.of(Part.CONDITIONS, Part.TEMPERATURE), weather.parts(false));
        weather.moveShown(0, 1);
        assertEquals("city,-conditions,icon,-temperature", weather.encode());
        assertTrue(weather.setShown(Part.CITY, false));
        assertFalse(weather.canToggle(Part.ICON));
        assertFalse(weather.setShown(Part.ICON, false));
        assertEquals(weather.encode(), new BarWeather(weather.encode()).encode());
        for (String damaged : new String[] {"", "x,y", "-icon,-conditions,-city,-temperature"}) {
            assertEquals(4, new BarWeather(damaged).parts(true).size(), damaged);
        }
    }
}
