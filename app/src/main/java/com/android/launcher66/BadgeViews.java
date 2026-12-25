package com.android.launcher66;

import android.content.ComponentName;
import android.content.Intent;
import android.graphics.drawable.DrawableWrapper;
import android.view.View;
import android.widget.ImageView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The views that show a notification badge, and what they need to be told: which app an icon stands for, and when the number
 * of an app changed ({@link BadgeModel}).
 *
 * <p>The rule (H1): only the views of the apps whose number changed are redrawn. Every icon view that draws a badge
 * ({@code BubbleTextView}, {@code PagedViewIcon}, {@code FolderIcon}) registers itself here while it is on a window; an icon of
 * a bar's list (an ImageView of the recycler lists, in windows of their own) is given its badge by {@link #bindBarIcon}. A
 * registry keeps the hosts weakly, so that nothing is held after a view is gone. Main thread.
 *
 * <p>A badge is sized and placed by the icon as it is drawn, never by the cell the icon stands in: a picture that fills the
 * cell and fits the icon into it counts with the icon's square (the owner, 2026-12-22: too large in the vertical bar).
 */
public final class BadgeViews {

    /** A view that draws a badge. */
    interface Host {
        /** Whether the view shows an app of the set ({@code null}: any). */
        boolean showsPackage(Set<String> packages);

        /** The number may have changed: draw again. */
        void refreshBadge();
    }

    private static final Set<Host> HOSTS = Collections.newSetFromMap(new WeakHashMap<Host, Boolean>());

    private BadgeViews() {
    }

    static void register(Host host) {
        HOSTS.add(host);
    }

    static void unregister(Host host) {
        HOSTS.remove(host);
    }

    /** The views of these apps are drawn again ({@code null}: every view). */
    static void refreshAll(Set<String> packages) {
        for (Host host : new ArrayList<>(HOSTS)) {
            if (packages == null || host.showsPackage(packages)) {
                host.refreshBadge();
            }
        }
    }

    /** The package of an item's intent, or null. */
    static String packageOf(Intent intent) {
        if (intent == null) {
            return null;
        }
        ComponentName component = intent.getComponent();
        return component != null ? component.getPackageName() : intent.getPackage();
    }

    // ------------------------------------------------------------------ the icons of the bars' lists

    /** The badge of one icon in a bar's list: its overlay drawable, and the app the icon stands for. */
    private static final class BarBadge implements Host {
        final ImageView icon;
        final BadgeDrawable drawable;
        String packageName;
        /** Whether the icon is in the horizontal bar, else in the vertical one: which switch it follows. */
        boolean horizontal;

        BarBadge(ImageView icon) {
            this.icon = icon;
            this.drawable = new BadgeDrawable(icon.getContext());
            icon.getOverlay().add(drawable);
            // a new size of the icon places the picture anew: the badge follows it
            icon.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> refreshBadge());
            icon.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                    register(BarBadge.this);
                    refreshBadge();
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    unregister(BarBadge.this);
                }
            });
            drawable.setBounds(0, 0, icon.getWidth(), icon.getHeight());
        }

        @Override
        public boolean showsPackage(Set<String> packages) {
            return packageName != null && packages.contains(packageName);
        }

        @Override
        public void refreshBadge() {
            BadgeModel model = BadgeModel.get();
            BadgeStyle style = model.style(icon.getContext());
            // the bar's switch is asked at every refresh: turned off, it takes the badge off icons already bound
            int count = packageName == null || !style.inBar(horizontal) ? 0 : model.count(packageName);
            // The picture as the ImageView draws it (scaled into its padding), and the seen part of it
            android.graphics.drawable.Drawable picture = icon.getDrawable();
            if (picture != null && picture.getIntrinsicWidth() > 0 && picture.getIntrinsicHeight() > 0) {
                android.graphics.RectF r = new android.graphics.RectF(0, 0, picture.getIntrinsicWidth(),
                        picture.getIntrinsicHeight());
                icon.getImageMatrix().mapRect(r);
                r.offset(icon.getPaddingLeft(), icon.getPaddingTop());
                drawable.setBounds(Math.round(r.left), Math.round(r.top), Math.round(r.right), Math.round(r.bottom));
                drawable.setVisible(IconBounds.of(picture));
            } else if (count > 0 && picture instanceof DrawableWrapper wrapper && wrapper.getDrawable() != null) {
                // A picture that takes the whole cell and fits the icon into it (BarIconImage): the icon's own square
                // counts, not the cell, which is 1.7 times as tall as wide in the vertical bar in portrait. Asked only
                // for a badge that shows, so that an icon without one costs what it did
                android.graphics.Rect inside = wrapper.getDrawable().getBounds();
                drawable.setBounds(inside.left + icon.getPaddingLeft(), inside.top + icon.getPaddingTop(),
                        inside.right + icon.getPaddingLeft(), inside.bottom + icon.getPaddingTop());
                drawable.setVisible(IconBounds.of(wrapper.getDrawable()));
            } else {
                drawable.setBounds(0, 0, icon.getWidth(), icon.getHeight());
                drawable.setVisible(null);
            }
            roomOf(icon, drawable);
            // the text colour of the bars' icons is the home screen's (the icon text colour)
            drawable.set(count, style, horizontal ? BadgePlace.HORIZONTAL_BAR : BadgePlace.VERTICAL_BAR,
                    BadgeModel.iconTextColor(icon.getContext()));
        }
    }

    /**
     * The room a badge in a view's overlay can be drawn in, in the view's coordinates: the parent's area when the parent
     * does not clip its children (a bar's tile: item_app_list, item_left_app_list, which hold the icon alone), else the
     * view's own bounds. What lies past it would be cut off (BadgeGeometry.within).
     */
    static void roomOf(View view, BadgeDrawable drawable) {
        android.view.ViewParent parent = view.getParent();
        if (parent instanceof android.view.ViewGroup && !((android.view.ViewGroup) parent).getClipChildren()) {
            android.view.ViewGroup group = (android.view.ViewGroup) parent;
            float left = group.getScrollX() - view.getLeft();
            float top = group.getScrollY() - view.getTop();
            drawable.setRoom(left, top, left + group.getWidth(), top + group.getHeight());
        } else {
            drawable.setRoom(0, 0, view.getWidth(), view.getHeight());
        }
    }

    /**
     * An icon of a bar's list stands for this app now (a row of the list is bound again for another app, or the same):
     * the badge follows. Call with {@code null} for a row that is no app. Call at every bind, whatever the bar's
     * switch: the badge asks the switch itself ({@link BadgeStyle#inBar}), so a row bound again never keeps the
     * badge of the app it showed before.
     *
     * @param horizontal whether the icon is in the horizontal bar, else in the vertical one
     */
    public static void bindBarIcon(ImageView icon, String packageName, boolean horizontal) {
        Object tag = icon.getTag(R.id.badge_host);
        BarBadge badge;
        if (tag instanceof BarBadge) {
            badge = (BarBadge) tag;
        } else {
            badge = new BarBadge(icon);
            icon.setTag(R.id.badge_host, badge);
        }
        badge.packageName = packageName;
        badge.horizontal = horizontal;
        badge.refreshBadge();
    }
}
