package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import com.android.launcher66.HomeMusicLayout.Part;
import com.android.launcher66.HomeWidgetLayout.Box;
import com.android.launcher66.settings.Keys;
import com.fyt.widget.TextSizeSearch;

import static com.android.launcher66.HomeWidgetLayout.px;

/** Only the creator's widget uses editable rectangles. Stock and the bar keep MusicWidgetSizer. */
public class HomeMusicWidget extends ViewGroup implements SharedPreferences.OnSharedPreferenceChangeListener {
    protected final HomePrefs prefs;
    private final View cover, buttons;
    private final SeekBar position;
    private final TextView title, artist;
    private final boolean editing;
    private final float fixedSize;
    private HomeWidgetLayout<Part> layout;
    private WidgetBarLines.Text lines;
    private boolean fitTitle, fitArtist;
    private Runnable renderTrack;
    protected int sourceWidth;

    public HomeMusicWidget(Context context, AttributeSet attrs) {
        this(context, attrs, false);
    }

    protected HomeMusicWidget(Context context, AttributeSet attrs, boolean editing) {
        super(context, attrs);
        this.editing = editing;
        prefs = HomePrefs.of(context);
        fixedSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18,
                context.getApplicationContext().getResources().getDisplayMetrics());
        inflate(context, R.layout.music_widget_content, this);
        cover = findViewById(R.id.iv_album_bg);
        title = findViewById(R.id.tv_musicName);
        artist = findViewById(R.id.tv_artist);
        position = findViewById(R.id.music_position);
        buttons = findViewById(R.id.music_buttons);
        findViewById(R.id.music_progress).setVisibility(GONE);
        title.setGravity(Gravity.CENTER);
        artist.setGravity(Gravity.CENTER);
        reload();
    }

    void bind(View.OnClickListener player, Runnable render) {
        DateWidgetActions.bindPlayer(this, prefs, WidgetGestures.MUSIC, player);
        renderTrack = render;
        render.run();
    }

    WidgetBarLines.Text lines() { return lines; }

    protected void edit(HomeWidgetLayout<Part> draft) {
        layout = draft;
        reload();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        prefs.registerOnSharedPreferenceChangeListener(this);
        reload();
    }

    @Override protected void onDetachedFromWindow() {
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        super.onDetachedFromWindow();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
        if (key == null || Keys.USER_LAYOUT.equals(key) || Keys.HOME_MUSIC_LINE_MODE.equals(key)
                || (!editing && Keys.HOME_MUSIC_LAYOUT.equals(key))
                || Keys.HOME_MUSIC_FIT_TITLE.equals(key) || Keys.HOME_MUSIC_FIT_ARTIST.equals(key)
                || Keys.MUSIC_ONLY_KNOWN_TEXT.equals(key)) reload();
    }

    private void reload() {
        if (!editing || layout == null) layout = new HomeMusicLayout(prefs.getString(Keys.HOME_MUSIC_LAYOUT, null));
        lines = HomeMusicLayout.lines(prefs);
        fitTitle = prefs.getBoolean(Keys.HOME_MUSIC_FIT_TITLE, true);
        fitArtist = prefs.getBoolean(Keys.HOME_MUSIC_FIT_ARTIST, true);
        cover.setVisibility(layout.shown(Part.COVER) ? VISIBLE : GONE);
        buttons.setVisibility(layout.shown(Part.BUTTONS) ? VISIBLE : GONE);
        position.setVisibility(layout.shown(Part.POSITION) ? VISIBLE : GONE);
        title.setVisibility(layout.shown(Part.TRACK) ? VISIBLE : GONE);
        artist.setVisibility(layout.shown(Part.TRACK) && !lines.oneLine() ? VISIBLE : GONE);
        if (renderTrack != null) renderTrack.run();
        if (editing) {
            String song = getResources().getString(R.string.music_name);
            String singer = getResources().getString(R.string.music_author);
            title.setText(lines.oneLine() ? MusicWidgetText.compactLine(song, singer, song,
                    lines == WidgetBarLines.Text.TITLE_ARTIST) : song);
            artist.setText(singer);
            position.setProgress(380);
        }
        requestLayout();
        invalidate();
    }

    protected final void tintControls(int positionTint, int buttonTint) {
        PositionSliderLook.tint(position, positionTint);
        for (int id : BUTTONS) ViewTint.tintBackground(findViewById(id), buttonTint);
    }

    private static final int[] BUTTONS = {R.id.music_prev, R.id.music_playpause, R.id.music_next, R.id.music_favorite};

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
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
                case POSITION -> {
                    if (measure) PositionSliderLook.size(position, Math.min(height, width));
                    int margin = width / 10;
                    place(position, x + margin, y, width - 2 * margin, height, measure);
                }
                case BUTTONS -> {
                    if (measure) {
                        int side = Math.max(1, Math.round(Math.min(height, width / 4f) * .8f));
                        for (int id : BUTTONS) {
                            View button = findViewById(id);
                            LayoutParams params = button.getLayoutParams();
                            if (params.width != side || params.height != side) {
                                params.width = params.height = side;
                                button.setLayoutParams(params);
                            }
                        }
                    }
                    place(buttons, x, y, width, height, measure);
                }
                case TRACK -> {
                    boolean both = artist.getVisibility() == VISIBLE;
                    int row = both ? height / 2 : height;
                    if (measure) {
                        float scale = sourceWidth > 0 ? (float) w / sourceWidth : 1f;
                        size(title, width, row, scale, fitTitle);
                        if (both) size(artist, width, row, scale, fitArtist);
                    }
                    boolean reverse = both && lines.artistAbove();
                    place(title, x, reverse ? y + row : y, width, row, measure);
                    if (both) place(artist, x, reverse ? y : y + row, width, row, measure);
                }
            }
        }
    }

    private void size(TextView view, int width, int height, float scale, boolean fit) {
        float size = fit ? TextSizeSearch.fit(view, width, height, .9f) : fixedSize * scale;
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
