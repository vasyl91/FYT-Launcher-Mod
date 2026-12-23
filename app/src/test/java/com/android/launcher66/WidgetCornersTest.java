package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.android.launcher66.WidgetCorners.Card;
import com.android.launcher66.WidgetCorners.Kind;
import com.android.launcher66.WidgetCorners.Piece;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

/** Where a widget is rounded, by what it draws. */
class WidgetCornersTest {

    private static Piece card(int left, int top, int right, int bottom) {
        return new Piece(left, top, right, bottom, Kind.CARD);
    }

    private static Piece picture(int left, int top, int right, int bottom) {
        return new Piece(left, top, right, bottom, Kind.PICTURE);
    }

    private static Piece content(int left, int top, int right, int bottom) {
        return new Piece(left, top, right, bottom, Kind.CONTENT);
    }

    private static Card of(Piece... pieces) {
        return WidgetCorners.card(Arrays.asList(pieces));
    }

    private static void assertWhole(Card card, int left, int top, int right, int bottom) {
        assertEquals(WidgetCorners.WHOLE, card.piece());
        assertEquals(List.of(left, top, right, bottom),
                List.of(card.area().left(), card.area().top(), card.area().right(), card.area().bottom()));
    }

    @Test
    void aBackgroundIsTheCardWithWhatLiesInIt() {
        assertWhole(of(card(10, 10, 390, 190), content(30, 40, 200, 80)), 10, 10, 390, 190);
    }

    @Test
    void aPictureBehindEverythingIsTheCard() {
        assertWhole(of(picture(0, 0, 400, 200), content(30, 40, 200, 80), card(300, 150, 340, 180)), 0, 0, 400, 200);
    }

    @Test
    void aHeadAndAListMakeOneCard() {
        assertWhole(of(card(0, 0, 400, 50), content(10, 10, 100, 40), card(0, 50, 400, 300)), 0, 0, 400, 300);
    }

    @Test
    void aWidgetWithoutACardHasNoCorners() {
        assertNull(of(content(0, 0, 400, 100), content(50, 100, 350, 150)), "a clock");
        assertNull(of(picture(0, 0, 50, 50), picture(100, 0, 150, 50), picture(200, 0, 250, 50)), "a row of icons");
        assertNull(of(), "nothing yet");
        assertNull(of(card(0, 0, 0, 0)));
    }

    @Test
    void whatIsBesideTheCardIsNotCutOff() {
        Card card = of(content(0, 0, 200, 40), card(0, 50, 400, 300));
        assertEquals(1, card.piece());
        assertNull(of(content(0, 0, 400, 300), card(300, 250, 390, 290)), "only a button on a clock");
    }

    @Test
    void twoButtonsFarApartAreNoCard() {
        assertNull(of(card(0, 0, 60, 40), content(100, 50, 300, 150), card(340, 160, 400, 200)));
    }

    @Test
    void theRadiusIsTheOneSeen() {
        assertEquals(20f, WidgetCorners.inside(16, 0.8f), 0.001f);
        assertEquals(16f, WidgetCorners.inside(16, 0f), 0.001f);
    }

    @Test
    void aBackgroundGoesPastTheWidgetOnlyForASmallerRadiusAndThenFillsTheCorner() {
        assertEquals(0, WidgetCorners.spill(20f, 20));
        assertEquals(0, WidgetCorners.spill(20f, 32));
        for (int own = 1; own <= 60; own++) {
            for (int radius = 0; radius < own; radius++) {
                int spill = WidgetCorners.spill(own, radius);
                // Every point of the cut's arc lies in the background, whose own corner has moved out by the spill
                for (int degree = 0; degree <= 90; degree++) {
                    double x = radius - radius * Math.cos(Math.toRadians(degree));
                    double y = radius - radius * Math.sin(Math.toRadians(degree));
                    double dx = own - spill - x;
                    double dy = own - spill - y;
                    assertTrue(dx <= 0 || dy <= 0 || Math.hypot(dx, dy) <= own + 0.01, own + " to " + radius);
                }
            }
        }
    }
}
