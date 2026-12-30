package com.android.launcher66;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.ViewParent;

import androidx.core.content.ContextCompat;

/**
 * TextView that draws a bubble behind the text. We cannot use a LineBackgroundSpan
 * because we want to make the bubble taller than the text and TextView's clip is
 * too aggressive.
 */
public class BubbleTextView extends androidx.appcompat.widget.AppCompatTextView {
    static final float SHADOW_LARGE_RADIUS = 4.0f;
    static final float SHADOW_SMALL_RADIUS = 1.75f;
    static final float SHADOW_Y_OFFSET = 2.0f;
    static final int SHADOW_LARGE_COLOUR = 0xDD000000;
    static final int SHADOW_SMALL_COLOUR = 0xCC000000;
    static final float PADDING_H = 8.0f;
    static final float PADDING_V = 3.0f;

    private int mPrevAlpha = -1;

    private HolographicOutlineHelper mOutlineHelper;
    // Only focused or pressed shortcuts need a native canvas for their glow.
    private Canvas mTempCanvas;
    private Rect mTempRect;
    private boolean mDidInvalidateForPressedState;
    private Bitmap mPressedOrFocusedBackground;
    private int mFocusedOutlineColor;
    private int mFocusedGlowColor;
    private int mPressedOutlineColor;
    private int mPressedGlowColor;

    private int mTextColor;
    private boolean mShadowsEnabled = true;
    private boolean mIsTextVisible;

    private boolean mBackgroundSizeChanged;
    private Drawable mBackground;

    private boolean mStayPressed;
    private CheckLongPressHelper mLongPressHelper;

    public BubbleTextView(Context context) {
        this(context, null);
    }

    public BubbleTextView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public BubbleTextView(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init();
    }

    @Override
    public void onFinishInflate() {
        super.onFinishInflate();
        SharedPreferences prefs = HomePrefs.of(getContext());
        setTextSize(0, labelTextPx(prefs));
        // White, or the colour chosen in "Icon text color" (a creator setting: not with the stock layout)
        setTextColor(IconTextColor.workspace(prefs, getContext()));
        mLabelHidden = !IconLabels.shown(prefs, false);
    }

    /** "Label" is off (IconLabels). No initial value here: TextView's constructor calls setText() before it would be set. */
    private boolean mLabelHidden;

    boolean labelHidden() {
        return mLabelHidden;
    }

    /** The name of a folder can be shown or hidden on its own (FolderLook); set before the text. */
    void setLabelHidden(boolean hidden) {
        mLabelHidden = hidden;
    }

    @Override
    public void setText(CharSequence text, BufferType type) {
        if (mLabelHidden) {
            setContentDescription(text);
            text = "";
        }
        super.setText(text, type);
    }

    /**
     * The size in pixels of the label of a grid icon ("workspace_textSize", a creator setting), without the user's font
     * scale. The item menu (round 35) sizes its texts on it.
     */
    static int labelTextPx(SharedPreferences prefs) {
        return Integer.parseInt(CreatorPrefs.of(prefs).getString("workspace_textSize",
                String.valueOf(Launcher.textSizeWorkspace)));
    }

    private void init() {
        mBackground = getBackground();

        mOutlineHelper = HolographicOutlineHelper.obtain(getContext());

        mFocusedOutlineColor = mFocusedGlowColor = mPressedOutlineColor = mPressedGlowColor =
                ContextCompat.getColor(getContext(), R.color.outline_color);

        setShadowLayer(SHADOW_LARGE_RADIUS, 0.0f, SHADOW_Y_OFFSET, SHADOW_LARGE_COLOUR);
    }

    /** The size the page gave this icon (IconFit); 0 for the standard size. */
    private int mFitIconPx;

    /**
     * The page's size for its icons (IconFit): smaller than the standard one where the cells of a denser
     * grid cannot hold it, never larger. Kept, so that an icon that is drawn anew keeps it.
     */
    void setFitIconPx(int px) {
        if (px == mFitIconPx) {
            return;
        }
        mFitIconPx = px;
        android.graphics.drawable.Drawable icon = getCompoundDrawables()[1];
        if (icon == null) {
            return;
        }
        int size = px > 0 ? px : Utilities.sIconTextureWidth;
        if (size > 0 && icon.getBounds().width() != size) {
            icon.setBounds(0, 0, size, size);
            setCompoundDrawables(null, icon, null, null);
        }
    }

    private FolderIcon mFolderPreview;

    void bindHomeIcon(ShortcutInfo info, Bitmap base, FolderIcon preview) {
        mFolderPreview = preview;
        Drawable fresh = ShortcutEditor.drawable(getContext(), info, Utilities.createIconDrawable(base));
        if (mFitIconPx > 0) {
            fresh.setBounds(0, 0, mFitIconPx, mFitIconPx);
        }
        setCompoundDrawables(null, fresh, null, null);
    }

