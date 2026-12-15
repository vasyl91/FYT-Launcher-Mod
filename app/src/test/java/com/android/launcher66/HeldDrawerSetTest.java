package com.android.launcher66;

import static org.junit.Assert.assertEquals;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * What a set the finger holds tells its listeners (D-145): the drawer's opening or closing, put at the finger's place
 * without being started (Launcher.showHeldDrawerAt, AnimatorSet.setCurrentPlayTime). From Android 14 (the SDK of these
 * tests) such a set tells of a start at its first place, of an end when it is put at its end, and again of a start and
 * an end on the way back; and a held set that a new change cancels tells of its end. Android 13 and older (the 7862)
 * tell of nothing until the set is started. So the drawer's listeners ignore what a held set tells
 * (Launcher.heldByFinger): its end is only the one Launcher.finishHeldDrawer runs, once the finger let the drawer
 * settle, and the home screen and the panes go only then (D-146). If this test fails, the platform tells something
 * else now: look at those listeners again.
 */
@RunWith(RobolectricTestRunner.class)
@Config(application = TestLauncherApplication.class)
public class HeldDrawerSetTest {

    private View mDrawer;
    private final StringBuilder mTold = new StringBuilder();

    private AnimatorSet heldOpening() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        mDrawer = new View(activity);
        AnimatorSet set = new AnimatorSet();
        set.play(ObjectAnimator.ofFloat(mDrawer, "translationY", 1200f, 0f).setDuration(200L));
        set.play(ObjectAnimator.ofFloat(mDrawer, "alpha", 0f, 1f).setDuration(200L));
        set.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationStart(Animator animation) {
                mTold.append(" start");
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                mTold.append(" cancel");
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                mTold.append(" end");
            }
        });
        return set;
    }

    @Test
    public void aHeldSetTellsOfAnEndWhileTheFingerStillHoldsTheDrawer() {
        AnimatorSet set = heldOpening();
        set.setCurrentPlayTime(0L);
        set.setCurrentPlayTime(120L);
        set.setCurrentPlayTime(200L);
        assertEquals("the drawer at the finger's place", 0f, mDrawer.getTranslationY(), 0.5f);
        assertEquals("wholly in, the finger still on the screen", " start end", mTold.toString());

        set.setCurrentPlayTime(100L);
        set.setCurrentPlayTime(0L);
        assertEquals("down again, and at the bottom", " start end start end", mTold.toString());

        set.setCurrentPlayTime(120L);
        set.setCurrentPlayTime(200L);
        mTold.setLength(0);
        set.start();
        set.end();
        assertEquals("the lift (finishHeldDrawer): its own start and end", " start end", mTold.toString());
    }

    @Test
    public void aHeldSetTheNextChangeCancelsTellsOfItsEnd() {
        AnimatorSet set = heldOpening();
        set.setCurrentPlayTime(0L);
        set.setCurrentPlayTime(80L);
        // What the next change does to the set it replaces (Launcher.showAppsCustomizeHelper, hideAppsCustomizeHelper)
        set.setDuration(0L);
        set.cancel();
        assertEquals(" start cancel end", mTold.toString());
    }
}
