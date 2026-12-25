package com.android.launcher66;

import android.graphics.Bitmap;

/** Where the finished pictures of one icon in one shape are kept for the next start (IconPackDiskCache, IconSet). */
interface IconFrame {
    /** The picture, ready to be drawn, or null. Called for every drawing: it only looks into memory. */
    Bitmap get(String shape, int size);

    /** A picture that was made because there was none. It reads and writes no file here. */
    void remember(String shape, Bitmap bitmap);
}
