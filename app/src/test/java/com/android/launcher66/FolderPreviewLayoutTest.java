package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.FolderPreviewLayout.Place;

import org.junit.jupiter.api.Test;

class FolderPreviewLayoutTest {

    @Test
    void anUnknownOrMissingLayoutIsTheStack() {
        assertSame(FolderPreviewLayout.STACK, FolderPreviewLayout.of(null));
        assertSame(FolderPreviewLayout.STACK, FolderPreviewLayout.of("spiral"));
        for (FolderPreviewLayout layout : FolderPreviewLayout.values()) {
            assertSame(layout, FolderPreviewLayout.of(layout.id));
        }
    }

    @Test
    void everyLayoutKeepsAllItsIconsInTheBody() {
        for (FolderPreviewLayout layout : FolderPreviewLayout.values()) {
            for (int apps = 0; apps <= 12; apps++) {
                Place[] places = layout.places(apps);
                assertEquals(Math.min(apps, layout.count), places.length, layout.id);
                for (Place place : places) {
                    assertTrue(place.left() >= 0.03f && place.top() >= 0.03f, layout + " " + place);
                    assertTrue(place.right() <= 0.97f && place.bottom() <= 0.97f, layout + " " + place);
                }
            }
        }
    }

    @Test
    void gridsAreFilledFromTheTopLeftAndDoNotOverlap() {
        for (FolderPreviewLayout layout : new FolderPreviewLayout[] {FolderPreviewLayout.GRID_4, FolderPreviewLayout.GRID_9}) {
            Place[] all = layout.places(layout.count);
            int columns = layout == FolderPreviewLayout.GRID_4 ? 2 : 3;
            assertEquals(all[0].y(), all[1].y(), 1e-4f);
            assertEquals(all[0].x(), all[columns].x(), 1e-4f);
            assertTrue(all[columns].top() > all[0].bottom());
            assertTrue(all[1].left() > all[0].right());
            // Fewer apps leave the last cells empty
            assertEquals(all[1], layout.places(2)[1]);
        }
    }

    @Test
    void aRingIsDividedByTheIconsItHas() {
        for (int apps = 2; apps <= 5; apps++) {
            Place[] places = FolderPreviewLayout.RADIAL_5.places(apps);
            assertEquals(0.5f, places[0].x(), 1e-4f);
            assertTrue(places[0].y() < 0.5f, "the first is at the top");
            float x = 0, y = 0;
            for (Place place : places) {
                x += place.x() / apps;
                y += place.y() / apps;
            }
            assertEquals(0.5f, x, 1e-4f, "no gap with " + apps);
            assertEquals(0.5f, y, 1e-4f, "no gap with " + apps);
        }
        Place[] nine = FolderPreviewLayout.RADIAL_9.places(9);
        assertEquals(new Place(0.5f, 0.5f, nine[0].size()), nine[8]);
        assertEquals(nine[7], FolderPreviewLayout.RADIAL_9.places(8)[7]);
    }

    @Test
    void theFirstAppIsTheLargestWhereTheIconsOverlap() {
        for (FolderPreviewLayout layout : new FolderPreviewLayout[] {
                FolderPreviewLayout.STACK, FolderPreviewLayout.FAN, FolderPreviewLayout.LINE}) {
            for (int apps = 1; apps <= 3; apps++) {
                Place[] places = layout.places(apps);
                float left = 1, right = 0, top = 1, bottom = 0;
                for (Place place : places) {
                    assertTrue(place.size() <= places[0].size());
                    left = Math.min(left, place.left());
                    right = Math.max(right, place.right());
                    top = Math.min(top, place.top());
                    bottom = Math.max(bottom, place.bottom());
                }
                assertEquals(0.5f, (left + right) / 2, 1e-4f, layout + " in the middle with " + apps);
                assertEquals(0.5f, (top + bottom) / 2, 1e-4f, layout + " in the middle with " + apps);
            }
        }
    }

    @Test
    void aGroupIsMadeSmallerOnlyWhereTheShapeNeedsIt() {
        float[] square = {0, 0, 1, 0, 1, 1, 0, 1};
        float[] diamond = {0.5f, 0, 1, 0.5f, 0.5f, 1, 0, 0.5f};
        for (FolderPreviewLayout layout : FolderPreviewLayout.values()) {
            Place[] places = layout.places(layout.count);
            assertEquals(1, FolderPreviewLayout.fit(places, square), 0.07f, layout.id);
            float share = FolderPreviewLayout.fit(places, diamond);
            assertTrue(share < 1 && share >= 0.4f, layout + " " + share);
            for (Place place : FolderPreviewLayout.scaled(places, share)) {
                // The middle of each side of an icon lies in the diamond |x| + |y| <= 0.5
                float x = Math.abs(place.x() - 0.5f), y = Math.abs(place.y() - 0.5f);
                assertTrue(x + y + place.size() / 2 <= 0.5f, layout + " " + place);
            }
        }
        assertEquals(1, FolderPreviewLayout.fit(FolderPreviewLayout.FAN.places(3), new float[0]), 0);
    }
}
