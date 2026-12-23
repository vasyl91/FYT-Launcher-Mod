package com.android.launcher66.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import com.android.launcher66.Launcher;
import com.android.launcher66.LauncherApplication;
import com.android.launcher66.PageIndicatorGeometry;
import com.android.launcher66.PageIndicatorGeometry.Align;
import com.android.launcher66.PageIndicatorLook;
import com.android.launcher66.PageIndicatorPainter;
import com.android.launcher66.R;

/**
 * The screen of the page indicator's place: its container as a rectangle over the whole width, with the indicator in it as
 * the home screen shows it, for as many pages as the home screen has.
 *
 * <p>The rules (the owner, 2026-12-23), as in the twin for the statistics (DrawViewAppStats) unless they say otherwise:
 * <ul>
 *   <li>A drag and the two arrows move the container up and down, inside the part of the screen that is free.</li>
 *   <li>A double tap on it moves the indicator inside it: from the middle to the top edge, to the bottom edge and to the
 *       middle again.</li>
 *   <li>A double tap anywhere else hides the strip of the controls, or shows it. It starts hidden where the container
 *       would lie under it.</li>
 *   <li>Everything is stored at once; Confirm says so.</li>
 *   <li>A container that is lower than a finger can grab is grabbed from a little above and below it too.</li>
 * </ul>
 */
@SuppressLint("ViewConstructor")
final class PageIndicatorCanvas extends View implements View.OnClickListener {

    private static final int BACKGROUND = 0xFF8C8B8B;
    private static final int HINT = 0xFFCCCCCC;
    /** The statistics' rectangle in their own screen. */
    private static final int CONTAINER = 0x800CA7F5;
    private static final float GRAB_DP = 48f;
    /** Without a home screen to ask (the settings can be opened before it). */
    private static final int SAMPLE_PAGES = 3;

    private final SharedPreferences prefs;
    /** The whole creator screen: its padding keeps it clear of the system bars. */
    private final View root;
    private final View controls;
    private final Point screen = LauncherApplication.getRealScreenSize();
    private final PageIndicatorPainter painter;
    private final GestureDetector gestures;
    private final Paint fill = new Paint();
    private final Paint border = new Paint();
    private final Paint numbers = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint hint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final int slop;
    private final int[] location = new int[2];
    private StaticLayout hintLines;

    private PageIndicatorLook look;
    private Align align;
    /** The container on the screen. */
    private int top;
    private int height;
    private int pages = SAMPLE_PAGES;
    private int page = 1;
    private boolean placed;

    /** The pointer that holds the container, -1 without one, and where it went down. */
    private int pointer = -1;
    private float downY;
    private int downTop;
    private boolean dragging;

