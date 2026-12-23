package com.android.launcher66;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableContainer;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Layout;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Lifecycle;

import com.android.launcher66.CornerFilling.Layer;
import com.android.launcher66.WidgetCorners.Card;
import com.android.launcher66.WidgetCorners.Kind;
import com.android.launcher66.WidgetCorners.Piece;
import com.android.launcher66.settings.CrashLoopGuard;
import com.android.launcher66.settings.Keys;
import com.syu.util.WindowUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Gives the widgets on the home screen's pages the corners chosen in "App widgets" (WidgetCorners has the rules).
 *
 * <p><b>The start of the launcher knows nothing of this</b> (claude/STARTUP_PROTECTION.md), as of HomePageIndicator:
 * while no radius was chosen, which is the default, nothing is made. With one, it is made in the work
 * LauncherApplication puts off until the start is over, or by the slider in the settings, and follows the activities
 * from there by itself. It looks at a widget only once the home is bound and its panes are up. No widget is made, bound
 * or measured for it, so after a start the widgets are first seen with their own corners.
 *
 * <p>From then on it looks again after each layout of the launcher's window, before that frame is drawn, because a
 * widget's app sends new content at any time. Content of the same size comes without a layout, so a widget in sight that
 * is about to be drawn again is looked at as well. A look reads the views and changes only what is not as it should be.
 *
 * <p>How a widget is rounded:
 * <ul>
 *   <li>An app's widget is cut to its card by the outline of its host view, or of the card's own view.</li>
 *   <li>A cut cannot fill a corner. So a shape that is the card itself gets the radius too, and a view that cuts itself
 *       to the card stops doing so. Where a picture has rounder corners painted into it, they are filled from its own
 *       pixels ({@link CornerFilling}).</li>
 *   <li>None of this needs a right of the system, root or Shizuku, and none would help: a widget's views are the
 *       launcher's own, drawn in its process. What an app paints into a picture is painted before it gets here.</li>
 *   <li>The launcher's own widgets are cut at their edges, and their background goes past them where its own corners are
 *       rounder ({@link SpilledBackground}).</li>
 * </ul>
 * All of it is undone when the radius is set back to the default. Main thread only.
 */
public final class HomeWidgetCorners implements Application.ActivityLifecycleCallbacks {

    private static final String TAG = "HomeWidgetCorners";

    /** The home screen stays in front this long before its widgets are looked at the first time. */
    private static final long SETTLE_MS = 500L;
    /** After a start of the launcher or of its activity: between its home being bound and up, and the first look. */
    private static final long AFTER_START_MS = 2_000L;
    /** The home is not ready: asked again after this. */
    private static final long BUSY_MS = 1_000L;
    /** After a layout once more: a widget made to fit its cells is scaled a moment later, without a layout. */
    private static final long LOOK_AGAIN_MS = 400L;

    /** The roundest corner of an app's picture that is filled, as far as half of the card goes. */
    private static final int LARGEST_CORNER_DP = 64;
    /** The colour of a corner is taken this far inside the edge, past a border. */
    private static final int BORDER_DP = 3;

    private static HomeWidgetCorners sInstance;

    private final Application mApp;
    private final SharedPreferences mPrefs;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mBegin = this::beginWhenReady;
    private final Runnable mLook = this::look;
    private final ViewTreeObserver.OnGlobalLayoutListener mLaidOut = () -> {
        look();
        lookIn(LOOK_AGAIN_MS);
    };

    private final ViewTreeObserver.OnPreDrawListener mDrawn = () -> {
        lookAtChanged();
        return true;
    };

    /** The launcher while it is resumed. */
    private Launcher mFront;
    /** A start is going on: of the process, or of a new activity. */
    private boolean mStarting;
    private long mReadySince;
    /** The launcher whose layouts are followed; null before the first look. */
    private Launcher mHost;
    private View mDecor;

