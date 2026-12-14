package com.android.launcher66.settings;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

/**
 * Checks a downloaded update before it is handed to the installer: a file that is empty or does not start like a
 * ZIP archive (every APK is one) is a broken download.
 *
 * <p>The rule: it reads the file, so it runs only on the download's background thread, never on the main thread
 * (StrictMode, which stays silent in release builds too). It was called from onPostExecute() on the main thread.
 */
final class UpdateApkCheck {

    /** The first four bytes of every ZIP archive ("PK\3\4"), and so of every APK. */
    static final int ZIP_MAGIC = 0x504B0304;

    private UpdateApkCheck() {
    }

    /**
     * @return null when the file looks like an APK, otherwise the reason it is not, as the settings show it
     */
    static String problem(File apk) {
        if (apk == null || !apk.isFile()) {
            return "File does not exist!";
        }
        if (apk.length() < 4) {
            return "File is empty or too small!";
        }
        try (RandomAccessFile raf = new RandomAccessFile(apk, "r")) {
            if (raf.readInt() != ZIP_MAGIC) {
                return "Invalid APK file (corrupted download)";
            }
        } catch (IOException e) {
            return "APK validation failed: " + e.getMessage();
        }
        return null;
    }
}