    PageIndicatorCanvas(Context context, SharedPreferences prefs, View root) {
        super(context);
        this.prefs = prefs;
        this.root = root;
        controls = root.findViewById(R.id.creator_bar);
        painter = new PageIndicatorPainter(context);
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
        fill.setColor(CONTAINER);
        border.setColor(Color.BLACK);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(2f);
        int text = SettingsActivity.adaptiveNameTextSize;
        numbers.setColor(Color.BLACK);
        numbers.setTextSize(Math.max(10f, text * 0.6f));
        numbers.setShadowLayer(2, 1, 1, Color.WHITE);
        hint.setColor(HINT);
        hint.setTextSize(text * 1.2f);
        hint.setShadowLayer(2, 1, 1, Color.WHITE);
        setContentDescription(context.getString(R.string.page_indicator_hint));
        gestures = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent event) {
                if (grabs(event.getY())) turnAlign();
                else controls.setVisibility(controls.getVisibility() == VISIBLE ? GONE : VISIBLE);
                return true;
            }
        });
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null && launcher.getWorkspace() != null && launcher.getWorkspace().getChildCount() > 0) {
            pages = launcher.getWorkspace().getChildCount();
            page = Math.max(0, Math.min(pages - 1, launcher.getWorkspace().getCurrentPage()));
        }
        reload();
        top = look.top(context, prefs, screen);
    }

    /** What is stored may have changed: the colour, from its picker. */
    void reload() {
        look = PageIndicatorLook.of(getContext(), prefs);
        align = look.align;
        height = look.containerHeight(screen);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        String text = getContext().getString(R.string.page_indicator_hint);
        String hidden = CreatorHiddenBarHint.text(getContext());
        if (hidden != null) text += "\n" + hidden;
        hintLines = StaticLayout.Builder.obtain(text, 0, text.length(), hint, Math.max(1, Math.round(w * 0.9f)))
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.1f).build();
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (placed || getHeight() == 0) return;
        placed = true;
        getLocationOnScreen(location);
        // Held to the room between the system bars, which a place on the home screen may have been left in
        int room = root.getHeight() - root.getPaddingTop() - root.getPaddingBottom();
        top = held(top, location[1] + room);
        if (top + height > location[1] + getHeight()) post(() -> controls.setVisibility(GONE));
    }

    private int held(int wanted, int bottom) {
        return Math.max(location[1], Math.min(bottom - height, wanted));
    }

    /** The container's top in this view. */
    private int shownTop() {
        getLocationOnScreen(location);
        return top - location[1];
    }

    private boolean grabs(float y) {
        float half = Math.max(height, GRAB_DP * getResources().getDisplayMetrics().density) / 2f;
        return Math.abs(y - (shownTop() + height / 2f)) <= half;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(BACKGROUND);
        int saved = canvas.save();
        // The middle of the screen, whether the strip of the controls is shown or not
        int y = shownTop();
        canvas.translate((getWidth() - hintLines.getWidth()) / 2f, screen.y / 2f - location[1] - hintLines.getHeight() / 2f);
        hintLines.draw(canvas);
        canvas.restoreToCount(saved);

        canvas.drawRect(0f, y, getWidth(), y + height, fill);
        canvas.drawRect(1f, y, getWidth() - 1f, y + height, border);
        canvas.save();
        // The screen's own width and margins, also where a system bar stands beside this view
        canvas.translate(-location[0], y);
        painter.draw(canvas, look, look.geometry(screen, pages), page, false, height, align);
        canvas.restoreToCount(saved);

        // Beside the container and not in it, where they would lie over the line
        float pad = 4f * getResources().getDisplayMetrics().density;
        canvas.drawText(String.valueOf(top), pad, y - pad, numbers);
        canvas.drawText(String.valueOf(top + height), pad, y + height + numbers.getTextSize(), numbers);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        gestures.onTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (grabs(event.getY())) {
                    pointer = event.getPointerId(0);
                    downY = event.getY();
                    downTop = top;
                    dragging = false;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                int index = pointer < 0 ? -1 : event.findPointerIndex(pointer);
                if (index < 0) break;
                float way = event.getY(index) - downY;
                if (!dragging && Math.abs(way) > slop) {
                    dragging = true;
                    // From here on, so that the container does not jump by the way that showed the drag
                    downY += Math.signum(way) * slop;
                    way = event.getY(index) - downY;
                }
                if (dragging) move(downTop + Math.round(way));
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (event.getPointerId(event.getActionIndex()) == pointer) release();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                release();
                break;
            default:
                break;
        }
        return true;
    }

    private void release() {
        if (dragging) store();
        pointer = -1;
        dragging = false;
    }

    /** @return whether there was room to move */
    private boolean move(int wanted) {
        getLocationOnScreen(location);
        // A container the strip of the controls was shown over again stays there, and only leaves it upwards
        int next = held(wanted, Math.max(location[1] + getHeight(), top + height));
        if (next == top) return false;
        top = next;
        invalidate();
        return true;
    }

    private void turnAlign() {
        align = align.next();
        prefs.edit().putInt(Keys.PAGE_INDICATOR_ALIGN, align.ordinal()).apply();
        invalidate();
    }

    private void store() {
        prefs.edit().putFloat(Keys.PAGE_INDICATOR_PLACE, PageIndicatorGeometry.share(top, screen.y, height)).apply();
    }

    @Override
    public void onClick(View view) {
        int id = view.getId();
        if (id == R.id.stats_up || id == R.id.stats_down) {
            if (move(top + (id == R.id.stats_up ? -1 : 1))) store();
        } else if (id == R.id.confirm_layout) {
            store();
            SettingsDialogs.showToast(getContext(), getContext().getString(R.string.layout_set));
        }
    }
}
