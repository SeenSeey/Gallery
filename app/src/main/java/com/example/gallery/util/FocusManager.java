package com.example.gallery.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.camera.core.Camera;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.MeteringPointFactory;
import androidx.camera.view.PreviewView;

public class FocusManager {
    
    private static final String TAG = "FocusManager";
    
    private final View focusIndicator;
    private final PreviewView previewView;
    private Camera camera;
    
    private ValueAnimator focusAnimator;
    private ValueAnimator focusAppearAnimator;
    
    public FocusManager(@NonNull View focusIndicator, @NonNull PreviewView previewView) {
        this.focusIndicator = focusIndicator;
        this.previewView = previewView;
    }
    
    public void setCamera(Camera camera) {
        this.camera = camera;
    }
    
    public void performFocus(float x, float y) {
        if (camera == null || previewView == null) {
            return;
        }

        MeteringPointFactory factory = previewView.getMeteringPointFactory();
        if (factory == null) {
            return;
        }

        MeteringPoint point = factory.createPoint(x, y);
        if (point == null) {
            return;
        }

        FocusMeteringAction action = new FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
            .setAutoCancelDuration(2, java.util.concurrent.TimeUnit.SECONDS)
            .build();

        try {
            camera.getCameraControl().startFocusAndMetering(action);
        } catch (Exception e) {
            Log.e(TAG, "Error starting focus and metering", e);
        }
    }
    
    public void showFocusIndicator(float x, float y) {
        if (focusIndicator == null || previewView == null) {
            return;
        }

        cancelAnimations();

        focusIndicator.clearAnimation();
        focusIndicator.setScaleX(1.0f);
        focusIndicator.setScaleY(1.0f);
        focusIndicator.setAlpha(1.0f);
        focusIndicator.setTranslationX(0);
        focusIndicator.setTranslationY(0);

        focusIndicator.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        );

        int indicatorWidth = focusIndicator.getMeasuredWidth();
        int indicatorHeight = focusIndicator.getMeasuredHeight();

        if (indicatorWidth <= 0 || indicatorHeight <= 0) {
            float density = focusIndicator.getResources().getDisplayMetrics().density;
            indicatorWidth = Math.round(100 * density);
            indicatorHeight = Math.round(100 * density);
        }

        ViewGroup parent = (ViewGroup) previewView.getParent();
        if (parent == null || !(parent instanceof androidx.constraintlayout.widget.ConstraintLayout)) {
            return;
        }

        float indicatorX = x - indicatorWidth / 2.0f;
        float indicatorY = y - indicatorHeight / 2.0f;

        int previewWidth = previewView.getWidth();
        int previewHeight = previewView.getHeight();
        if (previewWidth > 0 && previewHeight > 0) {
            float minX = 0;
            float maxX = previewWidth - indicatorWidth;
            float minY = 0;
            float maxY = previewHeight - indicatorHeight;
            
            indicatorX = Math.max(minX, Math.min(indicatorX, maxX));
            indicatorY = Math.max(minY, Math.min(indicatorY, maxY));
        }

        focusIndicator.setTranslationX(indicatorX);
        focusIndicator.setTranslationY(indicatorY);

        focusIndicator.setVisibility(View.VISIBLE);
        focusIndicator.setScaleX(1.5f);
        focusIndicator.setScaleY(1.5f);
        focusIndicator.setAlpha(1.0f);

        startAppearAnimation();
        startFadeAnimation();
    }
    
    private void cancelAnimations() {
        if (focusAnimator != null) {
            focusAnimator.cancel();
            focusAnimator = null;
        }
        if (focusAppearAnimator != null) {
            focusAppearAnimator.cancel();
            focusAppearAnimator = null;
        }
    }
    
    private void startAppearAnimation() {
        focusAppearAnimator = ValueAnimator.ofFloat(1.5f, 1.0f);
        focusAppearAnimator.setDuration(200);
        focusAppearAnimator.setInterpolator(new DecelerateInterpolator());
        focusAppearAnimator.addUpdateListener(animation -> {
            if (focusIndicator != null) {
                float scale = (float) animation.getAnimatedValue();
                focusIndicator.setScaleX(scale);
                focusIndicator.setScaleY(scale);
            }
        });
        focusAppearAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationCancel(Animator animation) {
                if (focusIndicator != null) {
                    focusIndicator.setScaleX(1.0f);
                    focusIndicator.setScaleY(1.0f);
                }
            }
        });
        focusAppearAnimator.start();
    }
    
    private void startFadeAnimation() {
        focusAnimator = ValueAnimator.ofFloat(1.0f, 0.0f);
        focusAnimator.setDuration(1500);
        focusAnimator.setStartDelay(500);
        focusAnimator.setInterpolator(new DecelerateInterpolator());
        focusAnimator.addUpdateListener(animation -> {
            if (focusIndicator != null) {
                float alpha = (float) animation.getAnimatedValue();
                focusIndicator.setAlpha(alpha);
            }
        });
        focusAnimator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (focusIndicator != null) {
                    focusIndicator.setVisibility(View.GONE);
                    focusIndicator.setScaleX(1.0f);
                    focusIndicator.setScaleY(1.0f);
                    focusIndicator.setAlpha(1.0f);
                    focusIndicator.setX(0);
                    focusIndicator.setY(0);
                }
            }
            
            @Override
            public void onAnimationCancel(Animator animation) {
                if (focusIndicator != null) {
                    focusIndicator.setAlpha(1.0f);
                }
            }
        });
        focusAnimator.start();
    }
    
    public void cleanup() {
        cancelAnimations();
    }
}