    // What was changed, to be undone. Weak: the widgets' apps replace their views as they like.
    private final Map<View, Cut> mCuts = new WeakHashMap<>();
    private final Map<View, Boolean> mUncut = new WeakHashMap<>();
    private final Map<GradientDrawable, Shape> mShapes = new WeakHashMap<>();
    private final Map<LauncherAppWidgetHostView, CornerFilling> mFillings = new WeakHashMap<>();
    private final WidgetPaint mPaint = new WidgetPaint();

    private HomeWidgetCorners(Application app, boolean starting) {
        mApp = app;
        mPrefs = HomePrefs.of(app);
        mStarting = starting;
    }

    // ---------------------------------------------------------------- made and dropped

    /** From the work put off after the start of the process (LauncherApplication.runDeferredStartupWork). */
    static void start(Application app) {
        if (CrashLoopGuard.isSafeMode()) return;
        // As it is stored: with "Stock layout" nothing is rounded, and it is again once the user's layout is back
        if (HomePrefs.of(app).getAll().containsKey(Keys.WIDGET_CORNER_RADIUS)) make(app, true);
    }

    /** The radius was chosen in the settings, or set back to the default; it is stored already. */
    public static void changed(Context context) {
        if (!HomePrefs.of(context).contains(Keys.WIDGET_CORNER_RADIUS)) {
            drop();
            return;
        }
        make((Application) context.getApplicationContext(), Launcher.getLauncher() == null || !Launcher.homeBound());
    }

    /** The chosen radius in the pixels of the home screen. */
    public static int px(Context context, int dp) {
        return ItemMenuContent.dp(context.getApplicationContext(), dp);
    }

    private static void make(Application app, boolean starting) {
        if (sInstance != null) return;
        HomeWidgetCorners corners = new HomeWidgetCorners(app, starting);
        sInstance = corners;
        app.registerActivityLifecycleCallbacks(corners);
        Launcher launcher = Launcher.getLauncher();
        if (launcher != null && launcher.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
            corners.front(launcher);
        }
    }

    private static void drop() {
        HomeWidgetCorners corners = sInstance;
        if (corners == null) return;
        sInstance = null;
        corners.mApp.unregisterActivityLifecycleCallbacks(corners);
        corners.mHandler.removeCallbacksAndMessages(null);
        corners.leave();
        corners.undo();
    }

    // ---------------------------------------------------------------- the launcher comes and goes

    @Override
    public void onActivityCreated(@NonNull Activity activity, @Nullable Bundle state) {
        if (!(activity instanceof Launcher)) return;
        mStarting = true;
        mReadySince = 0L;
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
        if (activity instanceof Launcher launcher) front(launcher);
    }

    private void front(Launcher launcher) {
        mFront = launcher;
        // Back from the settings, maybe with another radius. Not here: the launcher is in the middle of its onResume()
        if (mHost == launcher) lookIn(0L);
        else beginIn(SETTLE_MS);
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
        if (mFront != activity) return;
        mFront = null;
        mHandler.removeCallbacksAndMessages(null);
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
        if (mHost == activity) leave();
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity, @NonNull Bundle state) {
    }

    private void beginIn(long delayMs) {
        mHandler.removeCallbacks(mBegin);
        mHandler.postDelayed(mBegin, delayMs);
    }

    private void lookIn(long delayMs) {
        mHandler.removeCallbacks(mLook);
        mHandler.postDelayed(mLook, delayMs);
    }

