package com.android.launcher66.settings;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every dialog of the settings is built by {@link SettingsDialogs#builder} (D-78). A dialog built with a builder of its
 * own got the system's light dialog: the "Default" question of the bar's order showed white text on white on the 7862
 * (the owner, 2026-12-03). This test reads the sources of the settings and finds such a builder.
 */
class SettingsDialogsGuardTest {

    private static final Pattern OWN_BUILDER = Pattern.compile(
            "new\\s+(?:[\\w.]+\\.)?(?:AlertDialog\\.Builder|MaterialAlertDialogBuilder)\\s*\\(");

    @Test
    void everyDialogOfTheSettingsIsBuiltBySettingsDialogs() throws IOException {
        // Gradle runs the tests in the module's directory
        Path root = Paths.get("src/main/java/com/android/launcher66/settings");
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String name = file.toString().replace('\\', '/');
                // The one place that builds them
                if (!name.endsWith(".java") && !name.endsWith(".kt") || name.endsWith("/SettingsDialogs.java")) {
                    continue;
                }
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).trim();
                    if (line.startsWith("//") || line.startsWith("*") || line.startsWith("/*")) {
                        continue;
                    }
                    if (OWN_BUILDER.matcher(line).find()) {
                        found.add(name + ":" + (i + 1) + ": " + line);
                    }
                }
            }
        }
        assertTrue(found.isEmpty(), "Dialogs of the settings not built by SettingsDialogs.builder():\n"
                + String.join("\n", found));
    }
}
