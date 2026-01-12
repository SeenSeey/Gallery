package com.example.gallery.util;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class PermissionHelper {

    public static final int PERMISSION_REQUEST_CODE = 100;
    public static final int PERMISSION_REQUEST_CODE_PHOTO = 101;
    public static final int PERMISSION_REQUEST_CODE_VIDEO = 102;

    public static boolean checkAndRequestPhotoPermissions(Activity activity) {
        List<String> permissionsNeeded = new ArrayList<>();

        if (!hasCameraPermission(activity)) {
            permissionsNeeded.add(Manifest.permission.CAMERA);
        }

        addMediaReadPermissions(activity, permissionsNeeded);

        if (!permissionsNeeded.isEmpty()) {
            ActivityCompat.requestPermissions(activity,
                    permissionsNeeded.toArray(new String[0]),
                    PERMISSION_REQUEST_CODE_PHOTO);
            return false;
        }

        return true;
    }

    public static boolean checkAndRequestVideoPermissions(Activity activity) {
        List<String> permissionsNeeded = new ArrayList<>();

        if (!hasCameraPermission(activity)) {
            permissionsNeeded.add(Manifest.permission.CAMERA);
        }

        addMediaReadPermissions(activity, permissionsNeeded);

        if (!hasAudioPermission(activity)) {
            permissionsNeeded.add(Manifest.permission.RECORD_AUDIO);
        }

        if (!permissionsNeeded.isEmpty()) {
            ActivityCompat.requestPermissions(activity,
                    permissionsNeeded.toArray(new String[0]),
                    PERMISSION_REQUEST_CODE_VIDEO);
            return false;
        }

        return true;
    }

    public static boolean hasPermanentlyDeniedPermissions(Activity activity, 
                                                          String[] permissions, 
                                                          int[] grantResults) {
        for (int i = 0; i < permissions.length; i++) {
            if (grantResults[i] == PackageManager.PERMISSION_DENIED) {
                if (!ActivityCompat.shouldShowRequestPermissionRationale(activity, permissions[i])) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void openAppSettings(Activity activity) {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        Uri uri = Uri.fromParts("package", activity.getPackageName(), null);
        intent.setData(uri);
        activity.startActivity(intent);
    }

    public static boolean checkAndRequestPermissions(Activity activity) {
        return checkAndRequestVideoPermissions(activity);
    }

    public static boolean hasPhotoPermissions(Activity activity) {
        if (!hasCameraPermission(activity)) {
            return false;
        }
        return hasMediaReadPermissions(activity);
    }

    public static boolean hasVideoPermissions(Activity activity) {
        if (!hasCameraPermission(activity)) {
            return false;
        }
        if (!hasAudioPermission(activity)) {
            return false;
        }
        return hasMediaReadPermissions(activity);
    }

    public static boolean hasMediaReadPermissions(Activity activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.READ_MEDIA_IMAGES)
                    != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.READ_MEDIA_VIDEO)
                    != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return ContextCompat.checkSelfPermission(activity, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public static boolean hasAllPermissions(Activity activity) {
        return hasVideoPermissions(activity);
    }

    public static boolean hasCameraPermission(Activity activity) {
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasAudioPermission(Activity activity) {
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static void addMediaReadPermissions(Activity activity, List<String> permissionsNeeded) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.READ_MEDIA_IMAGES)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.READ_MEDIA_IMAGES);
            }
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.READ_MEDIA_VIDEO)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.READ_MEDIA_VIDEO);
            }
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.READ_EXTERNAL_STORAGE);
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    ContextCompat.checkSelfPermission(activity, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            }
        }
    }
}

