package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Point;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.android.launcher66.BarMusicLayout.Part;
import com.android.launcher66.HomeWidgetLayout.Box;
import com.android.launcher66.settings.HorizontalBarDimensions;
import com.android.launcher66.settings.Keys;
import com.fyt.widget.TextSizeSearch;

import static com.android.launcher66.HomeWidgetLayout.px;

/**
 * The inside of the bar's music widget as the user arranged it ({@link BarMusicLayout}).
 *
 * <p>The bar is built while the launcher starts (claude/STARTUP_PROTECTION.md). The owner asked for this part of it on
 * 2026-12-23, and it stays as small as it can be: without a stored arrangement the bar is built, bound and sized as
 * before, for one more read of the preferences in memory (WidgetBarLayout). With one, this view takes the place of the
 * usual inside, with the same ids, and needs neither {@link MusicWidgetSizer} nor a second layout: it sizes its children
 * while it is measured.
 */
public class BarMusicBox extends ViewGroup {
    private static final int[] BUTTONS = {R.id.music_prev_two, R.id.music_playpause_two, R.id.music_next_two,
            R.id.music_favorite_two};
    /** Previous and next above play and favorite, as in the usual layout of two rows. */
    private static final int[] TWO_ROWS = {0, 2, 1, 3};

    protected final SharedPreferences prefs;
    private final View cover;
    private final TextView title, artist;
    private final View[] cells = new View[BUTTONS.length];
    private BarMusicLayout layout;
    private WidgetBarLines.Text lines;
    private boolean oneRow, large, fitTitle, fitArtist;

    protected BarMusicBox(Context context, SharedPreferences prefs, BarMusicLayout layout, boolean oneRow) {
        super(context);
        this.prefs = prefs;
        inflate(context, R.layout.music_bar_content_free, this);
        cover = findViewById(R.id.iv_album_bg_two);
        title = findViewById(R.id.tv_musicName_two);
        artist = findViewById(R.id.tv_artist_two);
        for (int i = 0; i < BUTTONS.length; i++) cells[i] = (View) findViewById(BUTTONS[i]).getParent();
        arrange(layout, oneRow);
    }