    private void beginWhenReady() {
        Launcher launcher = mFront;
        if (launcher == null || mHost == launcher) return;
        if (!Launcher.homeBound() || launcher.mWorkspace == null || !BarWindows.parentReady(launcher)
                || (mStarting && WindowUtil.isPipRebuildInProgress())) {
            mReadySince = 0L;
            beginIn(BUSY_MS);
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (mReadySince == 0L) mReadySince = now;
        long left = mStarting ? AFTER_START_MS - (now - mReadySince) : 0L;
        if (left > 0L) {
            beginIn(Math.min(left, BUSY_MS));
            return;
        }
        Looper.myQueue().addIdleHandler(() -> {
            // Anything may have happened since: another app in front, the radius set back to the default
            if (sInstance == this && mFront == launcher && mHost != launcher) begin(launcher);
            return false;
        });
    }

    private void begin(Launcher launcher) {
        leave();
        mStarting = false;
        mHost = launcher;
        mDecor = launcher.getWindow().getDecorView();
        mDecor.getViewTreeObserver().addOnGlobalLayoutListener(mLaidOut);
        mDecor.getViewTreeObserver().addOnPreDrawListener(mDrawn);
        look();
        Log.i(TAG, "The widgets' corners are followed, " + mCuts.size() + " cut");
    }

    private void leave() {
        if (mHost == null) return;
        ViewTreeObserver observer = mDecor.getViewTreeObserver();
        if (observer.isAlive()) {
            observer.removeOnGlobalLayoutListener(mLaidOut);
            observer.removeOnPreDrawListener(mDrawn);
        }
        mHost = null;
        mDecor = null;
    }

    // ---------------------------------------------------------------- a look at the widgets

    private void look() {
        if (mHost == null || mHost.mWorkspace == null) return;
        if (!Launcher.homeBound()) {
            // The pages are being made again: not a part of that either
            lookIn(BUSY_MS);
            return;
        }
        if (!mPrefs.contains(Keys.WIDGET_CORNER_RADIUS)) {
            // "Stock layout"
            undo();
            return;
        }
        int radius = radiusPx();
        for (int i = 0; i < mHost.mWorkspace.getChildCount(); i++) {
            if (!(mHost.mWorkspace.getChildAt(i) instanceof CellLayout page)) continue;
            ViewGroup items = page.getShortcutsAndWidgets();
            for (int j = 0; items != null && j < items.getChildCount(); j++) {
                View item = items.getChildAt(j);
                if (item.getWidth() <= 0 || item.getHeight() <= 0) continue;
                if (item instanceof LauncherAppWidgetHostView widget) {
                    round(widget, WidgetCorners.inside(radius, widget.getScaleToFit()));
                } else if (isOwn(item)) {
                    roundOwn(item, radius);
                }
            }
        }
    }

    private int radiusPx() {
        return px(mApp, Math.max(0, Math.min(WidgetCorners.MAX_DP,
                mPrefs.getInt(Keys.WIDGET_CORNER_RADIUS, WidgetCorners.START_DP))));
    }

    /** Before a frame: the apps' widgets in sight that changed. Out of sight they would stay "changed" in every frame. */
    private void lookAtChanged() {
        if (mHost == null || mHost.mWorkspace == null || !Launcher.homeBound()) return;
        int radius = -1;
        for (int i = 0; i < mHost.mWorkspace.getChildCount(); i++) {
            if (!(mHost.mWorkspace.getChildAt(i) instanceof CellLayout page)) continue;
            float left = page.getX() - mHost.mWorkspace.getScrollX();
            if (left >= mHost.mWorkspace.getWidth() || left + page.getWidth() <= 0) continue;
            ViewGroup items = page.getShortcutsAndWidgets();
            for (int j = 0; items != null && j < items.getChildCount(); j++) {
                if (!(items.getChildAt(j) instanceof LauncherAppWidgetHostView widget) || !widget.isDirty()
                        || widget.getWidth() <= 0 || widget.getHeight() <= 0) continue;
                if (radius < 0) {
                    if (!mPrefs.contains(Keys.WIDGET_CORNER_RADIUS)) return;
                    radius = radiusPx();
                }
                round(widget, WidgetCorners.inside(radius, widget.getScaleToFit()));
            }
        }
    }

    /** The launcher's date, music or radio. */
    private static boolean isOwn(View item) {
        int id = item.getId();
        return id == R.id.absolute_time || id == R.id.absolute_music || id == R.id.absolute_radio;
    }

    private void roundOwn(View widget, int radius) {
        Drawable background = widget.getBackground();
        if (background == null) {
            uncut(widget);
            return;
        }
        Drawable own = background instanceof SpilledBackground spilled ? spilled.getDrawable() : background;
        boolean spills = SpilledBackground.spill(own, widget.getWidth(), widget.getHeight(), radius) > 0;
        if (!spills && own != background) {
            widget.setBackground(own);
        } else if (spills && !(background instanceof SpilledBackground now && now.radiusPx() == radius)) {
            widget.setBackground(new SpilledBackground(own, radius));
        }
        cut(widget, new Rect(0, 0, widget.getWidth(), widget.getHeight()), radius);
    }

    private void round(LauncherAppWidgetHostView widget, float radius) {
        List<Piece> pieces = new ArrayList<>();
        List<Layer> layers = new ArrayList<>();
        collect(widget, new Matrix(), 1f, new RectF(0, 0, widget.getWidth(), widget.getHeight()), pieces, layers);
        Card card = WidgetCorners.card(pieces);
        View target = card == null ? null : card.piece() == WidgetCorners.WHOLE ? widget : layers.get(card.piece()).view();
        // Content of another kind than before: the cut goes with it
        for (View view : new ArrayList<>(mCuts.keySet())) {
            if (view != target && (view == widget || isInside(view, widget))) uncut(view);
        }
        if (target == null) {
            unfill(widget);
            return;
        }
        Piece area = card.area();
        if (target == widget) {
            cut(widget, new Rect(area.left(), area.top(), area.right(), area.bottom()), radius);
        } else {
            cut(target, new Rect(0, 0, target.getWidth(), target.getHeight()), radius);
        }
        shape(widget, new Matrix(), area, target, radius);
        fill(widget, pieces, layers, area, target == widget, radius);
    }

    /** The corners its app painted rounder than the radius, once the shapes among them have it. */
    private void fill(LauncherAppWidgetHostView widget, List<Piece> pieces, List<Layer> layers, Piece card,
                      boolean cut, float radius) {
        List<Layer> painted = new ArrayList<>();
        List<Object> madeFrom = new ArrayList<>(List.of(card, cut, radius));
        boolean own = false;
        for (int i = 0; i < pieces.size(); i++) {
            Layer layer = layers.get(i);
            if (layer.view() == null || pieces.get(i).kind() == Kind.CONTENT) continue;
            painted.add(layer);
            Drawable drawable = layer.picture() ? ((ImageView) layer.view()).getDrawable() : layer.view().getBackground();
            madeFrom.addAll(Arrays.asList(drawable, drawable.getCurrent(), pieces.get(i), layer.alpha(), drawable.getAlpha(),
                    layer.picture() ? ((ImageView) layer.view()).getImageTintList() : layer.view().getBackgroundTintList()));
            // A colour fills its corners, and so does a shape of the card's size: it has the radius
            own |= !(drawable instanceof ColorDrawable)
                    && !(drawable instanceof GradientDrawable shape && mShapes.containsKey(shape));
        }
        CornerFilling filling = mFillings.get(widget);
        if (filling == null) {
            if (!own) return;
            mFillings.put(widget, filling = new CornerFilling());
            widget.getOverlay().add(filling);
        }
        int side = Math.min(px(mApp, LARGEST_CORNER_DP),
                Math.min(card.right() - card.left(), card.bottom() - card.top()) / 2);
        filling.setBounds(0, 0, widget.getWidth(), widget.getHeight());
        filling.make(madeFrom, painted, new Rect(card.left(), card.top(), card.right(), card.bottom()), radius, !cut,
                own ? side : 0, px(mApp, BORDER_DP));
    }

    private void unfill(LauncherAppWidgetHostView widget) {
        CornerFilling filling = mFillings.remove(widget);
        if (filling != null) widget.getOverlay().remove(filling);
    }

    private static boolean isInside(View view, View root) {
        for (Object parent = view.getParent(); parent instanceof View up; parent = up.getParent()) {
            if (parent == root) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- what a widget draws

    /** What the view and the views in it draw, in the pixels of the widget; nothing below a background that fills a view. */
    private void collect(View view, Matrix toWidget, float alpha, RectF room, List<Piece> pieces, List<Layer> layers) {
        if (view.getVisibility() != View.VISIBLE || view.getAlpha() == 0f || view.getWidth() <= 0 || view.getHeight() <= 0) {
            return;
        }
        Rect all = new Rect(0, 0, view.getWidth(), view.getHeight());
        alpha *= view.getAlpha();
        WidgetPaint.Area filled = mPaint.background(view);
        if (filled != null) {
            add(filled.rect(), filled.kind(), new Layer(view, false, toWidget, alpha), room, pieces, layers);
            if (filled.kind() == Kind.CARD && filled.rect().contains(all)) return;
        }
        if (view instanceof ImageView image) {
            WidgetPaint.Area picture = mPaint.picture(image);
            if (picture != null) {
                add(picture.rect(), picture.kind(), new Layer(view, true, toWidget, alpha), room, pieces, layers);
            }
        } else if (view instanceof TextView text) {
            Rect area = textArea(text);
            if (area != null) add(area, Kind.CONTENT, new Layer(null, false, toWidget, alpha), room, pieces, layers);
        } else if (view instanceof ViewGroup group) {
            RectF inside = new RectF(all);
            toWidget.mapRect(inside);
            if (!inside.intersect(room)) return;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                collect(child, childMatrix(group, child, toWidget), alpha, inside, pieces, layers);
            }
        } else if (!view.willNotDraw() && view.getClass() != View.class) {
            // A plain view is a spacer or takes taps: it draws nothing but its background
            add(all, Kind.CONTENT, new Layer(null, false, toWidget, alpha), room, pieces, layers);
        }
    }

    private static Matrix childMatrix(ViewGroup parent, View child, Matrix toWidget) {
        Matrix matrix = new Matrix(toWidget);
        matrix.preTranslate(child.getLeft() - parent.getScrollX(), child.getTop() - parent.getScrollY());
        if (!child.getMatrix().isIdentity()) matrix.preConcat(child.getMatrix());
        return matrix;
    }

    private static void add(Rect area, Kind kind, Layer layer, RectF room, List<Piece> pieces, List<Layer> layers) {
        RectF seen = new RectF(area);
        layer.toWidget().mapRect(seen);
        if (!seen.intersect(room)) return;
        pieces.add(piece(seen, kind));
        layers.add(layer);
    }

    private static Piece piece(RectF area, Kind kind) {
        return new Piece(Math.round(area.left), Math.round(area.top), Math.round(area.right), Math.round(area.bottom), kind);
    }

    /** Where the text is in its view, which is often as wide as the widget; null without text. */
    private static Rect textArea(TextView view) {
        if (view.length() == 0) return null;
        Layout text = view.getLayout();
        if (text == null) return new Rect(0, 0, view.getWidth(), view.getHeight());
        float left = Float.MAX_VALUE;
        float right = 0f;
        for (int line = 0; line < text.getLineCount(); line++) {
            left = Math.min(left, text.getLineLeft(line));
            right = Math.max(right, text.getLineRight(line));
        }
        int x = view.getTotalPaddingLeft() - view.getScrollX();
        int y = view.getTotalPaddingTop() - view.getScrollY();
        Rect area = new Rect(x + (int) left, y, x + (int) Math.ceil(right), y + text.getHeight());
        return area.intersect(0, 0, view.getWidth(), view.getHeight()) ? area : null;
    }

    // ---------------------------------------------------------------- the corners

    /** The shapes and the cuts a widget has at its card already, which could be rounder than the chosen radius. */
    private void shape(View view, Matrix toWidget, Piece card, View target, float radius) {
        if (view.getWidth() <= 0 || view.getHeight() <= 0) return;
        RectF all = new RectF(0, 0, view.getWidth(), view.getHeight());
        toWidget.mapRect(all);
        Piece area = piece(all, Kind.CARD);
        if (!area.contains(card)) return;
        if (isCard(mPaint.background(view), toWidget, card)) shape(view.getBackground().mutate(), radius);
        if (view instanceof ImageView image && isCard(mPaint.picture(image), toWidget, card)) {
            shape(image.getDrawable().mutate(), radius);
        }
        if (area.near(card) && view != target && view.getClipToOutline()) {
            view.setClipToOutline(false);
            mUncut.put(view, Boolean.TRUE);
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child.getVisibility() == View.VISIBLE) {
                    shape(child, childMatrix(group, child, toWidget), card, target, radius);
                }
            }
        }
    }

