package com.example.gallery.repository;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.ImageCapture;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MediaRepository {
    private static final String TAG = "MediaRepository";
    private static final String MEDIA_DIR = "Gallery";

    @Nullable
    public static Uri saveVideo(@NonNull Context context, @NonNull File videoFile) {
        if (!videoFile.exists()) {
            return null;
        }

        ContentResolver resolver = context.getContentResolver();
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String fileName = "VID_" + timeStamp + ".mp4";

        ContentValues contentValues = new ContentValues();
        contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
        contentValues.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/" + MEDIA_DIR);
            contentValues.put(MediaStore.MediaColumns.IS_PENDING, 1);
        } else {
            File moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES);
            File galleryDir = new File(moviesDir, MEDIA_DIR);
            if (!galleryDir.exists()) {
                galleryDir.mkdirs();
            }
            File targetFile = new File(galleryDir, fileName);
            contentValues.put(MediaStore.MediaColumns.DATA, targetFile.getAbsolutePath());
        }

        Uri videoUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues);
        
        if (videoUri != null) {
            try (InputStream inputStream = new java.io.FileInputStream(videoFile);
                 OutputStream outputStream = resolver.openOutputStream(videoUri)) {
                
                if (outputStream != null) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    long totalBytes = 0;
                    while ((bytesRead = inputStream.read(buffer)) != -1) {
                        outputStream.write(buffer, 0, bytesRead);
                        totalBytes += bytesRead;
                    }
                    outputStream.flush();

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        contentValues.clear();
                        contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0);
                        resolver.update(videoUri, contentValues, null, null);
                    }

                    videoFile.delete();

                    resolver.notifyChange(videoUri, null);
                    resolver.notifyChange(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, null);
                    
                    return videoUri;
                }
            } catch (IOException e) {
                Log.e(TAG, "Error saving video", e);
                if (videoUri != null) {
                    resolver.delete(videoUri, null, null);
                }
            }
        }
        
        return null;
    }
    
    @NonNull
    public static ImageCapture.OutputFileOptions createPhotoOutputOptions(@NonNull ContentResolver contentResolver) {
        String name = "IMG_" + System.currentTimeMillis() + ".jpg";
        ContentValues contentValues = new ContentValues();
        contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        contentValues.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.put(MediaStore.MediaColumns.RELATIVE_PATH, 
                Environment.DIRECTORY_PICTURES + "/" + MEDIA_DIR);
        }
        
        return new ImageCapture.OutputFileOptions.Builder(
            contentResolver,
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        ).build();
    }
}