    /** The user's arrangement in place of what {@code widget} (rl_music_two) has, or nothing where none is stored. */
    static boolean replace(ViewGroup widget, SharedPreferences prefs) {
        String stored = prefs.getString(Keys.BAR_MUSIC_LAYOUT, null);
        if (stored == null) return false;
        widget.removeAllViews();
        widget.addView(new BarMusicBox(widget.getContext(), prefs, new BarMusicLayout(stored), oneRow(prefs)),
                new ViewGroup.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        return true;
    }

    /** The user's arrangement in {@code widget}, or null where it has the usual one. */
    static BarMusicBox in(View widget) {
        return widget instanceof ViewGroup group && group.getChildAt(0) instanceof BarMusicBox box ? box : null;
    }

    /** Whether the buttons are in one row now. Below the texts they always were; the switch counts beside them. */
    public static boolean oneRow(SharedPreferences prefs) {
        boolean chosen = prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_ONE_LINE, false);
        return prefs.contains(Keys.BAR_MUSIC_LAYOUT) ? chosen
                : chosen || !prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_BESIDE, false);
    }

    /** Whether the bar shows an element of the widget. */
    public static boolean shown(SharedPreferences prefs, Part part) {
        String stored = prefs.getString(Keys.BAR_MUSIC_LAYOUT, null);
        return stored == null ? part != Part.COVER || !prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, false)
                : new BarMusicLayout(stored).shown(part);
    }

    /** The size of the widget on the bar, for the settings. */
    public static Point sizeOnBar(Context context, SharedPreferences prefs) {
        boolean portrait = portrait(context);
        int room = HorizontalBarDimensions.getBarRootWidth(HorizontalBarDimensions.resolveScreenSize(context).x);
        int width = Math.max(1, Math.round(room * WidgetBarLayout.barShares(prefs, portrait).share(BarOrder.Element.MUSIC)));
        int bar = Math.max(1, HorizontalBarDimensions.boxBarHeight(context, prefs));
        if (!portrait) return new Point(width, bar);
        // Upright its height follows from its width (custom_layout_two_user), as long as the bar has the room
        double usual = room * HorizontalBarDimensions.LEGACY_MULTIPLIER_PORTRAIT;
        return new Point(width, Math.min(bar, Math.max(1, (int) Math.round(width * PORTRAIT_RATIO * bar / usual))));
    }

    private static final float PORTRAIT_RATIO = 0.45f;

    /** The arrangement the bar has without a stored one, which the editor starts from. */
    public static BarMusicLayout usual(Context context, SharedPreferences prefs) {
        return usual(context, prefs, oneRow(prefs), prefs.getBoolean(Keys.WIDGET_BAR_NO_COVER, false));
    }

    /** The usual arrangement with these options: one row of buttons is below the texts, two rows are beside them. */
    public static BarMusicLayout usual(Context context, SharedPreferences prefs, boolean oneRow, boolean noCover) {
        Point size = sizeOnBar(context, prefs);
        boolean portrait = portrait(context);
        // The texts are those of the home screen; the settings have a scale of their own
        float density = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f,
                context.getApplicationContext().getResources().getDisplayMetrics());
        int usualWidth = MusicWidgetPlan.usualWidth(size.x,
                WidgetBarLayout.storedWidth(prefs, BarOrder.Element.MUSIC, portrait),
                WidgetBarLayout.barShares(prefs, portrait).share(BarOrder.Element.MUSIC));
        boolean large = prefs.getBoolean(Keys.WIDGET_BAR_LARGE_TEXT, false);
        boolean oneLine = WidgetBarLayout.lineText(prefs).oneLine();
        MusicWidgetPlan.Plan plan = !oneRow || WidgetBarLayout.buttonsBeside(prefs, portrait)
                ? MusicWidgetPlan.planBarWide(size.x, size.y, usualWidth, density, large, oneLine, oneRow, portrait, noCover)
                : MusicWidgetPlan.planBar(size.x, size.y, usualWidth, density, large, oneLine, noCover);
        return BarMusicLayout.of(plan, MusicWidgetPlan.barCover(size.y, usualWidth), size.x, size.y);
    }

    private static boolean portrait(Context context) {
        return context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
    }

    protected final void arrange(BarMusicLayout layout, boolean oneRow) {
        this.layout = layout;
        this.oneRow = oneRow;
        lines = WidgetBarLayout.lineText(prefs);
        large = prefs.getBoolean(Keys.WIDGET_BAR_LARGE_TEXT, false);
        fitTitle = prefs.getBoolean(Keys.BAR_MUSIC_FIT_TITLE, false);
        fitArtist = prefs.getBoolean(Keys.BAR_MUSIC_FIT_ARTIST, false);
        show(cover, layout.shown(Part.COVER));
        show(title, layout.shown(Part.TRACK));
        show(artist, layout.shown(Part.TRACK) && !lines.oneLine());
        for (View cell : cells) show(cell, layout.shown(Part.BUTTONS));
        requestLayout();
        invalidate();
    }

    private static void show(View view, boolean shown) {
        view.setVisibility(shown ? VISIBLE : GONE);
    }

    final boolean showsTrack() {
        return layout.shown(Part.TRACK);
    }

    final boolean oneLine() {
        return lines.oneLine();
    }

    final boolean titleFirst() {
        return lines == WidgetBarLines.Text.TITLE_ARTIST;
    }

    /** The texts for the settings, in the chosen arrangement. */
    protected final void sampleTexts() {
        String song = getResources().getString(R.string.music_name);
        String singer = getResources().getString(R.string.music_author);
        title.setText(oneLine() ? MusicWidgetText.compactLine(song, singer, song, titleFirst()) : song);
        artist.setText(singer);
    }

    /** The bar shows another track: only a text fitted to its area is sized again. */
    final void trackChanged() {
        if (fitTitle || fitArtist) requestLayout();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        arrange(w, h, true);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        arrange(r - l, b - t, false);
    }

    private void arrange(int w, int h, boolean measure) {
        for (Part part : Part.values()) {
            if (!layout.shown(part)) continue;
            Box box = layout.box(part);
            int x = px(box.left(), w), y = px(box.top(), h);
            int width = px(box.right(), w) - x, height = px(box.bottom(), h) - y;
            switch (part) {
                case COVER -> {
                    int side = Math.min(width, height);
                    place(cover, x + (width - side) / 2, y + (height - side) / 2, side, side, measure);
                }
                case TRACK -> track(x, y, width, height, measure);
                case BUTTONS -> buttons(x, y, width, height, measure);
            }
        }
    }

    private void track(int x, int y, int width, int height, boolean measure) {
        // "Only known track details" can leave the artist's line away: the title then has the whole area at its usual size
        boolean both = artist.getVisibility() == VISIBLE;
        int row = both ? height / 2 : height;
        if (measure) {
            float usual = Math.max(1f, BarMusicLayout.textPx(height, lines.oneLine(), large));
            size(title, width, row, usual, fitTitle);
            if (both) size(artist, width, row, usual, fitArtist);
        }
        boolean artistAbove = both && lines.artistAbove();
        place(title, x, artistAbove ? y + row : y, width, row, measure);
        if (both) place(artist, x, artistAbove ? y : y + row, width, row, measure);
    }

    private void buttons(int x, int y, int width, int height, boolean measure) {
        int columns = oneRow ? 4 : 2, rows = oneRow ? 1 : 2;
        int side = BarMusicLayout.buttonSide(width / columns, height / rows, oneRow, large);
        for (int i = 0; i < cells.length; i++) {
            View cell = cells[oneRow ? i : TWO_ROWS[i]];
            int column = i % columns, line = i / columns;
            int left = width * column / columns, right = width * (column + 1) / columns;
            int top = height * line / rows, bottom = height * (line + 1) / rows;
            if (measure) {
                View button = ((ViewGroup) cell).getChildAt(0);
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) button.getLayoutParams();
                if (params.width != side || params.height != side) {
                    params.width = params.height = side;
                    button.setLayoutParams(params);
                }
            }
            place(cell, x + left, y + top, right - left, bottom - top, measure);
        }
    }

    private static void size(TextView view, int width, int row, float usual, boolean fit) {
        float size = fit ? TextSizeSearch.fit(view, width, row, .9f) : usual;
        if (view.getTextSize() != size) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        TextUtils.TruncateAt overflow = fit ? null : TextUtils.TruncateAt.MARQUEE;
        if (view.getEllipsize() != overflow) view.setEllipsize(overflow);
    }

    private static void place(View child, int x, int y, int w, int h, boolean measure) {
        if (measure) child.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        else child.layout(x, y, x + w, y + h);
    }
}