    @Override public void invalidateDrawable(Drawable who) {
        super.invalidateDrawable(who);
        // The folder contents are detached while closed. A pack finishing on the worker
        // still needs to redraw the separate preview on the workspace.
        if (mFolderPreview != null) mFolderPreview.invalidate();
    }

    public void applyFromShortcutInfo(ShortcutInfo info, IconCache iconCache) {
        applyFromShortcutInfo(info, iconCache, null);
    }

    void applyFromShortcutInfo(ShortcutInfo info, IconCache iconCache, StartupTiming.Layout profile) {
        bindHomeIcon(info, info.getIcon(iconCache), null);
        if (profile != null) profile.iconApplied();
        LauncherAppState app = LauncherAppState.getInstance();
        DeviceProfile grid = app.getDynamicGrid().getDeviceProfile();
        setCompoundDrawablePadding((int) ((grid.folderIconSizePx - grid.iconSizePx) / 2f));

        // The editor always supplies the final label, including the original title
        // when there is no override. Setting a temporary title would lay it out twice.
        setText(ShortcutEditor.label(getContext(), info));
        setTag(info);
    }

    /**
     * The name and picture saved in "Edit shortcut", on this view only (ShortcutRestyle): the picture keeps the size
     * the page gave the icon, or the size it was made in.
     */
    void applyShortcutStyle(android.graphics.drawable.Drawable picture, CharSequence label) {
        if (mFitIconPx > 0) {
            picture.setBounds(0, 0, mFitIconPx, mFitIconPx);
        } else {
            android.graphics.drawable.Drawable shown = getCompoundDrawables()[1];
            if (shown != null && !shown.getBounds().isEmpty()) picture.setBounds(shown.getBounds());
        }
        setCompoundDrawables(null, picture, null, null);
        setText(label);
    }

    @Override
    protected boolean setFrame(int left, int top, int right, int bottom) {
        if (getLeft() != left || getRight() != right || getTop() != top || getBottom() != bottom) {
            mBackgroundSizeChanged = true;
        }
        return super.setFrame(left, top, right, bottom);
    }

    @Override
    protected boolean verifyDrawable(Drawable who) {
        return who == mBackground || super.verifyDrawable(who);
    }

    @Override
    protected void drawableStateChanged() {
        if (isPressed()) {
            // In this case, we have already created the pressed outline on ACTION_DOWN,
            // so we just need to do an invalidate to trigger draw
            if (!mDidInvalidateForPressedState) {
                setCellLayoutPressedOrFocusedIcon();
            }
        } else {
            // Otherwise, either clear the pressed/focused background, or create a background
            // for the focused state
            final boolean backgroundEmptyBefore = mPressedOrFocusedBackground == null;
            if (!mStayPressed) {
                mPressedOrFocusedBackground = null;
            }
            if (isFocused()) {
                if (getLayout() == null) {
                    // In some cases, we get focus before we have been layed out. Set the
                    // background to null so that it will get created when the view is drawn.
                    mPressedOrFocusedBackground = null;
                } else {
                    mPressedOrFocusedBackground = createGlowingOutline(
                            mFocusedGlowColor, mFocusedOutlineColor);
                }
                mStayPressed = false;
                setCellLayoutPressedOrFocusedIcon();
            }
            final boolean backgroundEmptyNow = mPressedOrFocusedBackground == null;
            if (!backgroundEmptyBefore && backgroundEmptyNow) {
                setCellLayoutPressedOrFocusedIcon();
            }
        }

        Drawable d = mBackground;
        if (d != null && d.isStateful()) {
            d.setState(getDrawableState());
        }
        super.drawableStateChanged();
    }

    /**
     * Draw this BubbleTextView into the given Canvas.
     *
     * @param destCanvas the canvas to draw on
     * @param padding the horizontal and vertical padding to use when drawing
     */
    private void drawWithPadding(Canvas destCanvas, int padding) {
        if (mTempRect == null) mTempRect = new Rect();
        final Rect clipRect = mTempRect;
        getDrawingRect(clipRect);

        // adjust the clip rect so that we don't include the text label
        clipRect.bottom =
            getExtendedPaddingTop() - (int) BubbleTextView.PADDING_V + getLayout().getLineTop(0);

        // Draw the View into the bitmap.
        // The translate of scrollX and scrollY is necessary when drawing TextViews, because
        // they set scrollX and scrollY to large values to achieve centered text
        destCanvas.save();
        destCanvas.scale(getScaleX(), getScaleY(),
                (getWidth() + padding) / 2, (getHeight() + padding) / 2);
        destCanvas.translate(-getScrollX() + padding / 2, -getScrollY() + padding / 2);
        destCanvas.clipRect(clipRect);
        draw(destCanvas);
        destCanvas.restore();
    }

