package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class IconCacheNotesTest {

    @Test
    void eachAppCountsOncePerReasonInTheReasonsOrder() {
        IconCacheNotes notes = new IconCacheNotes();
        notes.note(IconCacheNotes.Reason.NEW_ICON, "d/.D");
        notes.note(IconCacheNotes.Reason.NO_ENTRY, "a/.A");
        notes.note(IconCacheNotes.Reason.NO_ENTRY, "a/.A");
        notes.note(IconCacheNotes.Reason.NO_ENTRY, "b/.B");
        assertEquals("no entry 2 (a/.A, b/.B), new icon 1 (d/.D)", notes.takeReport());
    }

    @Test
    void onlyTheFirstFewAreNamed() {
        IconCacheNotes notes = new IconCacheNotes();
        for (int i = 0; i < IconCacheNotes.NAMED + 2; i++) {
            notes.note(IconCacheNotes.Reason.OTHER_INSTALL, "p" + i);
        }
        assertEquals("other install 7 (p0, p1, p2, p3, p4, ...)", notes.takeReport());
    }

    @Test
    void onDemandDecodesAreSummedBeforeRoundingAndResetForTheNextList() {
        IconCacheNotes notes = new IconCacheNotes();
        notes.onDemandDecode(600_000L);
        notes.onDemandDecode(800_000L);
        assertEquals("on-demand PNGs 2 in 1 ms", notes.takeReport());
        assertEquals("", notes.takeReport());
    }

    @Test
    void aReportStartsOver() {
        IconCacheNotes notes = new IconCacheNotes();
        notes.note(IconCacheNotes.Reason.OTHER_SIZE, "a");
        notes.takeReport();
        assertEquals("", notes.takeReport());
    }
}
