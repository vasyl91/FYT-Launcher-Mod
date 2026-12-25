package com.android.launcher66.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import com.android.launcher66.BackgroundChoice;
import com.android.launcher66.BadgePlace;
import com.android.launcher66.BadgePreview;
import com.android.launcher66.DrawerFolderLook;
import com.android.launcher66.FolderLook;
import com.android.launcher66.IconColors;
import com.android.launcher66.IconTarget;
import com.android.launcher66.PopupAppearance;
import com.android.launcher66.R;
import com.android.launcher66.ThemeAccent;

import java.util.List;

/**
 * The mark of the colour that is set, a filled circle at the end of the title of every row that sets a colour (the owner,
 * 2026-12-25).
 *
 * <p>The rules:
 * <ul>
 *   <li>The mark has the colour in use, also the default one while none was chosen: a row says what is on the screen.</li>
 *   <li>A row has no mark while there is no one colour to show: a tint that was not chosen, with which every view keeps
 *       its own colours, and a background that is a picture or none at all.</li>
 *   <li>The mark is a part of the title, joined to its last word: it goes to the next line with it, and is dimmed with
 *       the row. A thin ring in the colour of the title is round it, so that a colour like the background's is seen
 *       too.</li>
 *   <li>A row that sets a pair of colours, of the icons an icon pack does not have, has a mark for each: that of the icon
 *       and then that of its ground.</li>
 *   <li>A row of a new colour is added to {@link #sets} and {@link #of}, and its mark follows every change by itself
 *       (DimmingPreferenceAdapter).</li>
 * </ul>
 */
final class ColorMark extends ReplacementSpan {

    /** The circle's diameter and the space before it, of the size of the title's text. */
    static final float SIZE = 0.95f;
    private static final float SPACE = 0.55f;
    private static final float RING = 0.07f;

    private static final String POPUP_COLOR = "popup_color";

    final int color;

    private ColorMark(int color) {
        this.color = color;
    }

    /** Whether the row with this key sets a colour, or a background that can be one. */
    static boolean sets(@Nullable String row) {
        if (row == null) return false;
        return switch (row) {
            case ThemeAccent.KEY, Keys.WIDGETS_TINT, Keys.BAR_TINT, Keys.WORKSPACE_TEXT_COLOR, Keys.ALL_APPS_TEXT_COLOR,
                    FolderLook.TEXT_COLOR, DrawerFolderLook.TEXT_COLOR, Keys.COLOR_PICKER, POPUP_COLOR,
                    PopupAppearance.TEXT_COLOR -> true;
            default -> pair(row) != null || choiceKey(row) != null || !Keys.BADGES_COLOR.equals(row) && BadgePlace.owns(row);
        };
    }

    /** The colours the row's setting has now, almost always one; empty when it has none, or the row sets none. */
    static List<Integer> all(Context context, SharedPreferences prefs, @Nullable String row) {
        IconTarget icons = pair(row);
        if (icons != null) {
            IconColors colors = icons.missingColors(context, prefs);
            return List.of(colors.ink(), colors.paper());
        }
        Integer color = of(context, prefs, row);
        return color == null ? List.of() : List.of(color);
    }

    /** The place whose icons this row gives a pair of colours; null for any other row. */
    @Nullable
    private static IconTarget pair(@Nullable String row) {
        for (IconTarget target : IconTarget.values()) if (target.missingColorsKey.equals(row)) return target;
        return null;
    }

