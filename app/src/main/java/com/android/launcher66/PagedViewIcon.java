package com.android.launcher66;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.view.ViewParent;

import androidx.core.content.ContextCompat;

/**
 * An icon on a PagedView, specifically for items in the launcher's paged view (with compound
 * drawables on the top).
 */
public class PagedViewIcon extends androidx.appcompat.widget.AppCompatTextView {
    /** A simple callback interface to allow a PagedViewIcon to notify when it has been pressed */
    public static interface PressedCallback {
        void iconPressed(PagedViewIcon icon);
    }

    @SuppressWarnings("unused")
    private static final String TAG = "PagedViewIcon";
    private static final float PRESS_ALPHA = 0.4f;

    private PagedViewIcon.PressedCallback mPressedCallback;
    private boolean mLockDrawableState = false;

    private Bitmap mIcon;
    private boolean mFolderStyle;

    void useFolderStyle(DeviceProfile profile) {
        mFolderStyle = true;
        setShadowLayer(0, 0, 0, 0);
        setCompoundDrawablePadding((profile.folderIconSizePx - profile.iconSizePx) / 2);
    }

    boolean usesFolderStyle() {
        return mFolderStyle;
    }

    public PagedViewIcon(Context context) {
        this(context, null);
    }

    public PagedViewIcon(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PagedViewIcon(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
    }

    void setLabelLayout(float textSizeSp, int labelGap) {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
        setCompoundDrawablePadding(labelGap);
    }

    public void applyFromApplicationInfo(AppInfo info, boolean scaleUp,
            PagedViewIcon.PressedCallback cb) {
        mIcon = info.iconBitmap;
        mPressedCallback = cb;
        // The name and picture saved in "Edit shortcut" for the drawer, else the app's own (with the icon theme)
        if (info instanceof DrawerFolderItem) {
            setCompoundDrawables(null, ((DrawerFolderItem) info).preview(getContext()), null, null);
            setLabel(info.title);
            setContentDescription(getContext().getString(R.string.folder_name_format, info.title));
        } else {
            setCompoundDrawables(null, DrawerIcons.of(getContext(), info), null, null);
            setLabel(ShortcutEditor.label(getContext(), info));
        }
        setTag(info);
        // White, or the colour of "App drawer: Icon text color" (a creator setting: not with the stock layout)
        setTextColor(IconTextColor.drawer(HomePrefs.of(getContext()),
                0xffffffff));
    }

    /** Another picture of the same app or folder, as large as the one that is there (DrawerIcons). */
    void swapPicture(Drawable picture) {
        Drawable shown = getCompoundDrawables()[1];
        if (shown != null && !shown.getBounds().isEmpty()) picture.setBounds(shown.getBounds());
        setCompoundDrawables(null, picture, null, null);
    }

    /** The name and picture saved in "Edit shortcut", on this view only (ShortcutRestyle). */
    void applyAppStyle(android.graphics.drawable.Drawable picture, CharSequence label) {
        android.graphics.drawable.Drawable shown = getCompoundDrawables()[1];
        if (shown != null && !shown.getBounds().isEmpty()) picture.setBounds(shown.getBounds());
        setCompoundDrawables(null, picture, null, null);
        setLabel(label);
    }

    /**
     * A folder of the drawer in the look of the page "Folders" (DrawerFolderStyles), put on after the usual bind.
     *
     * <p>Its picture is to stand in line with those of the icons beside it, and their place and size follow from the
     * name's text size ({@link #iconPx}, {@link #placeIn}). So the view keeps the icons' text size where the folder's name
     * is smaller, which is then only written smaller, or hidden, which leaves an empty line.
     *
     * @param iconsNamed whether the icons beside it have names, of the size {@code iconSp}
     * @param named      whether the folder has one, of the size {@code nameSp}
     */
    void applyFolderLook(Drawable picture, CharSequence name, boolean iconsNamed, float iconSp, boolean named, float nameSp,
                         int color) {
        Drawable shown = getCompoundDrawables()[1];
        if (shown != null && !shown.getBounds().isEmpty()) picture.setBounds(shown.getBounds());
        setCompoundDrawables(null, picture, null, null);
        mLabelHidden = !named && !iconsNamed;
        float line = Math.max(iconsNamed ? iconSp : 0, named ? nameSp : 0);
        if (line > 0) setTextSize(TypedValue.COMPLEX_UNIT_SP, line);
        CharSequence text = named && name != null ? name : "";
        if (named && nameSp < line) {
            android.text.SpannableString smaller = new android.text.SpannableString(text);
            smaller.setSpan(new android.text.style.RelativeSizeSpan(nameSp / line), 0, text.length(), 0);
            text = smaller;
        }
        setText(text);
        setTextColor(color);
        setContentDescription(getContext().getString(R.string.folder_name_format, name));
    }

    /** "Label" of the drawer is off (IconLabels). */
    private boolean mLabelHidden;

    boolean labelHidden() {
        return mLabelHidden;
    }

    /** The name under the icon; with "Label" off only a screen reader gets it. */
    void setLabel(CharSequence label) {
        mLabelHidden = !IconLabels.shown(HomePrefs.of(getContext()), true);
        setText(mLabelHidden ? "" : label);
        setContentDescription(mLabelHidden ? label : null);
    }

    /** The side of the picture in a view of this size inside its paddings. */
    private int iconPx(int width, int height) {
        return GridMargins.iconSize(Utilities.sIconTextureWidth, width, height,
                mLabelHidden ? 0 : getLineHeight() + getCompoundDrawablePadding(),
                HomePrefs.of(getContext()).getInt("drawer_icon_scale", 100));
    }

    /** The cell this view stands in while it is smaller than that ("Icon position"), 0 while it fills it. */
    private int mCellWidth, mCellHeight;

    /** The size of the cell in the drawer, whatever part of it this view takes. */
    int cellWidth() {
        return mCellWidth > 0 ? mCellWidth : getWidth();
    }

    int cellHeight() {
        return mCellHeight > 0 ? mCellHeight : getHeight();
    }

    /**
     * Where this view stands in a cell of the drawer of this size, with "Icon position" of the drawer chosen (IconPlace);
     * null without: it fills the cell then. The name and the picture are set before.
     */
    IconPlace.Box placeIn(int width, int height) {
        int place = IconPlace.chosen(HomePrefs.of(getContext()), true);
        if (place == IconPlace.NONE || width <= 0 || height <= 0 || Utilities.sIconTextureWidth <= 0) {
            mCellWidth = mCellHeight = 0;
            return null;
        }
        mCellWidth = width;
        mCellHeight = height;
        return IconPlace.box(new IconPlace.Box(0, 0, width, height), iconPx(width, height),
                getCompoundDrawablePadding(), mLabelHidden ? 0f : getTextSize(), place);
    }

    @Override protected void onMeasure(int ws,int hs) {
        android.graphics.drawable.Drawable icon = getCompoundDrawables()[1];
        if (icon != null) {
            int nominal = Utilities.sIconTextureWidth;
            int width = MeasureSpec.getSize(ws) - getPaddingLeft() - getPaddingRight();
            int height = MeasureSpec.getMode(hs) == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE
                    : MeasureSpec.getSize(hs) - getPaddingTop() - getPaddingBottom();
            if (width > 0 && (mFolderStyle || nominal > 0)) {
                // In an independent folder the row height follows the image and label, not vice versa.
                int px = mFolderStyle ? width : iconPx(width, height);
                if (icon.getBounds().width() != px) {
                    icon.setBounds(0,0,px,px);
                    setCompoundDrawables(null,icon,null,null);
                }
            }
        }
        super.onMeasure(ws,hs);
        if (mLabelHidden && MeasureSpec.getMode(hs) != MeasureSpec.EXACTLY) {
            // An empty line of text is as high as a full one: the icon ends under its picture instead
            setMeasuredDimension(getMeasuredWidth(), IconLabels.pictureBottom(this) + getPaddingBottom());
        }
    }

    public void lockDrawableState() {
        mLockDrawableState = true;
    }

    public void resetDrawableState() {
        mLockDrawableState = false;
        post(new Runnable() {
            @Override
            public void run() {
                refreshDrawableState();
            }
        });
    }

    protected void drawableStateChanged() {
        super.drawableStateChanged();

        // We keep in the pressed state until resetDrawableState() is called to reset the press
        // feedback
        if (isPressed()) {
            setAlpha(PRESS_ALPHA);
            if (mPressedCallback != null) {
                mPressedCallback.iconPressed(this);
            }
        } else if (!mLockDrawableState) {
            setAlpha(1f);
        }
    }

    /**
     * Draws the icon and its name once per frame: {@link #drawContent} calls {@code super.draw} itself (twice, for
     * the two shadows of the name), so calling it here as well drew everything a further time, with the shadow
     * left on the paint by the previous frame and without its clip (round 36). The badge comes last, over it, unless
     * the drawer's badge layer draws it (D-135).
     */
    @android.annotation.SuppressLint("MissingSuperCall")
    @Override
    public void draw(Canvas canvas) {
        drawContent(canvas);
        if (BuildConfig.DEBUG && getContext() instanceof Launcher home) home.drawerIconDrawn(this);
        if (mBadgeLayer == null) {
            drawBadge(canvas);
        }
    }

    // ---- the notification badge of the app drawer's icons (H1: BadgeModel, BadgeViews)

    private BadgeDrawable mBadge;
    /**
     * The drawer's layer that draws this icon's badge above everything in the drawer (D-135), or null: the icon draws
     * it itself, cut off by its parents. Found when the icon is attached.
     */
    private DrawerBadgeLayer mBadgeLayer;
    private final BadgeViews.Host mBadgeHost = new BadgeViews.Host() {
        @Override
        public boolean showsPackage(java.util.Set<String> packages) {
            String pkg = badgePackage();
            return pkg != null && packages.contains(pkg);
        }

        @Override
        public void refreshBadge() {
            invalidate();
            if (mBadgeLayer != null) {
                mBadgeLayer.invalidate();
            }
        }
    };

    /** The number of this icon's badge now, 0 for none. */
    int badgeCount() {
        return BadgeModel.get().count(badgePackage());
    }

    /** Whether the drawer's badge layer draws this icon's badge (D-135). */
    boolean badgeInLayer() {
        return mBadgeLayer != null;
    }

    /**
     * Draws this icon's badge for the drawer's badge layer, on a canvas in this view's coordinates: the same badge, in
     * the same place, as the icon drew itself.
     */
    void drawBadgeInLayer(Canvas canvas) {
        drawBadge(canvas);
    }

    private String badgePackage() {
        Object tag = getTag();
        return tag instanceof AppInfo ? BadgeViews.packageOf(((AppInfo) tag).intent) : null;
    }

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
        int w = icon.getBounds().width();
        int h = icon.getBounds().height();
        int x = getScrollX() + getCompoundPaddingLeft()
                + (getWidth() - getCompoundPaddingLeft() - getCompoundPaddingRight() - w) / 2;
        int y = getScrollY() + getPaddingTop();
        mBadge.setBounds(x, y, x + w, y + h);
        mBadge.setVisible(IconBounds.of(icon));
        // the parent cuts off what is drawn past this view: the badge stays inside it (BadgeGeometry.within)
        BadgeStyle style = model.style(getContext());
        int overhang = (int) Math.ceil(BadgeGeometry.maxOutside(icon.getBounds().height(), style.outsideShare));
        // A view that is only as wide as its icon (IconPlace) leaves the badge the room beside it, up to the list's edge
        boolean placed = mCellWidth > 0 && getParent() instanceof ViewGroup;
        int before = placed ? Math.max(0, Math.min(overhang, getLeft())) : 0;
        int after = placed ? Math.max(0, Math.min(overhang, ((ViewGroup) getParent()).getWidth() - getRight())) : 0;
        mBadge.setRoom(getScrollX() - before, getScrollY() - overhang,
                getScrollX() + getWidth() + after, getScrollY() + getHeight());
        // the colour of the number is the drawer's own text colour while none was chosen
        mBadge.set(count, model.style(getContext()), BadgePlace.DRAWER, getCurrentTextColor());
        mBadge.draw(canvas);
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
        mBadgeLayer = DrawerBadgeLayer.above(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        BadgeViews.unregister(mBadgeHost);
        mBadgeLayer = null;
        super.onDetachedFromWindow();
    }

    private void drawContent(Canvas canvas) {
        // If text is transparent, don't draw any shadow
        if (getCurrentTextColor() == ContextCompat.getColor(getContext(), android.R.color.transparent)) {
            getPaint().clearShadowLayer();
            super.draw(canvas);
            return;
        }

        // We enhance the shadow by drawing the shadow twice
        getPaint().setShadowLayer(BubbleTextView.SHADOW_LARGE_RADIUS, 0.0f,
                BubbleTextView.SHADOW_Y_OFFSET, BubbleTextView.SHADOW_LARGE_COLOUR);
        super.draw(canvas);
        canvas.save();
        canvas.clipRect(getScrollX(), getScrollY() + getExtendedPaddingTop(),
                getScrollX() + getWidth(),
                getScrollY() + getHeight());
        getPaint().setShadowLayer(BubbleTextView.SHADOW_SMALL_RADIUS, 0.0f, 0.0f,
                BubbleTextView.SHADOW_SMALL_COLOUR);
        super.draw(canvas);
        canvas.restore();
    }
}