    /**
     * Returns a new bitmap to be used as the object outline, e.g. to visualize the drop location.
     * Responsibility for the bitmap is transferred to the caller.
     */
    private Bitmap createGlowingOutline(int outlineColor, int glowColor) {
        if (mTempCanvas == null) mTempCanvas = new Canvas();
        Canvas canvas = mTempCanvas;
        final int padding = mOutlineHelper.mMaxOuterBlurRadius;
        final Bitmap b = Bitmap.createBitmap(
                getWidth() + padding, getHeight() + padding, Bitmap.Config.ARGB_8888);

        canvas.setBitmap(b);
        drawWithPadding(canvas, padding);
        mOutlineHelper.applyExtraThickExpensiveOutlineWithBlur(b, canvas, glowColor, outlineColor);
        canvas.setBitmap(null);

        return b;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Call the superclass onTouchEvent first, because sometimes it changes the state to
        // isPressed() on an ACTION_UP
        boolean result = super.onTouchEvent(event);

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                // So that the pressed outline is visible immediately when isPressed() is true,
                // we pre-create it on ACTION_DOWN (it takes a small but perceptible amount of time
                // to create it)
                if (mPressedOrFocusedBackground == null) {
                    mPressedOrFocusedBackground = createGlowingOutline(
                            mPressedGlowColor, mPressedOutlineColor);
                }
                // Invalidate so the pressed state is visible, or set a flag so we know that we
                // have to call invalidate as soon as the state is "pressed"
                if (isPressed()) {
                    mDidInvalidateForPressedState = true;
                    setCellLayoutPressedOrFocusedIcon();
                } else {
                    mDidInvalidateForPressedState = false;
                }

                if (mLongPressHelper == null) mLongPressHelper = new CheckLongPressHelper(this);
                mLongPressHelper.postCheckForLongPress();
                break;
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_UP:
                // If we've touched down and up on an item, and it's still not "pressed", then
                // destroy the pressed outline
                if (!isPressed()) {
                    mPressedOrFocusedBackground = null;
                }

                if (mLongPressHelper != null) mLongPressHelper.cancelLongPress();
                break;
        }
        return result;
    }

    void setStayPressed(boolean stayPressed) {
        mStayPressed = stayPressed;
        if (!stayPressed) {
            mPressedOrFocusedBackground = null;
        }
        setCellLayoutPressedOrFocusedIcon();
    }

    void setCellLayoutPressedOrFocusedIcon() {
        if (getParent() instanceof ShortcutAndWidgetContainer) {
            ShortcutAndWidgetContainer parent = (ShortcutAndWidgetContainer) getParent();
            if (parent != null) {
                CellLayout layout = (CellLayout) parent.getParent();
                layout.setPressedOrFocusedIcon((mPressedOrFocusedBackground != null) ? this : null);
            }
        }
    }

    void clearPressedOrFocusedBackground() {
        mPressedOrFocusedBackground = null;
        setCellLayoutPressedOrFocusedIcon();
    }

    Bitmap getPressedOrFocusedBackground() {
        return mPressedOrFocusedBackground;
    }

    int getPressedOrFocusedBackgroundPadding() {
        return mOutlineHelper.mMaxOuterBlurRadius / 2;
    }

    /**
     * Draws the icon and its name once per frame: {@link #drawContent} calls {@code super.draw} itself (twice, for
     * the two shadows of the name), so calling it here as well drew everything a further time, with the shadow
     * left on the paint by the previous frame and without its clip (round 36). The badge comes last, over it.
     */
    @android.annotation.SuppressLint("MissingSuperCall")
    @Override
    public void draw(Canvas canvas) {
        drawContent(canvas);
        drawBadge(canvas);
    }

    // ---- the notification badge (H1: BadgeModel, BadgeViews)

    private BadgeDrawable mBadge;
    private final BadgeViews.Host mBadgeHost = new BadgeViews.Host() {
        @Override
        public boolean showsPackage(java.util.Set<String> packages) {
            String pkg = badgePackage();
            return pkg != null && packages.contains(pkg);
        }

        @Override
        public void refreshBadge() {
            invalidate();
        }
    };

    private String badgePackage() {
        Object tag = getTag();
        return tag instanceof ShortcutInfo ? BadgeViews.packageOf(((ShortcutInfo) tag).getIntent()) : null;
    }

    /** The number of notifications of the app, in a corner of the icon (not of the name below it). */
    private void drawBadge(Canvas canvas) {
        BadgeModel model = BadgeModel.get();
        int count = model.count(badgePackage());
        Drawable icon = getCompoundDrawables()[1];
        if (count <= 0 || icon == null) {
            return;
        }
        if (mBadge == null) {
            mBadge = new BadgeDrawable(getContext());
        }
        // a top drawable is drawn centred in the width between the paddings, at the top padding
        int w = icon.getBounds().width();
        int h = icon.getBounds().height();
        int x = getScrollX() + getCompoundPaddingLeft()
                + (getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight() - w) / 2;
        int y = getScrollY() + getPaddingTop();
        mBadge.setBounds(x, y, x + w, y + h);
        mBadge.setVisible(IconBounds.of(icon));
        // the parent cuts off what is drawn past this view: the badge stays inside it (BadgeGeometry.within), with
        // room above for the offset chosen now
        BadgeStyle style = model.style(getContext());
        int overhang = (int) Math.ceil(BadgeGeometry.maxOutside(icon.getBounds().height(), style.outsideShare));
        // A view that is only as wide as its icon (IconPlace) leaves the badge the room beside it, up to the page's edge
        boolean placed = getParent() instanceof ShortcutAndWidgetContainer
                && ((ShortcutAndWidgetContainer) getParent()).placesIcons();
        int before = placed ? Math.max(0, Math.min(overhang, getLeft())) : 0;
        int after = placed ? Math.max(0, Math.min(overhang, ((ViewGroup) getParent()).getWidth() - getRight())) : 0;
        mBadge.setRoom(getScrollX() - before, getScrollY() - overhang,
                getScrollX() + getWidth() + after, getScrollY() + getHeight());
        mBadge.set(count, style, BadgePlace.HOME, BadgeModel.iconTextColor(getContext()));
        mBadge.draw(canvas);
    }

    private void drawContent(Canvas canvas) {
        if (!mShadowsEnabled) {
            super.draw(canvas);
            return;
        }

        final Drawable background = mBackground;
        if (background != null) {
            final int scrollX = getScrollX();
            final int scrollY = getScrollY();

            if (mBackgroundSizeChanged) {
                background.setBounds(0, 0,  getRight() - getLeft(), getBottom() - getTop());
                mBackgroundSizeChanged = false;
            }

            if ((scrollX | scrollY) == 0) {
                background.draw(canvas);
            } else {
                canvas.translate(scrollX, scrollY);
                background.draw(canvas);
                canvas.translate(-scrollX, -scrollY);
            }
        }

        // If text is transparent, don't draw any shadow
        if (getCurrentTextColor() == ContextCompat.getColor(getContext(), android.R.color.transparent)) {
            getPaint().clearShadowLayer();
            super.draw(canvas);
            return;
        }

        // We enhance the shadow by drawing the shadow twice
        getPaint().setShadowLayer(SHADOW_LARGE_RADIUS, 0.0f, SHADOW_Y_OFFSET, SHADOW_LARGE_COLOUR);
        super.draw(canvas);
        canvas.save();
        canvas.clipRect(getScrollX(), getScrollY() + getExtendedPaddingTop(),
                getScrollX() + getWidth(),
                getScrollY() + getHeight());
        getPaint().setShadowLayer(SHADOW_SMALL_RADIUS, 0.0f, 0.0f, SHADOW_SMALL_COLOUR);
        super.draw(canvas);
        canvas.restore();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        BadgeViews.register(mBadgeHost);
        ViewParent p = getParent();
        if (p instanceof ViewGroup) {
            ((ViewGroup) p).setClipChildren(false);
            ((ViewGroup) p).setClipToPadding(false);
        }
        if (mBackground != null) mBackground.setCallback(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        BadgeViews.unregister(mBadgeHost);
        if (mBackground != null) mBackground.setCallback(null);
    }

    @Override
    public void setTextColor(int color) {
        mTextColor = color;
        super.setTextColor(color);
    }

    public void setShadowsEnabled(boolean enabled) {
        mShadowsEnabled = enabled;
        if (enabled) {
            // The shadow of the home screen's labels, as init() gives it (a folder that follows the home screen)
            setShadowLayer(SHADOW_LARGE_RADIUS, 0.0f, SHADOW_Y_OFFSET, SHADOW_LARGE_COLOUR);
        } else {
            getPaint().clearShadowLayer();
        }
        invalidate();
    }

    public void setTextVisibility(boolean visible) {
        if (visible) {
            super.setTextColor(mTextColor);
        } else {
            super.setTextColor(ContextCompat.getColor(getContext(), android.R.color.transparent));
        }
        mIsTextVisible = visible;
    }

    public boolean isTextVisible() {
        return mIsTextVisible;
    }

    @Override
    protected boolean onSetAlpha(int alpha) {
        if (mPrevAlpha != alpha) {
            mPrevAlpha = alpha;
            super.onSetAlpha(alpha);
        }
        return true;
    }

    @Override
    public void cancelLongPress() {
        super.cancelLongPress();
        if (mLongPressHelper != null) mLongPressHelper.cancelLongPress();
    }
}
