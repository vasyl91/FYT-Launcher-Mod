package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.*;

import com.android.launcher66.HomeMusicLayout.Part;
import com.android.launcher66.HomeWidgetLayout.Box;

import org.junit.jupiter.api.Test;

import java.util.Random;

class HomeMusicLayoutTest {
    @Test void allSelectionsFitEvenWithFourOverlappingBoxes() {
        Random random = new Random(91);
        for (int n = 0; n < 3000; n++) {
            HomeMusicLayout draft = new HomeMusicLayout(null);
            for (Part part : Part.values()) {
                draft.place(part, new Box(random.nextInt(5000), random.nextInt(5000),
                        5001 + random.nextInt(5000), 5001 + random.nextInt(5000)));
                if ((n & (1 << part.ordinal())) != 0) draft.show(part, false);
            }
            int x = random.nextInt(9), y = random.nextInt(9), inner = random.nextInt(9);
            draft.fit(x, y, inner);
            assertTrue(draft.valid(x, y, inner), draft::encode);
            String saved = draft.encode();
            HomeMusicLayout restored = new HomeMusicLayout(saved);
            assertEquals(saved, restored.encode());
            restored.fit(x, y, inner);
            assertEquals(saved, restored.encode());
        }
    }
}
