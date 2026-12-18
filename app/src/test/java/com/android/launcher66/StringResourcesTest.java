package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

/** Checks the grouping, coverage and format of localized Android text resources. */
class StringResourcesTest {

    private static final Pattern ARGUMENT = Pattern.compile("%(?:\\d+\\$)?(?:\\.\\d+)?[sdf]");
    private static final Map<String, String> PARENT_LOCALES = Map.of(
            "en-rGB", "", "en-rIN", "", "es-rUS", "es", "et-rEE", "et", "fr-rCA", "fr",
            "ms-rMY", "ms", "pt-rPT", "pt", "zh-rHK", "zh-rTW");

    private record Key(String type, String name) {}

    private record Resource(String file, Map<String, String> items, boolean translatable) {}

    private static Map<Key, Resource> base;
    private static final Map<String, Map<Key, Resource>> translations = new TreeMap<>();
    private static final List<String> problems = new ArrayList<>();

    @BeforeAll
    static void readAllFiles() throws Exception {
        File res = new File("src/main/res");
        if (!res.isDirectory()) {
            res = new File("app/src/main/res");
        }
        assertTrue(res.isDirectory(), "Cannot find resources from " + new File(".").getAbsolutePath());
        base = read(new File(res, "values"));
        File[] folders = res.listFiles();
        assertTrue(folders != null);
        for (File folder : folders) {
            String name = folder.getName();
            if (name.startsWith("values-") && new File(folder, "strings.xml").isFile()) {
                translations.put(name.substring("values-".length()), read(folder));
            }
        }
    }

    private static Map<Key, Resource> read(File folder) throws Exception {
        Map<Key, Resource> resources = new LinkedHashMap<>();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".xml"));
        assertTrue(files != null, "Cannot list " + folder);
        for (File file : files) {
            Document document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
            NodeList entries = document.getDocumentElement().getChildNodes();
            for (int i = 0; i < entries.getLength(); i++) {
                if (!(entries.item(i) instanceof Element entry)) {
                    continue;
                }
                String type = entry.getTagName();
                if (!List.of("string", "string-array", "plurals").contains(type)) {
                    continue;
                }
                Key key = new Key(type, entry.getAttribute("name"));
                Map<String, String> items = readItems(entry, file);
                boolean translatable = !"false".equals(entry.getAttribute("translatable"));
                if ("string-array".equals(type) && items.values().stream().allMatch(s -> s.startsWith("@string/"))) {
                    translatable = false;
                }
                if (resources.put(key, new Resource(file.getName(), items, translatable)) != null) {
                    problems.add(folder.getName() + "/" + key.name() + " is defined twice");
                }
            }
        }
        return resources;
    }

    private static Map<String, String> readItems(Element entry, File file) {
        if ("string".equals(entry.getTagName())) {
            return Map.of("", entry.getTextContent());
        }
        Map<String, String> items = new LinkedHashMap<>();
        boolean plural = "plurals".equals(entry.getTagName());
        for (Node node = entry.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element item) {
                String key = plural ? item.getAttribute("quantity") : Integer.toString(items.size());
                if (items.put(key, item.getTextContent()) != null) {
                    problems.add(file + "/" + entry.getAttribute("name") + " repeats " + key);
                }
            }
        }
        return items;
    }

    private static List<String> arguments(String text) {
        List<String> found = new ArrayList<>();
        Matcher matcher = ARGUMENT.matcher(text.replace("%%", ""));
        while (matcher.find()) {
            found.add(matcher.group());
        }
        Collections.sort(found);
        return found;
    }

    @Test
    void theLauncherHasItsFiftyNineLanguages() {
        assertEquals(58, translations.size(), "58 locale directories beside the default: " + translations.keySet());
    }

    @Test
    void noResourceIsDefinedTwice() {
        assertEquals(Collections.emptyList(), problems);
    }

    @Test
    void aTranslatedKeyUsesTheSameFileAsTheEnglishResource() {
        List<String> stray = new ArrayList<>();
        for (var language : translations.entrySet()) {
            for (var translation : language.getValue().entrySet()) {
                Resource english = base.get(translation.getKey());
                if (english == null || !english.file().equals(translation.getValue().file())) {
                    stray.add(language.getKey() + "/" + translation.getValue().file() + "/"
                            + translation.getKey().name());
                }
            }
        }
        assertEquals(Collections.emptyList(), stray);
    }

    @Test
    void eachLocaleResolvesAllTranslatableResources() {
        List<String> missing = new ArrayList<>();
        for (var language : translations.entrySet()) {
            String parent = PARENT_LOCALES.getOrDefault(language.getKey(), language.getKey());
            Map<Key, Resource> inherited = parent.isEmpty() ? base : translations.get(parent);
            for (var entry : base.entrySet()) {
                Key key = entry.getKey();
                if (entry.getValue().translatable() && !language.getValue().containsKey(key)
                        && !inherited.containsKey(key)) {
                    missing.add(language.getKey() + "/" + entry.getValue().file() + "/" + key.name());
                }
            }
        }
        assertEquals(Collections.emptyList(), missing);
    }

    @Test
    void translationsPreserveItemsAndFormatArguments() {
        List<String> wrong = new ArrayList<>();
        for (var language : translations.entrySet()) {
            for (var translation : language.getValue().entrySet()) {
                Key key = translation.getKey();
                Resource english = base.get(key);
                if (english == null) {
                    continue;
                }
                String label = language.getKey() + "/" + key.name();
                Map<String, String> items = translation.getValue().items();
                boolean plural = "plurals".equals(key.type());
                if (plural ? !items.containsKey("other") : !items.keySet().equals(english.items().keySet())) {
                    wrong.add(label + " has unexpected items " + items.keySet());
                    continue;
                }
                for (var item : items.entrySet()) {
                    String source = english.items().getOrDefault(item.getKey(), english.items().get("other"));
                    String text = item.getValue();
                    if (!source.isBlank() && text.isBlank()) {
                        wrong.add(label + "/" + item.getKey() + " is empty");
                        continue;
                    }
                    // Arabic can spell out the count in the singular or dual form.
                    List<String> localizedArguments = arguments(text);
                    boolean spelledCount = plural && "ar".equals(language.getKey())
                            && List.of("one", "two").contains(item.getKey()) && localizedArguments.isEmpty();
                    if (!spelledCount && !arguments(source).equals(localizedArguments)) {
                        wrong.add(label + "/" + item.getKey() + " has " + localizedArguments
                                + ", expected " + arguments(source));
                    }
                }
            }
        }
        assertEquals(Collections.emptyList(), wrong);
    }

    @Test
    void theArgumentsOfATextAreRead() {
        assertEquals(List.of("%1$d", "%2$s"), arguments("Page %1$d of %2$s, 100%%"));
        assertFalse(arguments("Alpha: %1$d%%").isEmpty());
        assertTrue(arguments("100%% sure").isEmpty());
    }
}
