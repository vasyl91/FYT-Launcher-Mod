package com.android.launcher66;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * "Stock layout" turns off the creator's settings, so the set of the creator's keys must not miss a row: the test
 * reads the screen's XML and compares it with {@link CreatorKeys#XML_KEYS}.
 */
class CreatorKeysTest {

    private static final String ANDROID = "http://schemas.android.com/apk/res/android";
    private static final String APP = "http://schemas.android.com/apk/res-auto";

    /** The unit tests run in the module's folder (app/); a run from the repository's root is found too. */
    private static File creatorXml() {
        File[] candidates = {
                new File("src/main/res/xml/creator_preferences.xml"),
                new File("app/src/main/res/xml/creator_preferences.xml")
        };
        for (File f : candidates) {
            if (f.isFile()) {
                return f;
            }
        }
        throw new IllegalStateException("creator_preferences.xml not found from " + new File(".").getAbsolutePath());
    }

    private static Set<String> keysInXml() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document doc = factory.newDocumentBuilder().parse(creatorXml());
        Set<String> keys = new HashSet<>();
        collect(doc.getDocumentElement(), keys);
        return keys;
    }

    private static void collect(Element element, Set<String> keys) {
        // A row's key is android:key or app:key (the PiP rows, the categories): round 36 found the PiP rows missing
        for (String namespace : new String[] {ANDROID, APP}) {
            String key = element.getAttributeNS(namespace, "key");
            if (key != null && !key.isEmpty()) {
                keys.add(key);
            }
        }
        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node instanceof Element) {
                collect((Element) node, keys);
            }
        }
    }

    @Test
    void everyKeyOfTheCreatorsScreenIsInTheSetAndTheSetHasNoOther() throws Exception {
        Set<String> xml = keysInXml();
        Set<String> missing = new HashSet<>(xml);
        missing.removeAll(CreatorKeys.XML_KEYS);
        assertTrue(missing.isEmpty(), "rows of creator_preferences.xml missing from CreatorKeys.XML_KEYS: " + missing);
        Set<String> gone = new HashSet<>(CreatorKeys.XML_KEYS);
        gone.removeAll(xml);
        assertTrue(gone.isEmpty(), "keys of CreatorKeys.XML_KEYS no longer in creator_preferences.xml: " + gone);
    }

    @Test
    void theLaunchersOwnSwitchAndOtherSettingsAreNotTheCreators() {
        assertFalse(CreatorKeys.contains("user_layout"));
        assertFalse(CreatorKeys.contains("badges_enabled"));
        assertFalse(CreatorKeys.contains(null));
        assertTrue(CreatorKeys.contains("workspace_grid_long"));
        assertTrue(CreatorKeys.contains("bar_tint_color"));
        assertTrue(CreatorKeys.contains("horizontal_bar_top"));
        assertTrue(CreatorKeys.contains("drawer_open_on_main"), "the tab creator's \"Always open the main tab\"");
        assertTrue(CreatorKeys.contains("pip_first"), "a PiP row (app:key)");
        assertTrue(CreatorKeys.contains("pip_first_package"), "the app a PiP row chose");
        assertTrue(CreatorKeys.contains("icon_shape"), "a row of the first screen the stock layout does not have");
        assertTrue(CreatorKeys.contains("openweather_api_key"), "the own OpenWeather key");
        assertTrue(CreatorKeys.contains("shortcut_style_17_label"), "a home shortcut's name from \"Edit shortcut\"");
        assertTrue(CreatorKeys.contains("drawer_style_com.example/.Main_mode"), "a drawer app's picture");
        assertFalse(CreatorKeys.contains("shortcut"), "only the editor's own keys");
        assertEquals(CreatorKeys.XML_KEYS.size() + CreatorKeys.STORED_ELSEWHERE.size()
                + CreatorKeys.FIRST_SCREEN.size(), countAll());
    }

    /**
     * Every option the order screen stores is the creator's (round 32's review: the portrait date's "hide" option was
     * missing, so "Stock layout" did not turn it off).
     */
    @Test
    void everyHideAndWidthKeyOfTheBarsElementsIsTheCreators() {
        for (BarOrder.Element e : BarOrder.Element.values()) {
            for (boolean portrait : new boolean[] {false, true}) {
                assertTrue(CreatorKeys.contains(BarOrderLayout.hideKey(e, portrait)), e + " hide, portrait " + portrait);
                assertTrue(CreatorKeys.contains(BarShares.widthKey(e, portrait)), e + " width, portrait " + portrait);
            }
        }
    }

    /** "Stock layout" has no gestures and leaves the Home button alone. */
    @Test
    void everyGestureIsTheCreators() {
        for (GestureInput input : GestureInput.values()) {
            assertTrue(CreatorKeys.contains(input.key), input + ": " + input.key);
        }
    }

    private static int countAll() {
        Set<String> all = new HashSet<>(CreatorKeys.XML_KEYS);
        all.addAll(CreatorKeys.STORED_ELSEWHERE);
        all.addAll(CreatorKeys.FIRST_SCREEN);
        return all.size();
    }
}