    private static boolean isCard(WidgetPaint.Area painted, Matrix toWidget, Piece card) {
        if (painted == null) return false;
        RectF seen = new RectF(painted.rect());
        toWidget.mapRect(seen);
        return piece(seen, Kind.CARD).near(card);
    }

    private void shape(Drawable drawable, float radius) {
        if (drawable instanceof GradientDrawable shape) {
            if (shape.getShape() != GradientDrawable.RECTANGLE) return;
            Shape known = mShapes.get(shape);
            if (known == null) mShapes.put(shape, known = new Shape(shape));
            if (known.radius == radius) return;
            known.radius = radius;
            shape.setCornerRadius(radius);
        } else if (drawable instanceof InsetDrawable inset) {
            shape(inset.getDrawable(), radius);
        } else if (drawable instanceof LayerDrawable layers) {
            for (int i = 0; i < layers.getNumberOfLayers(); i++) shape(layers.getDrawable(i), radius);
        } else if (drawable instanceof DrawableContainer) {
            shape(drawable.getCurrent(), radius);
        }
    }

    private void cut(View view, Rect area, float radius) {
        Cut cut = mCuts.get(view);
        if (cut != null && cut.radius == radius && cut.area.equals(area) && view.getOutlineProvider() == cut) {
            if (!view.getClipToOutline()) view.setClipToOutline(true);
            return;
        }
        Cut now = new Cut(area, radius, cut != null ? cut.before : view.getOutlineProvider(),
                cut != null ? cut.clippedBefore : view.getClipToOutline());
        mCuts.put(view, now);
        view.setOutlineProvider(now);
        view.setClipToOutline(true);
    }

