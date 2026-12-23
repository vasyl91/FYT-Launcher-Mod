package com.android.launcher66.settings;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.preference.PreferenceManager;

import com.android.launcher66.R;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DrawViewAppStats extends View implements View.OnClickListener {

    // Core
    private final SharedPreferences sharedPrefs;
    private WeakReference<Context> mContextWeakRef;
    private Helpers helpers;
    private Handler mHandler = new Handler(Looper.getMainLooper());
    private Runnable mInvalidateRunnable = () -> invalidate();

    // Rectangles
    private final List<RectangleConfig> rectangleConfigs = new ArrayList<>();
    private final Map<String, Paint> rectanglePaints = new HashMap<>();
    private final Map<String, Integer[]> rectangleBallIds = new HashMap<>();

    // Points
    private final Point[] point = new Point[400];
    private int nextBallId = 0;

    // UI
    private GestureDetector gestureDetector;
    private TextView rectangleName;
    private AlertDialog alertDialog;
    private final CreatorHiddenBarHint hiddenBarHint = new CreatorHiddenBarHint(getContext());

    // Sizing / prefs
    private final int margin;
    private final int nameTextSize;
    private float coordinatesMargin;

    // Interaction
    private String selectedWidgetKey = null;
    private String activeRectKey = null;
    private final RectangleTouchHelper touchHelper = new RectangleTouchHelper();
    private static final int NO_POINTER = -1;
    // The finger that started the drag; other fingers on the canvas are ignored.
    private int activePointerId = NO_POINTER;

    // Bounds
    private int minBorderX, minBorderY, maxBorderX, maxBorderY;
    // No bar of the launcher takes anything from this canvas: the window is shown inside other apps, on the
    // bare screen (CreatorAppStats). Its borders are the screen's, less the margin.

    private static boolean firstPip = false;
    private static boolean secondPip = false;
    private static boolean thirdPip = false;
    private static boolean fourthPip = false;

    public DrawViewAppStats(View rootView, Context context) {
        super(context);
        this.mContextWeakRef = new WeakReference<>(context);
        this.sharedPrefs = PreferenceManager.getDefaultSharedPreferences(context);
        this.margin = Integer.parseInt(sharedPrefs.getString(Keys.LAYOUT_MARGIN, "5"));
        this.nameTextSize = SettingsActivity.adaptiveNameTextSize;        

        initUi(rootView);
    }

    public DrawViewAppStats(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.mContextWeakRef = new WeakReference<>(context);
        this.sharedPrefs = PreferenceManager.getDefaultSharedPreferences(context);
        this.margin = Integer.parseInt(sharedPrefs.getString(Keys.LAYOUT_MARGIN, "5"));
        this.nameTextSize = SettingsActivity.adaptiveNameTextSize;     

        initUi(null);
    }

    public DrawViewAppStats(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        this.mContextWeakRef = new WeakReference<>(context);
        this.sharedPrefs = PreferenceManager.getDefaultSharedPreferences(context);
        this.margin = Integer.parseInt(sharedPrefs.getString(Keys.LAYOUT_MARGIN, "5"));
        this.nameTextSize = SettingsActivity.adaptiveNameTextSize;     

        initUi(null);
    }

    private Context getSafeContext() {
        return mContextWeakRef != null ? mContextWeakRef.get() : null;
    }

    public void addRectangle(String name, String key, String color, boolean shouldIntersect) {
        int minWidth = SettingsActivity.calculatedPipMinWidth;
        int minHeight = SettingsActivity.calculatedPipMinHeight;
        boolean enabled = false;

        switch (key) {
            case "appStats":
                minWidth = SettingsActivity.calculatedStatsWidth;
                minHeight = SettingsActivity.calculatedStatsHeight;
                enabled = true;
                break;
            default:
                minWidth = SettingsActivity.calculatedStatsWidth;
                minHeight = SettingsActivity.calculatedStatsHeight;
                enabled = true;
        }

        RectangleConfig config = new RectangleConfig(name, key, color, shouldIntersect, minWidth, minHeight, enabled);
        rectangleConfigs.add(config);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.parseColor(color));
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(128);
        rectanglePaints.put(key, p);

        Integer[] ballIds = new Integer[]{nextBallId++, nextBallId++, nextBallId++, nextBallId++};
        rectangleBallIds.put(key, ballIds);

        if (config.enabled) {
            initRectangle(config);
            selectedWidgetKey = key;
            updateSelectedLabel();
        }
        invalidate();
    }

    // Never returns 0, max value is 2
    private static int countEnabledPips() {
        int count = 0;
        if (firstPip) count++;
        if (secondPip) count++;
        if (thirdPip) count++;
        if (fourthPip) count++;
        return Math.min(Math.max(1, count), 2);
    }

    private void initUi(View rootView) {
        // the saved rectangle of the statistics as wide as the window is, whatever the text of its size needs
        StatsWindowSize.syncSavedRectangle(getContext(), sharedPrefs, true);
        helpers = new Helpers();
        helpers.checkAndResetIfOverlappingOnScreen(-1); 
        helpers.setUserOpenedCreator(true);
        helpers.setBarSettingsChanged(false);

        if (rootView != null) {
            rectangleName = SettingsActivity.bindCreatorControls(rootView, this);
            StatsArrows.show(rootView, true);
            View creatorBar = rootView.findViewById(R.id.creator_bar); 
            View creatorView = rootView.findViewById(R.id.creator_screen);   
            gestureDetector = new GestureDetector(getSafeContext(), new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onDoubleTap(MotionEvent event) {
                    final int X = (int) event.getX();
                    final int Y = (int) event.getY();
                    String getKey = hitTestRect(X, Y);
                    if (String.valueOf(getKey).equals("appStats")) {
                        saveStatsAndRedraw();
                        return true;
                    }
                    if (creatorBar.getVisibility() == View.VISIBLE) {
                        creatorBar.setVisibility(View.GONE); 
                    } else {
                        creatorBar.setVisibility(View.VISIBLE); 
                    }
                    return true; 
                }
            });

            creatorView.setOnTouchListener(new OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    boolean gestureHandled = gestureDetector.onTouchEvent(event);
                    if (gestureHandled) return true; 
                    return true; 
                }
            });
        }

        for (RectangleConfig cfg : rectangleConfigs) {
            if (cfg.enabled) initRectangle(cfg);
        }
    }

    private void initRectangle(RectangleConfig config) {
        int topLeftX = sharedPrefs.getInt(config.key + "TopLeftX", margin);
        int topLeftY = sharedPrefs.getInt(config.key + "TopLeftY", margin);
        int topRightX = sharedPrefs.getInt(config.key + "TopRightX", margin + config.minWidth);
        int topRightY = sharedPrefs.getInt(config.key + "TopRightY", margin);
        int bottomRightX = sharedPrefs.getInt(config.key + "BottomRightX", margin + config.minWidth);
        int bottomRightY = sharedPrefs.getInt(config.key + "BottomRightY", margin + config.minHeight);
        int bottomLeftX = sharedPrefs.getInt(config.key + "BottomLeftX", margin);
        int bottomLeftY = sharedPrefs.getInt(config.key + "BottomLeftY", margin + config.minHeight);

        int orientation = getResources().getConfiguration().orientation;
        if ((config.key).contains("pip") && !sharedPrefs.contains(config.key + "TopLeftX")) {
            if (orientation == Configuration.ORIENTATION_PORTRAIT) {
                topLeftY = margin + getMinHeight("date") + margin;
                bottomRightY = topLeftY + config.minHeight;
                topRightX = margin + config.minWidth;
                bottomRightX = topRightX;
                bottomLeftY = bottomRightY;
            }
        }

        Integer[] ids = rectangleBallIds.get(config.key);
        if (ids == null) return;

        ensurePoint(ids[0], new Point(topLeftX, topLeftY));
        ensurePoint(ids[1], new Point(topRightX, topRightY));
        ensurePoint(ids[2], new Point(bottomRightX, bottomRightY));
        ensurePoint(ids[3], new Point(bottomLeftX, bottomLeftY));
    }

    private void ensurePoint(int id, Point p) { point[id] = p; }

    private int getMinWidth(String key) {
        for (RectangleConfig c : rectangleConfigs) if (c.key.equals(key)) return c.minWidth;
        return 0;
    }

    private int getMinHeight(String key) {
        for (RectangleConfig c : rectangleConfigs) if (c.key.equals(key)) return c.minHeight;
        return 0;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        // Background
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Color.parseColor("#8c8b8b"));
        bg.setStyle(Paint.Style.FILL);
        canvas.drawPaint(bg);

        // Screen and double tap hint
        Paint hint = new Paint(Paint.ANTI_ALIAS_FLAG);
        hint.setColor(Color.parseColor("#cccccc"));
        hint.setTextSize(nameTextSize * 1.2f);
        hint.setTextAlign(Paint.Align.CENTER);
        hint.setShadowLayer(2, 1, 1, Color.WHITE);
        float centerX = getWidth() / 2f;
        float centerY = SettingsActivity.screenHeight / 2f;
        float lineHeight = hint.getTextSize() * 1.2f; 
        String centerText = getSafeContext().getString(R.string.double_tap,
                getSafeContext().getString(R.string.stats_in_app_page));
        String[] lines = centerText.split("\\n");
        float startY = centerY - ((lines.length - 1) * lineHeight / 2f);
        for (int i = 0; i < lines.length; i++) {
            canvas.drawText(lines[i], centerX, startY + (i * lineHeight), hint);
        }
        hiddenBarHint.draw(canvas, hint, startY + (lines.length - 1) * lineHeight, getWidth());

        // Draw rectangles (and glare if both opted-in and overlapping)
        for (RectangleConfig config : rectangleConfigs) {
            if (!config.enabled) continue;
            drawRectangle(canvas, config);
        }

        drawTouchHighlight(canvas);
    }

    /** Highlights the edge(s) being resized; drawn after all rectangles so none covers it. */
    private void drawTouchHighlight(Canvas canvas) {
        String key = touchHelper.getActiveKey();
        if (key == null || !touchHelper.isResizing()) return;
        Integer[] ids = rectangleBallIds.get(key);
        if (ids == null) return;
        touchHelper.drawHighlight(canvas, this, rectFromBallIds(ids[0], ids[1], ids[2], ids[3]));
    }

    private void drawRectangle(Canvas canvas, RectangleConfig config) {
        Integer[] ids = rectangleBallIds.get(config.key);
        Paint p = rectanglePaints.get(config.key);
        if (ids == null || p == null) return;

        RectF r = rectFromBallIds(ids[0], ids[1], ids[2], ids[3]);
        if (r.isEmpty()) return;

        // base fill
        canvas.drawRect(r, p);

        // red glare only when BOTH rectangles opted-in and overlap
        if (config.shouldIntersect) {
            boolean overlapsWithOptIn = false;
            for (RectangleConfig other : rectangleConfigs) {
                if (other == config || !other.enabled) continue;
                if (!other.shouldIntersect) continue;
                Integer[] oids = rectangleBallIds.get(other.key);
                if (oids == null) continue;
                RectF or = rectFromBallIds(oids[0], oids[1], oids[2], oids[3]);
                if (!or.isEmpty() && RectOverlap.overlaps(r.left, r.top, r.right, r.bottom, or.left, or.top, or.right, or.bottom)) {
                    overlapsWithOptIn = true;
                    break;
                }
            }
            if (overlapsWithOptIn) {
                Paint overlay = new Paint(Paint.ANTI_ALIAS_FLAG);
                overlay.setStyle(Paint.Style.FILL);
                overlay.setColor(Color.RED);
                overlay.setAlpha(255);
                canvas.drawRect(r, overlay);
            }
        }

        // border
        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setColor(Color.BLACK);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(2f);
        canvas.drawRect(r, border);

        // coordinates overlay
        drawCoordinates(canvas, r);

        // center label
        drawLabel(canvas, r, config.name);
    }

    private void drawLabel(Canvas canvas, RectF r, String label) {
        if (label == null) return;
        
        // Create text paint
        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setColor(Color.BLACK);
        txt.setTextSize(nameTextSize);
        txt.setShadowLayer(2, 1, 1, Color.WHITE);
        
        float textWidth = txt.measureText(label);
        float rectWidth = r.width();
        float maxTextWidth = rectWidth - (coordinatesMargin * 1.5f);
        float cx = (r.left + r.right) / 2f;
        float cy = (r.top + r.bottom) / 2f + nameTextSize / 3f;
        
        // Check if text width exceeds 60% of rectangle width
        if (textWidth > maxTextWidth) {
            // Calculate scroll parameters
            float scrollWidth = textWidth - maxTextWidth;
            float scrollProgress = (System.currentTimeMillis() % 5000) / 5000f; // 5 second cycle
            float xOffset = scrollWidth * scrollProgress;
            
            // Create clipping rectangle that is 60% of the original rectangle width, centered
            float clipLeft = cx - maxTextWidth / 2f;
            float clipRight = cx + maxTextWidth / 2f;
            RectF clipRect = new RectF(clipLeft, r.top, clipRight, r.bottom);
            
            // Clip to the 80% width area and draw scrolling text
            canvas.save();
            canvas.clipRect(clipRect);
            canvas.drawText(label, cx - textWidth / 2f - xOffset, cy, txt);
            canvas.restore();
            
            // Invalidate to trigger redraw for animation
            mHandler.postDelayed(mInvalidateRunnable, 16); // ~60 FPS
        } else {
            // Center text if it fits
            canvas.drawText(label, cx - textWidth / 2f, cy, txt);
        }
    }

    // Draw numeric coordinates around the rectangle (top, left, bottom, right)
    private void drawCoordinates(Canvas canvas, RectF r) {
        if (r == null || r.isEmpty()) return;

        // Text paint for coordinates
        Paint coordinatesText = new Paint(Paint.ANTI_ALIAS_FLAG);
        coordinatesText.setColor(Color.BLACK);
        // Slightly smaller than the name text size for readability
        float size = Math.max(10f, nameTextSize * 0.6f);
        coordinatesText.setTextSize(size);
        coordinatesText.setShadowLayer(2, 1, 1, Color.WHITE);

        // Values to display
        String topVal = String.valueOf((int) r.top);
        String leftVal = String.valueOf((int) r.left);
        String bottomVal = String.valueOf((int) r.bottom);
        String rightVal = String.valueOf((int) r.right);

        // Basic padding in dp
        float pad = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 4, getResources().getDisplayMetrics());

        // Common positions
        float cx = (r.left + r.right) / 2f;
        float midY = (r.top + r.bottom) / 2f + coordinatesText.getTextSize() / 3f; // vertical centering tweak

        // --- Top --- (centered on top edge, slightly inside)
        float topW = coordinatesText.measureText(topVal);
        canvas.drawText(topVal, cx - topW / 2f, r.top + coordinatesText.getTextSize() - pad, coordinatesText);

        // --- Bottom --- (centered on bottom edge, slightly above the border)
        float bottomW = coordinatesText.measureText(bottomVal);
        canvas.drawText(bottomVal, cx - bottomW / 2f, r.bottom - pad, coordinatesText);

        // --- Left --- (inside left edge with padding)
        float leftW = coordinatesText.measureText(leftVal);
        canvas.drawText(leftVal, r.left + pad, midY, coordinatesText);

        // --- Right --- (inside right edge with padding)
        float rightW = coordinatesText.measureText(rightVal);
        canvas.drawText(rightVal, r.right - rightW - pad, midY, coordinatesText);

        coordinatesMargin = leftW + rightW;
    }

    private RectF rectFromBallIds(int tl, int tr, int br, int bl) {
        Point ptl = (tl >= 0 && tl < point.length) ? point[tl] : null;
        Point ptr = (tr >= 0 && tr < point.length) ? point[tr] : null;
        Point pbr = (br >= 0 && br < point.length) ? point[br] : null;
        Point pbl = (bl >= 0 && bl < point.length) ? point[bl] : null;
        if (ptl == null || ptr == null || pbr == null || pbl == null) return new RectF();
        float left = Math.min(ptl.x, pbl.x);
        float right = Math.max(ptr.x, pbr.x);
        float top = Math.min(ptl.y, ptr.y);
        float bottom = Math.max(pbl.y, pbr.y);
        if (right <= left || bottom <= top) return new RectF();
        return new RectF(left, top, right, bottom);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final float x = event.getX();
        final float y = event.getY();

        if (gestureDetector != null && gestureDetector.onTouchEvent(event)) {
            return true;
        }

        minBorderX = margin;
        minBorderY = margin;
        maxBorderX = getWidth() - margin;
        maxBorderY = getHeight() - margin;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                fillTouchTargets();
                if (!touchHelper.begin(this, x, y)) {
                    return false;
                }
                activePointerId = event.getPointerId(0);
                activeRectKey = touchHelper.getActiveKey();
                selectedWidgetKey = activeRectKey;
                updateSelectedLabel();
                getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (activeRectKey == null) return false;
                // Only the finger that started the drag moves the rectangle.
                int pointerIndex = event.findPointerIndex(activePointerId);
                if (pointerIndex < 0) return true;
                final float moveX = event.getX(pointerIndex);
                final float moveY = event.getY(pointerIndex);
                Integer[] ids = rectangleBallIds.get(activeRectKey);
                if (ids == null) return false;
                RectF before = rectFromBallIds(ids[0], ids[1], ids[2], ids[3]);
                if (before.isEmpty()) return true;

                moveActiveRect(ids, before, moveX, moveY);
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                // The finger that started the drag was lifted while another one stays down: end
                // the drag here instead of letting the rectangle jump to the other finger.
                if (activeRectKey != null
                        && event.getPointerId(event.getActionIndex()) == activePointerId) {
                    finishDrag();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                finishDrag();
                return true;
            }
        }
        return super.onTouchEvent(event);
    }

    /** End of a drag: saves the layout and turns the edge highlight off. */
    private void finishDrag() {
        savePrefs();
        activeRectKey = null;
        activePointerId = NO_POINTER;
        touchHelper.end();
        getParent().requestDisallowInterceptTouchEvent(false);
        invalidate();
    }

    /**
     * Hands the enabled rectangles to the touch helper, in drawing order. The app stats window
     * is only moved by dragging; its size is set with the arrows and by double tap.
     */
    private void fillTouchTargets() {
        touchHelper.clearTargets();
        for (RectangleConfig cfg : rectangleConfigs) {
            if (!cfg.enabled) continue;
            Integer[] ids = rectangleBallIds.get(cfg.key);
            if (ids == null) continue;
            touchHelper.addTarget(cfg.key, rectFromBallIds(ids[0], ids[1], ids[2], ids[3]), false);
        }
    }

    /** Moves the grabbed rectangle with the finger, inside the margins. */
    private void moveActiveRect(Integer[] ids, RectF before, float x, float y) {
        RectF after = new RectF();
        touchHelper.move(x, y, before, minBorderX, minBorderY, maxBorderX, maxBorderY, after);
        // Out of the way of the bars by the rule of the home screen: moved, never resized
        int[] fitted = StatsBarFit.move(new int[] {Math.round(after.left), Math.round(after.top),
                Math.round(after.right), Math.round(after.bottom)},
                new int[] {minBorderX, minBorderY, maxBorderX, maxBorderY});
        int dx = fitted[0] - Math.round(before.left);
        int dy = fitted[1] - Math.round(before.top);
        if (dx == 0 && dy == 0) return;
        for (int id : ids) {
            point[id].x += dx;
            point[id].y += dy;
        }
    }

    private String hitTestRect(int x, int y) {
        for (int i = rectangleConfigs.size() - 1; i >= 0; i--) {
            RectangleConfig cfg = rectangleConfigs.get(i);
            if (!cfg.enabled) continue;
            Integer[] ids = rectangleBallIds.get(cfg.key);
            if (ids == null) continue;
            RectF r = rectFromBallIds(ids[0], ids[1], ids[2], ids[3]);
            if (!r.isEmpty() && r.contains(x, y)) return cfg.key;
        }
        return null;
    }

    private RectangleConfig getConfig(String key) {
        for (RectangleConfig c : rectangleConfigs) if (c.key.equals(key)) return c;
        return null;
    }

    @Override
    public void onClick(View v) {
        if (selectedWidgetKey == null) return;
        Integer[] ids = rectangleBallIds.get(selectedWidgetKey);
        RectangleConfig cfg = getConfig(selectedWidgetKey);
        if (ids == null || cfg == null) return;

        RectF r = rectFromBallIds(ids[0], ids[1], ids[2], ids[3]);
        if (r.isEmpty()) return;
        if (v.getId() == R.id.confirm_layout) {
            if (hasAnyIntersection()) {
                displayDialog(this::showLayoutSetToast);
            } else {
                savePrefs();
                showLayoutSetToast();
            }
            return;
        }
        RectF next = StatsArrows.step(v.getId(), r, margin, margin, getWidth() - margin, getHeight() - margin);
        if (next != null) {
            candToPoints(ids, next);
            saveAndRedraw();
        }
    }

    private void candToPoints(Integer[] ids, RectF cand) {
        point[ids[0]].x = (int) cand.left;  point[ids[0]].y = (int) cand.top;
        point[ids[1]].x = (int) cand.right; point[ids[1]].y = (int) cand.top;
        point[ids[2]].x = (int) cand.right; point[ids[2]].y = (int) cand.bottom;
        point[ids[3]].x = (int) cand.left;  point[ids[3]].y = (int) cand.bottom;
    }

    private AppCompatActivity getActivity() {
        Context context = getSafeContext();
        while (context instanceof ContextWrapper) {
            if (context instanceof AppCompatActivity) {
                return (AppCompatActivity)context;
            }
            context = ((ContextWrapper)context).getBaseContext();
        }
        return null;
    }

    @Override
    protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == View.VISIBLE) {
            //onResume() called
            if(changedView == null){
                return;
            }
            changedView.setFocusableInTouchMode(true);
            changedView.requestFocus();
            changedView.setOnKeyListener((v, keyCode, event) -> {
                if (event.getAction() == KeyEvent.ACTION_UP && keyCode == KeyEvent.KEYCODE_BACK){
                    // handle back button's click listener
                    if (hasAnyIntersection()) {
                        displayDialog(() -> getActivity().getSupportFragmentManager().beginTransaction()
                                .replace(android.R.id.content, new SettingsFragmentSecond()).commit());
                    } else {
                        savePrefs();
                        getActivity().getSupportFragmentManager().beginTransaction().replace(android.R.id.content, new SettingsFragmentSecond()).commit();
                    }
                    return true;
                }
                return false;
            });
        }
        else {
            //onPause() called
        } 
    }

    @Override
    public void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        mHandler.removeCallbacks(mInvalidateRunnable);
        if (alertDialog != null && alertDialog.isShowing()) {
            alertDialog.dismiss();
        }
        alertDialog = null;
        setOnKeyListener(null);
        mContextWeakRef = null;
    }

    private void showLayoutSetToast() {
        SettingsDialogs.showToast(getContext(), getResources().getString(R.string.layout_set));
    }

    /** Same rule and same choice as the creator of the pages (DrawViewScreen.displayDialog()). */
    private void displayDialog(final Runnable afterFit) {
        AlertDialog.Builder builder = SettingsDialogs.builder(getSafeContext());
        builder.setTitle(getSafeContext().getString(R.string.overlapping));
        builder.setMessage(getSafeContext().getString(R.string.overlap_fit_message));
        builder.setPositiveButton(getSafeContext().getString(R.string.proceed_and_fit), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                savePrefs();
                helpers.checkAndResetIfOverlappingOnScreen(-1);
                for (RectangleConfig cfg : rectangleConfigs) {
                    if (cfg.enabled) {
                        initRectangle(cfg);
                    }
                }
                invalidate();
                afterFit.run();
            }
        });
        builder.setNegativeButton(getSafeContext().getString(R.string.dismiss), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                dialog.dismiss();
            }
        });

        alertDialog = builder.create();
        alertDialog.show();
        Button negativeButton = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 80, 0);
        negativeButton.setLayoutParams(params);
    }

    private void saveAndRedraw() { savePrefs(); invalidate(); }

    private void saveStatsAndRedraw() { 
        int statsWidthSelector = sharedPrefs.getInt(Keys.APP_STATS_WIDTH_SELECTOR, 0);
        if (statsWidthSelector == 0) {
            statsWidthSelector = 1;
        } else if (statsWidthSelector == 1) {
            statsWidthSelector = 2;
        } else if (statsWidthSelector == 2) {
            statsWidthSelector = 0;
        }
        saveStatsPrefs(statsWidthSelector); 
        invalidate(); 
    }

    private void updateSelectedLabel() {
        RectangleConfig cfg = getConfig(selectedWidgetKey);
        if (cfg != null && rectangleName != null) rectangleName.setText(cfg.name);
    }

    private void savePrefs() {
        SharedPreferences.Editor e = sharedPrefs.edit();
        for (RectangleConfig cfg : rectangleConfigs) {
            if (!cfg.enabled) continue;
            Integer[] ids = rectangleBallIds.get(cfg.key);
            if (ids == null) continue;
            e.putInt(cfg.key + "TopLeftX", point[ids[0]].x);
            e.putInt(cfg.key + "TopLeftY", point[ids[0]].y);
            e.putInt(cfg.key + "TopRightX", point[ids[1]].x);
            e.putInt(cfg.key + "TopRightY", point[ids[1]].y);
            e.putInt(cfg.key + "BottomRightX", point[ids[2]].x);
            e.putInt(cfg.key + "BottomRightY", point[ids[2]].y);
            e.putInt(cfg.key + "BottomLeftX", point[ids[3]].x);
            e.putInt(cfg.key + "BottomLeftY", point[ids[3]].y);
        }
        e.apply();
    }

    private void saveStatsPrefs(int widthSelector) {
        SharedPreferences.Editor e = sharedPrefs.edit();

        // Screen width and allowed width considering margins
        int screenWidth = android.content.res.Resources.getSystem().getDisplayMetrics().widthPixels;
        int allowedWidth = Math.max(0, screenWidth - 2 * margin);

        // The share of the screen of the size, longer where its widest text needs it: the window on the screen has the
        // same width, and the font is the same in the three sizes
        int desiredWidth = StatsWindowSize.widthFor(getContext(), widthSelector, SettingsActivity.calculatedStatsWidth,
                screenWidth, margin);

        // Clamp desired width to not exceed available space
        if (desiredWidth > allowedWidth) desiredWidth = allowedWidth;

        // For each rectangle config, adjust the stats rectangle and save coordinates
        for (RectangleConfig cfg : rectangleConfigs) {
            if (!cfg.key.equals("appStats")) continue;
            if (!cfg.enabled) continue;
            Integer[] ids = rectangleBallIds.get(cfg.key);
            if (ids == null || ids.length < 4) continue;

            // Current center X of the rectangle (use top-left and top-right)
            int curLeftX = point[ids[0]].x;
            int curRightX = point[ids[1]].x;
            int centerX = (curLeftX + curRightX) / 2;

            // Compute new left/right ensuring margins
            int newLeft = centerX - desiredWidth / 2;
            int newRight = newLeft + desiredWidth;

            if (newLeft < margin) {
                newLeft = margin;
                newRight = newLeft + desiredWidth;
            }
            if (newRight > screenWidth - margin) {
                newRight = screenWidth - margin;
                newLeft = newRight - desiredWidth;
                if (newLeft < margin) { // final safety clamp if desiredWidth > allowedWidth
                    newLeft = margin;
                }
            }

            // Assign adjusted x coordinates to all relevant corner points
            point[ids[0]].x = newLeft;   // TopLeft
            point[ids[3]].x = newLeft;   // BottomLeft
            point[ids[1]].x = newRight;  // TopRight
            point[ids[2]].x = newRight;  // BottomRight

            // Save corners to preferences (as before)
            e.putInt(cfg.key + "TopLeftX", point[ids[0]].x);
            e.putInt(cfg.key + "TopLeftY", point[ids[0]].y);
            e.putInt(cfg.key + "TopRightX", point[ids[1]].x);
            e.putInt(cfg.key + "TopRightY", point[ids[1]].y);
            e.putInt(cfg.key + "BottomRightX", point[ids[2]].x);
            e.putInt(cfg.key + "BottomRightY", point[ids[2]].y);
            e.putInt(cfg.key + "BottomLeftX", point[ids[3]].x);
            e.putInt(cfg.key + "BottomLeftY", point[ids[3]].y);
            // Save the computed width and selector
            e.putInt(Keys.APP_STATS_WIDTH, desiredWidth);
            e.putInt(Keys.APP_STATS_WIDTH_SELECTOR, widthSelector);
        }

        e.apply();
    }

    /** Returns true if any two enabled rectangles overlap (share an area: a common edge or corner is no overlap). */
    public boolean hasAnyIntersection() {
        for (int i = 0; i < rectangleConfigs.size(); i++) {
            RectangleConfig a = rectangleConfigs.get(i);
            if (!a.enabled) continue;

            Integer[] ia = rectangleBallIds.get(a.key);
            if (ia == null) continue;

            RectF ra = rectFromBallIds(ia[0], ia[1], ia[2], ia[3]);
            if (ra.isEmpty()) continue;

            for (int j = i + 1; j < rectangleConfigs.size(); j++) {
                RectangleConfig b = rectangleConfigs.get(j);
                if (!b.enabled) continue;
                if (!b.shouldIntersect) continue;

                Integer[] ib = rectangleBallIds.get(b.key);
                if (ib == null) continue;

                RectF rb = rectFromBallIds(ib[0], ib[1], ib[2], ib[3]);
                if (rb.isEmpty()) continue;

                if (RectOverlap.overlaps(ra.left, ra.top, ra.right, ra.bottom, rb.left, rb.top, rb.right, rb.bottom)) {
                    return true;
                }
            }
        }
        return false;
    }

}
