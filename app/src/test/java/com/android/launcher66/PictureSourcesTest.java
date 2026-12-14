package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class PictureSourcesTest {

    @Test
    void filesAnswersBothWaysAndIsShownOnce() {
        List<String> packages = Arrays.asList("com.google.android.apps.photos", "com.google.android.documentsui",
                "com.sec.android.gallery3d", "com.google.android.documentsui");
        List<String> labels = Arrays.asList("Photos", "Files", "Gallery", "Files");
        assertEquals(Arrays.asList(0, 1, 2), PictureSources.distinct(packages, labels));
    }

    @Test
    void anAppWithTwoPickersAndTwoAppsWithOneNameAreOneTileEach() {
        assertEquals(Arrays.asList(0, 2), PictureSources.distinct(
                Arrays.asList("a.photos", "a.photos", "b.files"), Arrays.asList("Photos", "Photos albums", "Files")));
        assertEquals(Arrays.asList(0), PictureSources.distinct(
                Arrays.asList("com.android.documentsui", "com.google.android.documentsui"),
                Arrays.asList("Files", "files ")));
    }

    @Test
    void differentAppsStayAndTheOrderIsKept() {
        assertEquals(Arrays.asList(0, 1, 2), PictureSources.distinct(
                Arrays.asList("c", "a", "b"), Arrays.asList("Gallery", "Photos", "Files")));
    }
}
