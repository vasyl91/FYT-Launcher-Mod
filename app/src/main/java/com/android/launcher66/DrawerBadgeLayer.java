package com.android.launcher66;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;

/**
 * The notification badges of the app drawer's icons, drawn above everything in the drawer: the icons, their names,
 * the search bar and the tabs (the owner, 2026-12-10, D-135). The last child of the drawer (apps_customize_pane.xml),
 * over its content; it takes no touch and moves with the drawer.
 *
 * <p>An icon drew its badge itself (PagedViewIcon.drawBadge), so its parents cut it: the vertical list's frame
 * ({@code tabcontent}) at the list's top, a page of the horizontal drawer at its own edges and in its hardware layer,
 * and a name of the row above was drawn over it. Now each PagedViewIcon under this layer leaves its badge to it
 * ({@link #above}), and the layer draws the badges of the icons it sees, each with the icon's own place, scale and
 * fade (the matrices and alphas of the views from the icon up to the drawer) and the same look and room as before.
 *
 * <p>Which badges, and where they may go: DrawerBadgeRules. The layer follows the icons with a pre-draw listener:
 * every frame while the drawer is seen it takes a signature of the badges it would draw (where, how faded, which
 * number), with no allocation, and draws again only when it changed: the list scrolling, the pages sliding, the search
 * filtering, a tab changing, a number changing. A change of a badge alone (BadgeViews) invalidates it directly. No
 * I/O: the numbers are read from BadgeModel's memory.
 */
public class DrawerBadgeLayer extends View implements ViewTreeObserver.OnPreDrawListener {

    /** The drawer's content (the apps' area below the search bar and the tabs): the icons are looked for in it. */
    private View mContent;
    private ViewTreeObserver mObserver;

    private final Matrix mMatrix = new Matrix();
    private final float[] mPoints = new float[4];
    private final RectF mRect = new RectF();
    private float mAlpha;
    /** How far the page now looked at is drawn from its own place: only while the pages go round their ends. */
    private int mSeamShift;

    private Canvas mCanvas;
    private long mHash;
    private long mSignature;
    private float mContentLeft;
    private float mContentTop;
    private float mContentRight;
    private float mContentBottom;

    public DrawerBadgeLayer(Context context) {
        this(context, null);
    }

