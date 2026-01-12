package com.example.gallery.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;

public class AnimationHelper {
    
    public static void showFlashAnimation(@NonNull View flashOverlay) {
        flashOverlay.setVisibility(View.VISIBLE);
        flashOverlay.setAlpha(1.0f);

        ValueAnimator flashAnimator = ValueAnimator.ofFloat(1.0f, 0.0f);
        flashAnimator.setDuration(150);
        flashAnimator.setInterpolator(new DecelerateInterpolator());
        flashAnimator.addUpdateListener(animation -> {
            float alpha = (float) animation.getAnimatedValue();
            flashOverlay.setAlpha(alpha);
        });
        flashAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                flashOverlay.setVisibility(View.GONE);
            }
        });
        flashAnimator.start();
    }
}
