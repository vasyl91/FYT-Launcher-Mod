package com.android.launcher66;

/** The layout settings shared by every display size. */
record DeviceProfileQuery(int rows, int columns, int iconSize, int textSize,
                          int hotseatCount, int hotseatIconSize) {}