    private void uncut(View view) {
        Cut cut = mCuts.remove(view);
        if (cut == null) return;
        view.setOutlineProvider(cut.before);
        view.setClipToOutline(cut.clippedBefore);
    }

    /** Every widget as it was. */
    private void undo() {
        for (View view : new ArrayList<>(mCuts.keySet())) {
            uncut(view);
            if (view.getBackground() instanceof SpilledBackground spilled) view.setBackground(spilled.getDrawable());
        }
        for (LauncherAppWidgetHostView widget : new ArrayList<>(mFillings.keySet())) unfill(widget);
        mPaint.clear();
        for (View view : mUncut.keySet()) view.setClipToOutline(true);
        mUncut.clear();
        for (Map.Entry<GradientDrawable, Shape> shape : mShapes.entrySet()) shape.getValue().giveBack(shape.getKey());
        mShapes.clear();
    }

    /** The outline a view is cut to, and what it had before. */
    private static final class Cut extends ViewOutlineProvider {
        final Rect area;
        final float radius;
        final ViewOutlineProvider before;
        final boolean clippedBefore;

        Cut(Rect area, float radius, ViewOutlineProvider before, boolean clippedBefore) {
            this.area = area;
            this.radius = radius;
            this.before = before;
            this.clippedBefore = clippedBefore;
        }

        @Override
        public void getOutline(View view, Outline outline) {
            outline.setRoundRect(area, radius);
        }
    }

    /** The corners a shape of a widget's app had. */
    private static final class Shape {
        private final float[] ownRadii;
        private final float ownRadius;
        float radius = -1f;

        Shape(GradientDrawable shape) {
            float[] radii = null;
            try {
                radii = shape.getCornerRadii();
            } catch (NullPointerException e) {
                // Android before 10 answers so for a shape with one radius for all its corners
            }
            ownRadii = radii;
            ownRadius = shape.getCornerRadius();
        }

        void giveBack(GradientDrawable shape) {
            if (ownRadii != null) shape.setCornerRadii(ownRadii);
            else shape.setCornerRadius(ownRadius);
        }
    }
}
