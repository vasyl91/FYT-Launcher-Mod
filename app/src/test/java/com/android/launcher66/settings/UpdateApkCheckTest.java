package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdateApkCheckTest {

    @TempDir
    Path dir;

    private File file(byte... bytes) throws IOException {
        return Files.write(dir.resolve("update.apk"), bytes).toFile();
    }

    @Test
    void aFileThatStartsLikeAZipIsTakenAsAnApk() throws IOException {
        assertNull(UpdateApkCheck.problem(file((byte) 'P', (byte) 'K', (byte) 3, (byte) 4, (byte) 20, (byte) 0)));
    }

    @Test
    void aMissingFileIsNamedSo() {
        assertEquals("File does not exist!", UpdateApkCheck.problem(dir.resolve("none.apk").toFile()));
        assertEquals("File does not exist!", UpdateApkCheck.problem(null));
    }

    @Test
    void anEmptyOrCutFileIsTooSmall() throws IOException {
        assertEquals("File is empty or too small!", UpdateApkCheck.problem(file()));
        assertEquals("File is empty or too small!", UpdateApkCheck.problem(file((byte) 'P', (byte) 'K', (byte) 3)));
    }

    @Test
    void aFileThatIsNoZipIsACorruptedDownload() throws IOException {
        // An HTML error page saved instead of the release asset
        assertEquals("Invalid APK file (corrupted download)",
                UpdateApkCheck.problem(file((byte) '<', (byte) 'h', (byte) 't', (byte) 'm', (byte) 'l')));
    }
}
