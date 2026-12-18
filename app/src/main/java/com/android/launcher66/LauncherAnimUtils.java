package com.android.launcher66;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.view.View;

import java.util.HashSet;
import java.util.Iterator;

public class LauncherAnimUtils {

    // UWAGA: nie przywracaj pola typu:
    //     private static ViewTreeObserver.OnDrawListener onDrawListener;
    // Anonimowa klasa OnDrawListener trzyma przechwycony View przez syntetyczne pole val$view,
    // a View trzyma mContext == Activity. Statyczne pole = referencja żyjąca tak długo jak
    // proces => wyciek całego Launchera przy każdym obrocie/odtworzeniu Activity.

    static final HashSet<Animator> sAnimators = new HashSet<>();

    static final Animator.AnimatorListener sEndAnimListener = new Animator.AnimatorListener() {
        @Override
        public void onAnimationStart(Animator animation) {
            LauncherAnimUtils.sAnimators.add(animation);
        }

        @Override
        public void onAnimationRepeat(Animator animation) {
        }

        @Override
        public void onAnimationEnd(Animator animation) {
            LauncherAnimUtils.sAnimators.remove(animation);
        }

        @Override
        public void onAnimationCancel(Animator animation) {
            LauncherAnimUtils.sAnimators.remove(animation);
        }
    };

    public static void cancelOnDestroyActivity(Animator a) {
        if (a != null) {
            a.addListener(sEndAnimListener);
        }
    }

    public static void startAnimationAfterNextDraw(final Animator animator, final View view) {
        if (animator == null || view == null) {
            return;
        }

        NextViewPass.draw(view, () -> {
            // A zero duration marks a cancelled transition.
            if (animator.getDuration() != 0) animator.start();
        });
    }

    public static void onDestroyActivity() {
        HashSet<Animator> animators = new HashSet<>(sAnimators);
        Iterator<Animator> it = animators.iterator();
        while (it.hasNext()) {
            Animator a = it.next();
            if (a.isRunning()) {
                a.cancel();
            } else {
                sAnimators.remove(a);
            }
        }
        // cancel() powinien zdjąć animator przez sEndAnimListener, ale jeśli któryś
        // nie wyśle callbacku, statyczny set trzymałby jego target View => Activity.
        sAnimators.clear();
    }

    public static AnimatorSet createAnimatorSet() {
        AnimatorSet anim = new AnimatorSet();
        cancelOnDestroyActivity(anim);
        return anim;
    }

    public static ValueAnimator ofFloat(View target, float... values) {
        ValueAnimator anim = new ValueAnimator();
        anim.setFloatValues(values);
        cancelOnDestroyActivity(anim);
        return anim;
    }

    public static ObjectAnimator ofFloat(View target, String propertyName, float... values) {
        ObjectAnimator anim = new ObjectAnimator();
        anim.setTarget(target);
        anim.setPropertyName(propertyName);
        anim.setFloatValues(values);
        cancelOnDestroyActivity(anim);
        new FirstFrameAnimatorHelper(anim, target);
        return anim;
    }

    public static ObjectAnimator ofPropertyValuesHolder(View target, PropertyValuesHolder... values) {
        ObjectAnimator anim = new ObjectAnimator();
        anim.setTarget(target);
        anim.setValues(values);
        cancelOnDestroyActivity(anim);
        new FirstFrameAnimatorHelper(anim, target);
        return anim;
    }

    public static ObjectAnimator ofPropertyValuesHolder(Object target, View view, PropertyValuesHolder... values) {
        ObjectAnimator anim = new ObjectAnimator();
        anim.setTarget(target);
        anim.setValues(values);
        cancelOnDestroyActivity(anim);
        new FirstFrameAnimatorHelper(anim, view);
        return anim;
    }
}
