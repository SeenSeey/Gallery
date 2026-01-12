package com.example.gallery.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Rational;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class AspectRatioManager {
    private static final Rational RATIO_4_3 = new Rational(4, 3);
    private static final Rational RATIO_16_9 = new Rational(16, 9);
    
    private static final String KEY_ASPECT_RATIO_NUMERATOR = "aspect_ratio_numerator";
    private static final String KEY_ASPECT_RATIO_DENOMINATOR = "aspect_ratio_denominator";
    private static final String PREF_ASPECT_RATIO_NUMERATOR = "pref_aspect_ratio_numerator";
    private static final String PREF_ASPECT_RATIO_DENOMINATOR = "pref_aspect_ratio_denominator";
    
    private final String preferencesName;
    private Rational currentAspectRatio;
    
    public AspectRatioManager(@NonNull String preferencesName) {
        this.preferencesName = preferencesName;
        this.currentAspectRatio = RATIO_4_3;
    }
    
    public static Rational getRatio4_3() {
        return RATIO_4_3;
    }
    
    public static Rational getRatio16_9() {
        return RATIO_16_9;
    }
    
    @NonNull
    public Rational getCurrentAspectRatio() {
        return currentAspectRatio;
    }
    
    public void setCurrentAspectRatio(@NonNull Rational aspectRatio) {
        this.currentAspectRatio = aspectRatio;
    }
    
    public void restoreFromPreferences(@Nullable Context context) {
        if (context == null) {
            return;
        }
        SharedPreferences prefs = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE);
        int numerator = prefs.getInt(PREF_ASPECT_RATIO_NUMERATOR, 4);
        int denominator = prefs.getInt(PREF_ASPECT_RATIO_DENOMINATOR, 3);
        currentAspectRatio = new Rational(numerator, denominator);
    }
    
    public void saveToPreferences(@Nullable Context context) {
        if (context == null) {
            return;
        }
        SharedPreferences prefs = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE);
        prefs.edit()
            .putInt(PREF_ASPECT_RATIO_NUMERATOR, currentAspectRatio.getNumerator())
            .putInt(PREF_ASPECT_RATIO_DENOMINATOR, currentAspectRatio.getDenominator())
            .apply();
    }
    
    public void restoreFromInstanceState(@Nullable Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            int numerator = savedInstanceState.getInt(KEY_ASPECT_RATIO_NUMERATOR, -1);
            int denominator = savedInstanceState.getInt(KEY_ASPECT_RATIO_DENOMINATOR, -1);
            if (numerator > 0 && denominator > 0) {
                currentAspectRatio = new Rational(numerator, denominator);
            }
        }
    }
    
    public void saveToInstanceState(@NonNull Bundle outState) {
        outState.putInt(KEY_ASPECT_RATIO_NUMERATOR, currentAspectRatio.getNumerator());
        outState.putInt(KEY_ASPECT_RATIO_DENOMINATOR, currentAspectRatio.getDenominator());
    }
}
