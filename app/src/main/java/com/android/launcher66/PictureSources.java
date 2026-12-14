package com.android.launcher66;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The tiles of "Gallery app" in the shortcut editor: the apps that give a picture. Pure Java, so that it has a test.
 *
 * <p>The rule: one tile for each app. The list is every activity that answers ACTION_GET_CONTENT for a picture, then
 * the one that answers ACTION_OPEN_DOCUMENT, and Android's Files answers both (an app may also answer the first with
 * more than one activity): it was shown twice (the owner, 2026-12-14). The first of a package is kept, and so is the
 * first of a name, since two tiles with the same name and icon cannot be told apart.
 */
final class PictureSources {

    private PictureSources() {
    }

    /**
     * The indices of the sources to show, in their order.
     *
     * @param packages each source's package
     * @param labels   each source's name, as shown
     */
    static List<Integer> distinct(List<String> packages, List<? extends CharSequence> labels) {
        List<Integer> kept = new ArrayList<>();
        Set<String> seenPackages = new HashSet<>();
        Set<String> seenLabels = new HashSet<>();
        for (int i = 0; i < packages.size(); i++) {
            String pkg = packages.get(i);
            CharSequence label = i < labels.size() ? labels.get(i) : null;
            String name = label == null ? "" : label.toString().trim().toLowerCase(Locale.ROOT);
            if ((pkg != null && seenPackages.contains(pkg)) || (!name.isEmpty() && seenLabels.contains(name))) {
                continue;
            }
            if (pkg != null) {
                seenPackages.add(pkg);
            }
            if (!name.isEmpty()) {
                seenLabels.add(name);
            }
            kept.add(i);
        }
        return kept;
    }
}
