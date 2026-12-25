package com.android.launcher66.settings;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;

import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;

import java.util.ArrayList;
import java.util.List;

/**
 * Opens and closes the shortcuts under an app's name on the page "Shortcuts" as one movement (the owner, 2026-12-26: they
 * came up behind the names of the next apps, which made room for them only a moment later).
 *
 * <p>The rules:
 * <ul>
 *   <li>Everything moves at once, in {@link #MS}: the rows below slide away and uncover the shortcuts lying under them, or
 *       come back over them. At no moment does a shortcut show outside of the room that is there for it, so two rows are
 *       never drawn over each other.</li>
 *   <li>The shortcuts belong to their app: where its row slides, because another app above it closes, they go with it.</li>
 *   <li>An app that comes or goes with the search fades where it stands.</li>
 *   <li>A row whose content changes stays the same view, so its arrow can turn meanwhile ({@link GestureAppRow#arrow}).</li>
 * </ul>
 * As with every animator of a list, one that is asked for something new ends what still runs for that row.
 */
final class GestureRowsAnimator extends SimpleItemAnimator {

    static final long MS = 280;

    private enum Kind { ADD, REMOVE, MOVE }

    private static final class Step {
        final GestureAppRow row;
        final Kind kind;
        /** A moved row begins this far from where it ends. */
        final float from;
        /** Of shortcuts: how far their app's row still is from where it ends, at the beginning. */
        float app;
        /** Of shortcuts: the first row below them, whose upper edge is the end of their room; null at the end of the list. */
        View below;
        /** Of shortcuts: where they begin and end, all those of the app together. */
        int top, bottom;

        Step(RecyclerView.ViewHolder row, Kind kind, float from) {
            this.row = (GestureAppRow) row;
            this.kind = kind;
            this.from = from;
        }

        boolean shortcut() {
            return kind != Kind.MOVE && row.shortcut != null;
        }
    }

    private final List<Step> waiting = new ArrayList<>();
    private final List<Step> running = new ArrayList<>();
    private ValueAnimator clock;

    GestureRowsAnimator() {
        // The same view is bound again
        setSupportsChangeAnimations(false);
    }

    @Override
    public boolean animateAdd(RecyclerView.ViewHolder holder) {
        endAnimation(holder);
        Step step = new Step(holder, Kind.ADD, 0);
        // Until the first step nothing of it is seen
        holder.itemView.setAlpha(0);
        return waiting.add(step);
    }

    @Override
    public boolean animateRemove(RecyclerView.ViewHolder holder) {
        endAnimation(holder);
        return waiting.add(new Step(holder, Kind.REMOVE, 0));
    }

    @Override
    public boolean animateMove(RecyclerView.ViewHolder holder, int fromX, int fromY, int toX, int toY) {
        float from = fromY + holder.itemView.getTranslationY() - toY;
        endAnimation(holder);
        if (from == 0) {
            dispatchMoveFinished(holder);
            return false;
        }
        holder.itemView.setTranslationY(from);
        return waiting.add(new Step(holder, Kind.MOVE, from));
    }

    @Override
    public boolean animateChange(RecyclerView.ViewHolder old, RecyclerView.ViewHolder now, int fromLeft, int fromTop,
                                 int toLeft, int toTop) {
        if (old == now) return animateMove(old, fromLeft, fromTop, toLeft, toTop);
        dispatchChangeFinished(old, true);
        if (now != null) dispatchChangeFinished(now, false);
        return false;
    }

    @Override
    public void runPendingAnimations() {
        if (waiting.isEmpty()) return;
        if (clock != null) {
            // What still runs has no part in the new movement
            clock.cancel();
        }
        running.addAll(waiting);
        waiting.clear();
        for (Step step : running) if (step.shortcut()) place(step);
        clock = ValueAnimator.ofFloat(0, 1).setDuration(MS);
        clock.setInterpolator(new PathInterpolator(.4f, 0, .2f, 1));
        clock.addUpdateListener(now -> show((float) now.getAnimatedValue()));
        clock.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                clock = null;
                while (!running.isEmpty()) finish(running, running.get(running.size() - 1));
                finished();
            }
        });
        show(0);
        clock.start();
    }

    /** Finds the room of the shortcuts: where they all are, their app's row above and the next row below. */
    private void place(Step step) {
        step.top = Integer.MAX_VALUE;
        step.bottom = Integer.MIN_VALUE;
        for (Step other : running) {
            if (!other.row.owner.equals(step.row.owner)) continue;
            if (other.kind == Kind.MOVE && other.row.shortcut == null) step.app = other.from;
            if (other.kind != step.kind || !other.shortcut()) continue;
            step.top = Math.min(step.top, other.row.itemView.getTop());
            step.bottom = Math.max(step.bottom, other.row.itemView.getBottom());
        }
        if (!(step.row.itemView.getParent() instanceof ViewGroup list)) return;
        int nearest = Integer.MAX_VALUE;
        for (int i = 0; i < list.getChildCount(); i++) {
            View view = list.getChildAt(i);
            Step own = null;
            for (Step other : running) if (other.row.itemView == view) own = other;
            if (own != null && own.kind != Kind.MOVE) continue;
            // Those that go are where they were before, those that come where they will be
            int top = view.getTop() + (own != null && step.kind == Kind.REMOVE ? Math.round(own.from) : 0);
            if (top >= step.bottom && top < nearest) {
                nearest = top;
                step.below = view;
            }
        }
    }

    /** @param part of the whole movement, 0 to 1 */
    private void show(float part) {
        for (Step step : running) {
            if (step.kind == Kind.MOVE) step.row.itemView.setTranslationY(step.from * (1 - part));
        }
        for (Step step : running) {
            if (step.kind == Kind.MOVE) continue;
            View view = step.row.itemView;
            float there = step.kind == Kind.ADD ? part : 1 - part;
            view.setAlpha(there);
            if (!step.shortcut()) continue;
            view.setTranslationY(step.kind == Kind.ADD ? step.app * (1 - part) : -step.app * part);
            float end = step.below != null ? step.below.getTop() + step.below.getTranslationY()
                    : step.top + view.getTranslationY() + (step.bottom - step.top) * there;
            float room = end - view.getTop() - view.getTranslationY();
            view.setClipBounds(new Rect(0, 0, view.getWidth(), Math.max(0, Math.min(view.getHeight(), (int) Math.floor(room)))));
        }
    }

    private void finish(List<Step> from, Step step) {
        from.remove(step);
        View view = step.row.itemView;
        view.setTranslationY(0);
        view.setAlpha(1);
        view.setClipBounds(null);
        switch (step.kind) {
            case ADD -> dispatchAddFinished(step.row);
            case REMOVE -> dispatchRemoveFinished(step.row);
            case MOVE -> dispatchMoveFinished(step.row);
        }
    }

    private void finished() {
        if (!isRunning()) dispatchAnimationsFinished();
    }

    @Override
    public void endAnimation(RecyclerView.ViewHolder holder) {
        for (List<Step> steps : List.of(waiting, running)) {
            for (int i = steps.size() - 1; i >= 0; i--) if (steps.get(i).row == holder) finish(steps, steps.get(i));
        }
        finished();
    }

    @Override
    public void endAnimations() {
        if (clock != null) clock.cancel();
        while (!waiting.isEmpty()) finish(waiting, waiting.get(waiting.size() - 1));
        finished();
    }

    @Override
    public boolean isRunning() {
        return !waiting.isEmpty() || !running.isEmpty();
    }
}
