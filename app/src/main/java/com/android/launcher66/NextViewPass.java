package com.android.launcher66;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;

/** A single layout or draw callback scoped to the current attachment of a view.
 * The window's observer can outlive the view and even the activity. */
final class NextViewPass implements View.OnAttachStateChangeListener,
        ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnDrawListener {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private final boolean draw;
    private View host;
    private ViewTreeObserver observer;
    private Runnable action;

    static NextViewPass layout(View host, Runnable action) {
        return new NextViewPass(host, action, false);
    }

    static NextViewPass draw(View host, Runnable action) {
        return new NextViewPass(host, action, true);
    }

    private NextViewPass(View host, Runnable action, boolean draw) {
        this.host = host;
        this.action = action;
        this.draw = draw;
        host.addOnAttachStateChangeListener(this);
        if (host.isAttachedToWindow()) onViewAttachedToWindow(host);
    }

    @Override public void onViewAttachedToWindow(View view) {
        if (host == null || observer != null) return;
        observer = view.getViewTreeObserver();
        if (draw) observer.addOnDrawListener(this);
        else observer.addOnGlobalLayoutListener(this);
    }

    @Override public void onViewDetachedFromWindow(View view) { cancel(); }
    @Override public void onGlobalLayout() { runOnce(); }
    @Override public void onDraw() { runOnce(); }

    private void runOnce() {
        Runnable work = action;
        cancel();
        if (work != null) work.run();
    }

    boolean pendingFor(View view) { return host == view && action != null; }

    void cancel() {
        if (host == null) return;
        host.removeOnAttachStateChangeListener(this);
        host = null;
        action = null;
        ViewTreeObserver registered = observer;
        observer = null;
        if (registered == null || !registered.isAlive()) return;
        if (draw) {
            // Android forbids removal during draw dispatch. Never post to the detached view.
            MAIN.post(() -> {
                if (registered.isAlive()) registered.removeOnDrawListener(this);
            });
        } else {
            registered.removeOnGlobalLayoutListener(this);
        }
    }
}
