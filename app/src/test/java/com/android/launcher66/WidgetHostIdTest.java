package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * The widget host's id (WidgetHostId): the system sends a widget's updates only to the host whose id allocated it,
 * so the id must be the one that owns the users' widgets in every start, whatever loads first (KI-75).
 */
class WidgetHostIdTest {

    private static final Pattern NEW_HOST = Pattern.compile("new\\s+(Launcher)?AppWidgetHost\\s*\\(");

    @Test
    void theIdIsTheOneTheUsersWidgetsBelongTo() {
        // Every start with the user unlocked has used 0: the provider loaded Launcher before the FYT value was set
        assertEquals(0, WidgetHostId.ID);
        assertEquals(WidgetHostId.ID, Launcher.APPWIDGET_HOST_ID);
    }

    @Test
    void everyHostTheLauncherMakesUsesTheSameId() throws IOException {
        // Gradle runs the tests in the module's directory
        Path root = Paths.get("src/main/java");
        List<String> hosts = new ArrayList<>();
        List<String> wrong = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                String name = file.toString().replace('\\', '/');
                if (!name.endsWith(".java") && !name.endsWith(".kt")) {
                    continue;
                }
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).trim();
                    if (line.startsWith("//") || line.startsWith("*") || line.startsWith("/*")
                            || !NEW_HOST.matcher(line).find()) {
                        continue;
                    }
                    hosts.add(name + ":" + (i + 1));
                    if (!line.contains("APPWIDGET_HOST_ID") && !line.contains("WidgetHostId.ID")) {
                        wrong.add(name + ":" + (i + 1) + ": " + line);
                    }
                }
            }
        }
        assertFalse(hosts.isEmpty(), "the launcher makes its widget host somewhere");
        assertTrue(wrong.isEmpty(), "A widget host with another id:\n" + String.join("\n", wrong));
    }
}
