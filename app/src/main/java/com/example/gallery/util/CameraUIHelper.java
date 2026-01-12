package com.example.gallery.util;

import com.google.android.material.button.MaterialButton;
import android.util.Rational;

public class CameraUIHelper {

    private static final Rational RATIO_4_3 = new Rational(4, 3);
    private static final Rational RATIO_16_9 = new Rational(16, 9);

    public static void updateModeButtons(MaterialButton photoButton, 
                                         MaterialButton videoButton, boolean isPhotoMode) {
        if (photoButton == null || videoButton == null) {
            return;
        }

        photoButton.setCheckable(true);
        videoButton.setCheckable(true);

        photoButton.setChecked(isPhotoMode);
        videoButton.setChecked(!isPhotoMode);
    }

    public static void updateAspectRatioButtonStates(MaterialButton button43,
                                                     MaterialButton button169, Rational selectedRatio,
                                                     boolean enabled) {
        if (button43 == null || button169 == null) {
            return;
        }

        button43.setCheckable(true);
        button169.setCheckable(true);

        button43.setChecked(selectedRatio.equals(RATIO_4_3));
        button169.setChecked(selectedRatio.equals(RATIO_16_9));

        button43.setEnabled(enabled);
        button169.setEnabled(enabled);
    }
}
