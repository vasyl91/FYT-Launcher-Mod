package com.android.launcher66;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.launcher66.settings.HorizontalBarDimensions;
import com.android.launcher66.settings.Keys;

/**
 * The bar's music widget on the page of its settings ("Bars: Music widget"). The rule: it is what the bar shows. The bar's
 * own layouts and sizer (MusicWidgetSizer) make it at the size the widget has on the bar, and the picture is then scaled to
 * the room of the page. It is only looked at: it takes no touch and plays nothing.
 */
@SuppressLint("ViewConstructor")
public final class BarMusicPreview extends ViewGroup {
    /** The widget's height by its width in the upright layout (custom_layout_two_user), as long as the bar has the room. */
    private static final float PORTRAIT_RATIO = 0.45f;

    private final SharedPreferences prefs;
    private final boolean portrait;
    private final LinearLayout widget;
    private final int widgetWidth;
    private final int widgetHeight;

    public BarMusicPreview(Context context) {
        super(context);
        prefs = HomePrefs.of(context);
        portrait = getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;
        int room = HorizontalBarDimensions.getBarRootWidth(HorizontalBarDimensions.resolveScreenSize(context).x);
        widgetWidth = Math.max(1, Math.round(room * WidgetBarLayout.barShares(prefs, portrait).share(BarOrder.Element.MUSIC)));
        int bar = Math.max(1, HorizontalBarDimensions.boxBarHeight(context, prefs));
        double usual = room * HorizontalBarDimensions.LEGACY_MULTIPLIER_PORTRAIT;
        widgetHeight = portrait ? Math.min(bar, Math.max(1, (int) Math.round(widgetWidth * PORTRAIT_RATIO * bar / usual)))
                : bar;
        widget = new LinearLayout(launcherScale(context));
        widget.setGravity(Gravity.CENTER_VERTICAL);
        widget.setPivotX(0f);
        widget.setPivotY(0f);
        addView(widget);
        setBackground(BarBackground.horizontal(context, prefs, prefs.getBoolean(Keys.HORIZONTAL_BAR_TOP, false)));
        setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        refresh();
    }

    /** The settings have a scale of their own; the texts here are those of the home screen. */
    private static Context launcherScale(Context context) {
        Configuration home = context.getApplicationContext().getResources().getConfiguration();
        Configuration scale = new Configuration(context.getResources().getConfiguration());
        scale.densityDpi = home.densityDpi;
        scale.fontScale = home.fontScale;
        return context.createConfigurationContext(scale);
    }

    public float aspect() {
        return (float) widgetWidth / widgetHeight;
    }

    public int widgetWidth() {
        return widgetWidth;
    }

    /** The widget again with what is stored now. */
    public void refresh() {
        widget.removeAllViews();
        inflate(widget.getContext(), prefs.getBoolean(Keys.WIDGET_BAR_BUTTONS_BESIDE, false)
                ? R.layout.music_bar_content_wide : R.layout.music_bar_content, widget);
        WidgetBarLayout.arrangeLines(widget, prefs);
        int tint = WidgetStyler.barTint(prefs);
        for (int id : new int[] {R.id.music_prev_two, R.id.music_playpause_two, R.id.music_next_two,
                R.id.music_favorite_two}) {
            ViewTint.tintBackground(widget.findViewById(id), tint);
        }
        for (int id : new int[] {R.id.tv_musicName_two, R.id.tv_artist_two}) {
            ViewTint.tintText(widget.findViewById(id), tint);
        }
        texts(false);
        MusicWidgetSizer.attach(widget, true, (bar, oneLine) -> texts(oneLine));
    }

    private void texts(boolean oneLine) {
        String song = getResources().getString(R.string.music_name);
        String singer = getResources().getString(R.string.music_author);
        TextView title = widget.findViewById(R.id.tv_musicName_two);
        TextView artist = widget.findViewById(R.id.tv_artist_two);
        title.setText(oneLine ? MusicWidgetText.compactLine(song, singer, song,
                WidgetBarLayout.lineText(prefs) == WidgetBarLines.Text.TITLE_ARTIST) : song);
        artist.setText(singer);
        artist.setVisibility(oneLine ? GONE : VISIBLE);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
        widget.measure(MeasureSpec.makeMeasureSpec(widgetWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(widgetHeight, MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        widget.layout(0, 0, widgetWidth, widgetHeight);
        widget.setScaleX((r - l) / (float) widgetWidth);
        widget.setScaleY((b - t) / (float) widgetHeight);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        return false;
    }
}
