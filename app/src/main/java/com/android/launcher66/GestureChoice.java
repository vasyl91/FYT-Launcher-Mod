package com.android.launcher66;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Objects;

/**
 * What one gesture (or the Home button) does: an action of the launcher with its options, an app, or a shortcut of an
 * app. Immutable.
 *
 * <p>The stored value, one string per choice, so that a choice changes at once and whole:
 * <ul>
 *   <li>{@code action:<id>}, with {@code :haptic} for "Haptic feedback" and {@code :<number>} for the page of "Jump to
 *       page";</li>
 *   <li>{@code app:<component>}, the activity as {@code ComponentName.flattenToString()} writes it: one package can have
 *       several icons;</li>
 *   <li>{@code shortcut:intent:<package>:<name>:<intent>} for a shortcut an app made (ACTION_CREATE_SHORTCUT), and
 *       {@code shortcut:id:<package>:<name>:<id>} for one it publishes (LauncherApps). The parts are URL-encoded; the
 *       name is kept for the row, which then needs no question to the system.</li>
 * </ul>
 * A value this version cannot read is "None". Pure Java, so that it has a test.
 */
public final class GestureChoice {

    public enum Kind { ACTION, APP, SHORTCUT_INTENT, SHORTCUT_ID }

    public static final GestureChoice NONE = new GestureChoice(Kind.ACTION, GestureAction.NONE, null, null, null, false, 0);

    private static final String ACTION = "action:";
    private static final String APP = "app:";
    private static final String SHORTCUT_INTENT = "shortcut:intent:";
    private static final String SHORTCUT_ID = "shortcut:id:";
    private static final String HAPTIC = "haptic";

    public final Kind kind;
    /** The launcher's action; {@link GestureAction#NONE} for an app and a shortcut. */
    public final GestureAction action;
    /** The app's activity, the shortcut's intent or its id; null for an action. */
    public final String target;
    /** The package a shortcut belongs to, else null. */
    public final String owner;
    /** The shortcut's name, else null. */
    public final String name;
    /** "Haptic feedback" of an action that has it ({@link GestureAction#hasHaptic}). */
    public final boolean haptic;
    /** The page of {@link GestureAction#JUMP_TO_PAGE}, counted from 1; 0 for every other choice. */
    public final int page;

    private GestureChoice(Kind kind, GestureAction action, String target, String owner, String name, boolean haptic,
                          int page) {
        this.kind = kind;
        this.action = action;
        this.target = target;
        this.owner = owner;
        this.name = name;
        this.haptic = haptic;
        this.page = page;
    }

    /** An action with its default options: no haptic feedback, the first page. */
    public static GestureChoice action(GestureAction action) {
        return action == GestureAction.NONE ? NONE
                : new GestureChoice(Kind.ACTION, action, null, null, null, false,
                action == GestureAction.JUMP_TO_PAGE ? 1 : 0);
    }

    public static GestureChoice app(String component) {
        return component == null || component.isEmpty() ? NONE
                : new GestureChoice(Kind.APP, GestureAction.NONE, component, null, null, false, 0);
    }

    /** A shortcut an app made: the intent it gave. */
    public static GestureChoice shortcutIntent(String owner, String name, String intent) {
        return shortcut(Kind.SHORTCUT_INTENT, owner, name, intent);
    }

    /** A shortcut an app publishes. */
    public static GestureChoice shortcutId(String owner, String name, String id) {
        return shortcut(Kind.SHORTCUT_ID, owner, name, id);
    }

    private static GestureChoice shortcut(Kind kind, String owner, String name, String target) {
        if (owner == null || owner.isEmpty() || target == null || target.isEmpty()) return NONE;
        return new GestureChoice(kind, GestureAction.NONE, target, owner, name == null ? "" : name, false, 0);
    }

    /** The same action with "Haptic feedback" on or off; an action without that option stays as it is. */
    public GestureChoice withHaptic(boolean on) {
        return on == haptic || !action.hasHaptic() ? this
                : new GestureChoice(kind, action, target, owner, name, on, page);
    }

    /** "Jump to page" with another page; any other choice stays as it is. */
    public GestureChoice withPage(int number) {
        return action != GestureAction.JUMP_TO_PAGE || number < 1 || number == page ? this
                : new GestureChoice(kind, action, target, owner, name, haptic, number);
    }

    public boolean is(GestureAction other) {
        return kind == Kind.ACTION && action == other;
    }

    /** Nothing happens. */
    public boolean none() {
        return is(GestureAction.NONE);
    }

    public boolean shortcut() {
        return kind == Kind.SHORTCUT_INTENT || kind == Kind.SHORTCUT_ID;
    }

    /** The package that must be installed for the choice to work; null for an action of the launcher. */
    public String packageName() {
        if (kind == Kind.APP) {
            int slash = target.indexOf('/');
            return slash < 0 ? target : target.substring(0, slash);
        }
        return owner;
    }

    public String store() {
        switch (kind) {
            case APP: return APP + target;
            case SHORTCUT_INTENT: return SHORTCUT_INTENT + encode(owner) + ':' + encode(name) + ':' + encode(target);
            case SHORTCUT_ID: return SHORTCUT_ID + encode(owner) + ':' + encode(name) + ':' + encode(target);
            default: return ACTION + action.id + (haptic ? ":" + HAPTIC : "") + (page > 0 ? ":" + page : "");
        }
    }

    /** The choice of a stored value; {@link #NONE} for one that cannot be read. */
    public static GestureChoice parse(String stored) {
        if (stored == null) return NONE;
        if (stored.startsWith(APP)) return app(stored.substring(APP.length()));
        if (stored.startsWith(SHORTCUT_INTENT)) {
            return parseShortcut(Kind.SHORTCUT_INTENT, stored.substring(SHORTCUT_INTENT.length()));
        }
        if (stored.startsWith(SHORTCUT_ID)) return parseShortcut(Kind.SHORTCUT_ID, stored.substring(SHORTCUT_ID.length()));
        if (!stored.startsWith(ACTION)) return NONE;
        String[] parts = stored.substring(ACTION.length()).split(":");
        GestureChoice choice = action(GestureAction.of(parts[0]));
        for (int i = 1; i < parts.length; i++) {
            choice = HAPTIC.equals(parts[i]) ? choice.withHaptic(true) : choice.withPage(number(parts[i]));
        }
        return choice;
    }

    private static GestureChoice parseShortcut(Kind kind, String parts) {
        String[] part = parts.split(":", -1);
        if (part.length != 3) return NONE;
        String owner = decode(part[0]), name = decode(part[1]), target = decode(part[2]);
        return name == null ? NONE : shortcut(kind, owner, name, target);
    }

    private static int number(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String encode(String part) {
        try {
            return URLEncoder.encode(part, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);   // every Java has UTF-8
        }
    }

    /** null for a part that is not URL-encoded text. */
    private static String decode(String part) {
        try {
            return URLDecoder.decode(part, "UTF-8");
        } catch (UnsupportedEncodingException | IllegalArgumentException e) {
            return null;
        }
    }

    @Override public boolean equals(Object o) {
        return o instanceof GestureChoice other && kind == other.kind && action == other.action
                && haptic == other.haptic && page == other.page && Objects.equals(target, other.target)
                && Objects.equals(owner, other.owner) && Objects.equals(name, other.name);
    }

    @Override public int hashCode() {
        return Objects.hash(kind, action, target, owner, name, haptic, page);
    }

    /** For the log: the kind of the choice and whose it is, not the intent of a shortcut. */
    @Override public String toString() {
        return shortcut() ? "shortcut of " + owner : store();
    }
}
