package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CreatorHintTest {

    private static final float TEXT = 20f;

    @Test
    void thePageStandsApartFromTheSentenceAndTheLinesOfTheSentenceStayTogether() {
        float[] lines = CreatorHint.baselines(3, 400f, TEXT);
        assertEquals((CreatorHint.LINE + CreatorHint.GAP) * TEXT, lines[1] - lines[0], 0.01f);
        assertEquals(CreatorHint.LINE * TEXT, lines[2] - lines[1], 0.01f);
        assertEquals(400f, (lines[0] + lines[2]) / 2f, 0.01f, "centred as one block");
    }

    @Test
    void thePageAloneStaysWhereItWas() {
        assertArrayEquals(new float[] {400f}, CreatorHint.baselines(1, 400f, TEXT), 0.01f);
    }
}
