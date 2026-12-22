package com.android.launcher66;

import java.text.CollationKey;
import java.text.Collator;
import java.util.HashMap;
import java.util.Locale;

/**
 * Owned first by the unlock worker, then by both sorts of one drawer load. Collation keys
 * can only be compared with keys made by the very same Collator. A cached label
 * never decides what is displayed or which installed activity is in the list.
 */
final class DrawerLabelKeys {
    private final Locale locale = Locale.getDefault();
    private final Collator collator = Collator.getInstance(locale);
    private final HashMap<String, CollationKey> keys = new HashMap<>();

    boolean current() {
        return locale.equals(Locale.getDefault());
    }

    CollationKey key(String label) {
        CollationKey key = keys.get(label);
        if (key == null) {
            key = collator.getCollationKey(label);
            keys.put(label, key);
        }
        return key;
    }

    // AppInfo may carry a different label from ResolveInfo. Use its actual
    // trimmed title and the same component tie-break as later binary searches.
    int compareApps(AppInfo a, AppInfo b) {
        int order = key(a.title.toString().trim()).compareTo(key(b.title.toString().trim()));
        return order != 0 ? order : a.componentName.compareTo(b.componentName);
    }

    int size() {
        return keys.size();
    }
}
