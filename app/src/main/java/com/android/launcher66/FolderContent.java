package com.android.launcher66;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import java.util.List;

/** Keep the grid cells intact for drag/drop, but end the scroll range at the last label.
 * Otherwise the unused bottom of a tall cell becomes an extra gap above the editor. */
public final class FolderContent extends CellLayout {
    private final Rect ink = new Rect();
    private final Rect iconInsets = new Rect();
    private int leftIconInset;
    private int rightIconInset;
    private int firstIconTop;
    private int itemGap;

    // Zero retains the workspace/drawer's cell dimensions and padding.
    void setItemGap(int pixels) {
        itemGap = pixels;
    }

    int itemGap() {
        return itemGap;
    }

    public FolderContent(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    int firstIconTop() {
        return firstIconTop;
    }

    int leftIconInset() {
        return leftIconInset;
    }

    int rightIconInset() {
        return rightIconInset;
    }

    // TextView centres its top drawable between its horizontal paddings. A bitmap can
    // have transparent pixels on any of its edges, independently of the cell padding.
    private void readIconInsets(TextView item, int width, int topPadding) {
        Drawable icon = item.getCompoundDrawables()[1];
        int size = icon == null ? 0 : icon.getBounds().width();
        int left = item instanceof PagedViewIcon
                ? item.getPaddingLeft() + (width - item.getPaddingLeft() - item.getPaddingRight() - size) / 2
                : (width - size) / 2;
        int right = width - left - size;
        float[] visible = IconBounds.of(icon);
        if (visible != null) {
            left += Math.round(visible[0] * size);
            right += size - Math.round(visible[2] * size);
            topPadding += Math.round(visible[1] * icon.getBounds().height());
        }
        iconInsets.set(left, topPadding, right, 0);
    }

    /** Evaluate the narrow layout before assigning coordinates, so a change of columns
     * never moves an item or writes its position during a measurement pass. */
    boolean needsExtraColumn(List<? extends View> items, int columns, int spareWidth,
                            int sidePadding, int topPadding) {
        if (items.size() < columns) return false;
        int top = Integer.MAX_VALUE;
        int left = Integer.MAX_VALUE;
        int right = Integer.MAX_VALUE;
        int width = getCellWidth();
        int height = getCellHeight();
        DeviceProfile profile = LauncherAppState.getInstance().getDynamicGrid().getDeviceProfile();
        int homeTop = Math.max(0, (height - profile.cellHeightPx) / 2);
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < items.size(); i++) {
            int column = rtl ? columns - 1 - i % columns : i % columns;
            if (i >= columns && column != 0 && column != columns - 1) continue;
            if (!(items.get(i) instanceof TextView item)) return false;
            // PagedViewIcon sizes its image at measurement. Home icons already have
            // the page's image size and will be centred by ShortcutAndWidgetContainer.
            if (item instanceof PagedViewIcon) {
                item.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
            }
            readIconInsets(item, width, item instanceof PagedViewIcon ? item.getPaddingTop() : homeTop);
            if (i < columns) top = Math.min(top, iconInsets.top);
            if (column == 0) left = Math.min(left, iconInsets.left);
            if (column == columns - 1) right = Math.min(right, iconInsets.right);
        }
        return FolderGrid.needsExtraColumn(spareWidth, sidePadding + left, sidePadding + right, topPadding + top);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(widthSpec, heightSpec);
        ShortcutAndWidgetContainer items = getShortcutsAndWidgets();
        int top = Integer.MAX_VALUE;
        int left = Integer.MAX_VALUE;
        int right = Integer.MAX_VALUE;
        int tallest = 0;
        int lastRow = 0;
        for (int i = 0; i < items.getChildCount(); i++) {
            View view = items.getChildAt(i);
            if (!(view instanceof TextView text) || view.getVisibility() == GONE) continue;
            LayoutParams cell = (LayoutParams) view.getLayoutParams();
            int y = getPaddingTop() + cell.y;
            if (cell.cellY == 0 || (itemGap == 0 && (cell.cellX == 0 || cell.cellX == getCountX() - 1))) {
                readIconInsets(text, cell.width, text.getPaddingTop());
                if (cell.cellY == 0) top = Math.min(top, y + iconInsets.top);
                if (cell.x == 0) left = Math.min(left, iconInsets.left);
                if (cell.x + cell.width == getDesiredWidth()) right = Math.min(right, iconInsets.right);
            }
            if (itemGap > 0 || cell.cellY == getCountY() - 1) {
                int baseline = text.getBaseline();
                String label = text.getText().toString();
                text.getPaint().getTextBounds(label, 0, label.length(), ink);
                int descent = ink.isEmpty() ? text.getPaint().getFontMetricsInt().descent : ink.bottom;
                int end = IconLabels.hiddenOn(text) ? IconLabels.pictureBottom(text)
                        : baseline >= 0 ? baseline + descent : text.getMeasuredHeight();
                tallest = Math.max(tallest, end);
                if (cell.cellY == getCountY() - 1) lastRow = Math.max(lastRow, end);
            }
        }
        firstIconTop = top == Integer.MAX_VALUE ? 0 : top;
        // During drag the outer column may be temporarily empty.
        if (left != Integer.MAX_VALUE) leftIconInset = left;
        if (right != Integer.MAX_VALUE) rightIconInset = right;
        // Use the rendered labels to set the row pitch, independently of workspace padding.
        if (itemGap > 0 && tallest > 0 && getCellHeight() != tallest + itemGap) {
            setCellDimensions(getCellWidth(), tallest + itemGap);
            setFixedSize(getDesiredWidth(), getDesiredHeight());
            super.onMeasure(widthSpec, heightSpec);
        }
        // An empty folder or a temporarily vacant row during a drag still needs its drop area.
        if (lastRow > 0) {
            int bottom = getDesiredHeight() - getCellHeight() + Math.min(lastRow, getCellHeight());
            setMeasuredDimension(getMeasuredWidth(), Math.min(bottom, getMeasuredHeight()));
        }
    }
}