    public DrawerBadgeLayer(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /**
     * The badge layer that draws the badge of {@code icon}, or null: a layer that is a child of one of the icon's
     * parents, so that the icon is in the drawer's content under it.
     */
    static DrawerBadgeLayer above(View icon) {
        for (ViewParent p = icon.getParent(); p instanceof ViewGroup; p = p.getParent()) {
            ViewGroup group = (ViewGroup) p;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                View child = group.getChildAt(i);
                if (child instanceof DrawerBadgeLayer) {
                    return (DrawerBadgeLayer) child;
                }
            }
        }
        return null;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (mContent == null && getParent() instanceof View) {
            mContent = ((View) getParent()).findViewById(android.R.id.tabcontent);
        }
        mObserver = getViewTreeObserver();
        mObserver.addOnPreDrawListener(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (mObserver != null && mObserver.isAlive()) {
            mObserver.removeOnPreDrawListener(this);
        }
        mObserver = null;
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onPreDraw() {
        if (mContent != null && isShown()) {
            long signature = pass(null);
            if (signature != mSignature) {
                mSignature = signature;
                invalidate();
            }
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (mContent != null) {
            mSignature = pass(canvas);
        }
    }

    /** One look at the badges: drawn on {@code canvas}, or only counted with none. Returns their signature. */
    private long pass(Canvas canvas) {
        if (!toLayer(mContent)) {
            return 0L;
        }
        mRect.set(0f, 0f, mContent.getWidth(), mContent.getHeight());
        mMatrix.mapRect(mRect);
        mContentLeft = mRect.left;
        mContentTop = mRect.top;
        mContentRight = mRect.right;
        mContentBottom = mRect.bottom;
        mHash = 17L;
        mix(Float.floatToIntBits(mContentLeft));
        mix(Float.floatToIntBits(mContentTop));
        mix(Float.floatToIntBits(mContentRight));
        mix(Float.floatToIntBits(mContentBottom));
        mCanvas = canvas;
        int saved = 0;
        if (canvas != null) {
            saved = canvas.save();
            // sideways and down the badges go with the content; up they may stand over the search bar or the tabs
            canvas.clipRect(mContentLeft, 0f, mContentRight, mContentBottom);
        }
        if (mContent instanceof ViewGroup) {
            walk((ViewGroup) mContent);
        }
        if (canvas != null) {
            canvas.restoreToCount(saved);
        }
        mCanvas = null;
        return mHash;
    }

    private void walk(ViewGroup group) {
        boolean pager = group instanceof PagedView;
        for (int i = 0, n = group.getChildCount(); i < n; i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != VISIBLE) {
                continue;
            }
            if (pager) {
                PagedView pages = (PagedView) group;
                mSeamShift = pages.seamShiftForPage(pages.indexToPage(i), pages.getScrollX());
                if (outsidePager(group, child, mSeamShift)) {
                    continue;   // a page beside the one shown: none of it is seen
                }
            }
            if (child instanceof PagedViewIcon) {
                icon((PagedViewIcon) child);
            } else if (child instanceof ViewGroup) {
                walk((ViewGroup) child);
            }
        }
        if (pager) mSeamShift = 0;
    }

    private static boolean outsidePager(ViewGroup pager, View page, int shift) {
        float left = page.getLeft() + page.getTranslationX() - pager.getScrollX() + shift;
        float right = page.getRight() + page.getTranslationX() - pager.getScrollX() + shift;
        return right < 0f || left > pager.getWidth();
    }

    private void icon(PagedViewIcon icon) {
        if (!icon.badgeInLayer()) {
            return;
        }
        int count = icon.badgeCount();
        if (count <= 0 || !toLayer(icon) || mAlpha <= 0f) {
            return;
        }
        if (mSeamShift != 0) mMatrix.postTranslate(mSeamShift, 0f);
        // the top of the picture and the icon's sides, in the layer
        mPoints[0] = 0f;
        mPoints[1] = icon.getPaddingTop();
        mPoints[2] = icon.getWidth();
        mPoints[3] = icon.getPaddingTop();
        mMatrix.mapPoints(mPoints);
        float left = Math.min(mPoints[0], mPoints[2]);
        float right = Math.max(mPoints[0], mPoints[2]);
        float top = Math.min(mPoints[1], mPoints[3]);
        if (!DrawerBadgeRules.inWidth(left, right, mContentLeft, mContentRight)
                || !DrawerBadgeRules.shows(top, mContentTop)) {
            return;
        }
        mix(System.identityHashCode(icon));
        mix(count);
        mix(Float.floatToIntBits(mPoints[0]));
        mix(Float.floatToIntBits(mPoints[1]));
        mix(Float.floatToIntBits(mPoints[2]));
        mix(Float.floatToIntBits(mPoints[3]));
        mix(Float.floatToIntBits(mAlpha));
        Canvas canvas = mCanvas;
        if (canvas == null) {
            return;
        }
        int saved = canvas.save();
        canvas.concat(mMatrix);
        // the icon draws in its own scrolled coordinates, as in its draw()
        canvas.translate(-icon.getScrollX(), -icon.getScrollY());
        if (mAlpha < 1f) {
            // the room the badge may take: the icon and as much again above it
            int x = icon.getScrollX();
            int y = icon.getScrollY();
            canvas.saveLayerAlpha(x, y - icon.getHeight(), x + icon.getWidth(), y + icon.getHeight(),
                    Math.round(mAlpha * 255f));
        }
        icon.drawBadgeInLayer(canvas);
        canvas.restoreToCount(saved);
    }

    /**
     * Sets {@link #mMatrix} to the map from {@code view}'s coordinates to this layer's, and {@link #mAlpha} to the
     * product of the alphas on the way. False when the view is not seen or not under this layer's parent.
     */
    private boolean toLayer(View view) {
        ViewParent target = getParent();
        mMatrix.reset();
        mAlpha = 1f;
        View current = view;
        while (true) {
            if (current.getVisibility() != VISIBLE) {
                return false;
            }
            Matrix own = current.getMatrix();
            if (!own.isIdentity()) {
                mMatrix.postConcat(own);
            }
            mAlpha *= current.getAlpha();
            ViewParent parent = current.getParent();
            if (!(parent instanceof View)) {
                return false;
            }
            View parentView = (View) parent;
            mMatrix.postTranslate(current.getLeft() - parentView.getScrollX(),
                    current.getTop() - parentView.getScrollY());
            if (parent == target) {
                break;
            }
            current = parentView;
        }
        mMatrix.postTranslate(-getLeft(), -getTop());
        return true;
    }

    private void mix(int value) {
        mHash = mHash * 31L + value;
    }
}
