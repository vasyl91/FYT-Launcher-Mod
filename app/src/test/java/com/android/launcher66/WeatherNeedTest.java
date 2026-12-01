package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WeatherNeedTest {

    @Test
    void theBarShowsTheWeatherInTheUserLayoutWithoutHidingIt() {
        assertTrue(WeatherNeed.needed(true, false, false));
    }

    @Test
    void hidingTheWeatherOrTheUserLayoutMeansNoWeather() {
        assertFalse(WeatherNeed.needed(true, true, false));
        assertFalse(WeatherNeed.needed(false, false, false));
        assertFalse(WeatherNeed.needed(false, true, false));
    }

    @Test
    void theHotseatShowsTheWeatherWhateverTheBarDoes() {
        assertTrue(WeatherNeed.needed(false, false, true));
        assertTrue(WeatherNeed.needed(true, true, true));
    }
}
