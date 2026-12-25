package com.android.launcher66;

import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** Opaque icon and background colours, stored together for one pack on one surface. */
public record IconColors(int ink, int paper) {
    public IconColors {
        ink |= Color.BLACK;
        paper |= Color.BLACK;
    }

    public static IconColors defaults(Context c) {
        return new IconColors(IconThemes.tone(c, true), IconThemes.tone(c, false));
    }

    /** Material You's pair as it is by day or by night, whichever of them it is now. */
    static IconColors defaults(Context c, boolean night) {
        return new IconColors(IconThemes.shade(c, night), IconThemes.shade(c, !night));
    }

    long packed() { return ((long) ink << 32) | (paper & 0xffffffffL); }

    static IconColors unpack(long value) { return new IconColors((int) (value >>> 32), (int) value); }

    private static final String MODE = "colors-";

    /** How "Edit shortcut" stores this pair for one icon (ShortcutEditor). */
    String mode() { return MODE + Long.toHexString(packed()); }

    /** The pair of an icon that has one of its own; null for any other mode. */
    static IconColors ofMode(String mode) {
        if (mode == null || !mode.startsWith(MODE)) return null;
        try { return unpack(Long.parseUnsignedLong(mode.substring(MODE.length()), 16)); }
        catch (NumberFormatException damaged) { return null; }
    }

    private static Drawable mask(Drawable source) {
        if (!(source instanceof AdaptiveIconDrawable adaptive)) return null;
        if (Build.VERSION.SDK_INT >= 33 && adaptive.getMonochrome() != null) return adaptive.getMonochrome();
        return adaptive.getForeground();
    }

    /** Use the pack's line art. Tinting the whole adaptive icon would also fill its background. */
    Drawable apply(Drawable source) {
        Drawable glyph = mask(source);
        return glyph == null ? source : tinted(glyph);
    }

    /** The sign in the first colour on a ground in the second. */
    AdaptiveIconDrawable tinted(Drawable glyph) {
        glyph = glyph.mutate();
        glyph.setTintMode(PorterDuff.Mode.SRC_IN);
        glyph.setTint(ink);
        return new AdaptiveIconDrawable(new ColorDrawable(paper), glyph);
    }

    /** Each preview owns a copy, so the standard row never takes on the draft colours. */
    public List<Drawable> samples(List<Drawable> originals) {
        List<Drawable> result = new ArrayList<>(originals.size());
        for (Drawable source : originals) {
            if (source instanceof SettingsIcon) {
                result.add(new SettingsIcon(this));
                continue;
            }
            Drawable.ConstantState state = source.getConstantState();
            if (state == null || !(source instanceof AdaptiveIconDrawable)) continue;
            Drawable glyph = mask(state.newDrawable().mutate());
            if (glyph != null) result.add(tinted(glyph));
        }
        return result;
    }

    /** Retint only the private copies returned by samples(). Android batches invalidations per frame. */
    public void updateSamples(List<Drawable> samples) {
        for (Drawable sample : samples) {
            if (sample instanceof SettingsIcon settings) {
                settings.recolor(this);
            } else if (sample instanceof AdaptiveIconDrawable adaptive) {
                adaptive.getForeground().setTint(ink);
                ((ColorDrawable) adaptive.getBackground()).setColor(paper);
            }
        }
    }
}
