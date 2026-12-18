package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.*;

import com.android.launcher66.HomeRadioLayout.Part;
import com.android.launcher66.HomeWidgetLayout.Box;

import org.junit.jupiter.api.Test;

import java.util.Random;

class HomeRadioLayoutTest {
    @Test void allSelectionsFitFiveOverlappingBoxesAndIndependentMargins() {
        Random random = new Random(91);
        for (int n = 0; n < 3000; n++) {
            HomeRadioLayout draft = new HomeRadioLayout(null);
            for (Part part : Part.values()) {
                draft.place(part, new Box(random.nextInt(5000), random.nextInt(5000),
                        5001 + random.nextInt(5000), 5001 + random.nextInt(5000)));
                if ((n & (1 << part.ordinal())) != 0) draft.show(part, false);
            }
            Box area = HomeWidgetLayout.content(random.nextInt(9), random.nextInt(9),
                    random.nextInt(9), random.nextInt(9));
            int inner = random.nextInt(9);
            draft.fit(area, inner);
            assertTrue(draft.valid(area, inner), draft::encode);
            String saved = draft.encode();
            HomeRadioLayout restored = new HomeRadioLayout(saved);
            assertEquals(saved, restored.encode());
            restored.fit(area, inner);
            assertEquals(saved, restored.encode());
        }
    }
}