    /** The one colour the row's setting has now; null when it has none, or the row sets none. */
    @Nullable
    private static Integer of(Context context, SharedPreferences prefs, @Nullable String row) {
        if (!sets(row)) return null;
        String choice = choiceKey(row);
        if (choice != null) {
            String key = BackgroundChoice.colorKey(choice);
            BackgroundChoice chosen = BackgroundChoice.of(prefs.getString(choice, null), null, prefs.contains(key),
                    prefs.getInt(key, 0));
            return chosen.kind == BackgroundChoice.Kind.CUSTOM ? chosen.color : null;
        }
        for (BadgePlace place : BadgePlace.values()) {
            if (place.fillKey.equals(row)) return BadgePreview.color(context, place, false);
            if (place.numberKey.equals(row)) return BadgePreview.color(context, place, true);
        }
        return switch (row) {
            case ThemeAccent.KEY -> ThemeAccent.color(context);
            case Keys.WIDGETS_TINT -> chosen(prefs, Keys.WIDGETS_TINT_COLOR);
            case Keys.BAR_TINT -> chosen(prefs, Keys.BAR_TINT_COLOR);
            case FolderLook.TEXT_COLOR -> FolderLook.textColor(prefs, context);
            case DrawerFolderLook.TEXT_COLOR -> DrawerFolderLook.textColor(prefs);
            case Keys.COLOR_PICKER -> StatsBackgroundMigration.parse(prefs.getString("stats_color", "#FFFFFFFF"));
            case POPUP_COLOR -> prefs.getInt(row, context.getColor(R.color.dark_surface));
            case PopupAppearance.TEXT_COLOR -> PopupAppearance.textColor(prefs);
            default -> prefs.getInt(row, Color.WHITE);
        };
    }

    private static Integer chosen(SharedPreferences prefs, String key) {
        return prefs.contains(key) ? Integer.valueOf(prefs.getInt(key, 0)) : null;
    }

    /** Where the choice of the background of this row is stored; null for a row that chooses none. */
    @Nullable
    private static String choiceKey(String row) {
        return switch (row) {
            case Keys.WIDGETS_BACKGROUND -> Keys.WIDGETS_SELECTED_BACKGROUND;
            case Keys.BAR_BACKGROUND -> Keys.BAR_SELECTED_BACKGROUND;
            case Keys.VERTICAL_BAR_BACKGROUND -> Keys.VERTICAL_BAR_SELECTED_BACKGROUND;
            case Keys.STATS_BACKGROUND -> Keys.STATS_SELECTED_BACKGROUND;
            case Keys.FOLDERS_BACKGROUND -> Keys.FOLDERS_SELECTED_BACKGROUND;
            case Keys.DRAWER_FOLDERS_BACKGROUND -> Keys.DRAWER_FOLDERS_BACKGROUND;
            default -> null;
        };
    }

    /** Puts the mark at the end of a title that was just set, without one. */
    static void show(TextView title, @Nullable Integer color) {
        if (color == null) return;
        SpannableStringBuilder text = new SpannableStringBuilder(title.getText());
        // Not a space: a line could end before it, and the mark would start the next one alone
        text.append('\u2060').append('\uFFFC');
        text.setSpan(new ColorMark(color), text.length() - 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setText(text);
    }

    @Override
    public int getSize(@NonNull Paint paint, CharSequence text, int start, int end, @Nullable Paint.FontMetricsInt metrics) {
        // The line keeps the height of its text
        if (metrics != null) paint.getFontMetricsInt(metrics);
        return Math.round((SPACE + SIZE) * paint.getTextSize());
    }

    @Override
    public void draw(@NonNull Canvas canvas, CharSequence text, int start, int end, float x, int top, int baseline, int bottom,
                     @NonNull Paint paint) {
        float size = paint.getTextSize();
        float ring = Math.max(1f, RING * size);
        float radius = SIZE * size / 2f;
        Paint.FontMetrics metrics = paint.getFontMetrics();
        float centerX = x + SPACE * size + radius;
        float centerY = baseline + (metrics.ascent + metrics.descent) / 2f;
        Paint own = new Paint(Paint.ANTI_ALIAS_FLAG);
        own.setColor(color);
        canvas.drawCircle(centerX, centerY, radius - ring / 2f, own);
        own.setStyle(Paint.Style.STROKE);
        own.setStrokeWidth(ring);
        own.setColor(ColorUtils.setAlphaComponent(paint.getColor(), 0xB3));
        canvas.drawCircle(centerX, centerY, radius - ring / 2f, own);
    }
}
