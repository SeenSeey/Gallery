package com.example.gallery.repository;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.example.gallery.model.MediaItem;

import android.widget.ImageView;
import androidx.fragment.app.Fragment;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import java.util.ArrayList;
import java.util.List;

public class MediaLoader {

    private static final ExecutorService executorService = Executors.newSingleThreadExecutor();

    @NonNull
    public static List<MediaItem> loadMediaFiles(@NonNull Context context) {
        List<MediaItem> mediaItems = new ArrayList<>();
        ContentResolver resolver = context.getContentResolver();

        mediaItems.addAll(loadPhotos(resolver));

        mediaItems.addAll(loadVideos(resolver));

        mediaItems.sort((a, b) -> Long.compare(b.getDateModified(), a.getDateModified()));

        return mediaItems;
    }

    private static List<MediaItem> loadPhotos(ContentResolver resolver) {
        List<MediaItem> photos = new ArrayList<>();
        
        String[] projection = {
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.SIZE
        };

        String selection = null;
        String[] selectionArgs = null;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?";
            selectionArgs = new String[]{"%Gallery%"};
        }

        String sortOrder = MediaStore.Images.Media.DATE_MODIFIED + " DESC";

        try (Cursor cursor = resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )) {
            if (cursor != null) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME);
                int dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED);
                int dateModifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED);
                int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE);

                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idColumn);
                    String name = cursor.getString(nameColumn);
                    long dateAdded = cursor.getLong(dateAddedColumn);
                    long dateModified = cursor.getLong(dateModifiedColumn);
                    long size = cursor.getLong(sizeColumn);

                    Uri uri = Uri.withAppendedPath(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        String.valueOf(id)
                    );

                    photos.add(new MediaItem(
                        uri,
                        MediaItem.TYPE_PHOTO,
                        name,
                        dateAdded,
                        dateModified,
                        size
                    ));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return photos;
    }

    private static List<MediaItem> loadVideos(ContentResolver resolver) {
        List<MediaItem> videos = new ArrayList<>();
        
        String[] projection = {
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.SIZE
        };

        String selection = null;
        String[] selectionArgs = null;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = MediaStore.Video.Media.RELATIVE_PATH + " LIKE ?";
            selectionArgs = new String[]{"%Gallery%"};
        }

        String sortOrder = MediaStore.Video.Media.DATE_MODIFIED + " DESC";

        try (Cursor cursor = resolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )) {
            if (cursor != null) {
                int idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int dateAddedColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED);
                int dateModifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED);
                int sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);

                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idColumn);
                    String name = cursor.getString(nameColumn);
                    long dateAdded = cursor.getLong(dateAddedColumn);
                    long dateModified = cursor.getLong(dateModifiedColumn);
                    long size = cursor.getLong(sizeColumn);

                    Uri uri = Uri.withAppendedPath(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        String.valueOf(id)
                    );

                    videos.add(new MediaItem(
                        uri,
                        MediaItem.TYPE_VIDEO,
                        name,
                        dateAdded,
                        dateModified,
                        size
                    ));
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return videos;
    }

    @Nullable
    public static Uri getLatestPhotoUri(@NonNull Context context) {
        ContentResolver resolver = context.getContentResolver();
        
        String[] projection = { MediaStore.Images.Media._ID };
        String selection = null;
        String[] selectionArgs = null;
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = MediaStore.Images.Media.RELATIVE_PATH + " LIKE ?";
            selectionArgs = new String[]{"%Gallery%"};
        }

        String sortOrder = MediaStore.Images.Media.DATE_MODIFIED + " DESC";

        try (Cursor cursor = resolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID));
                return Uri.withAppendedPath(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    String.valueOf(id)
                );
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return null;
    }

    public static void loadLatestPhotoIntoView(@NonNull Fragment fragment, @NonNull ImageView imageView) {
        executorService.execute(() -> {
            Uri latestPhotoUri = getLatestPhotoUri(fragment.requireContext());
            if (fragment.getActivity() != null && fragment.isAdded()) {
                fragment.requireActivity().runOnUiThread(() -> {
                    if (!fragment.isAdded() || fragment.getView() == null) {
                        return;
                    }
                    
                    if (latestPhotoUri != null) {
                        Glide.with(fragment)
                            .load(latestPhotoUri)
                            .centerCrop()
                            .placeholder(android.R.drawable.ic_menu_gallery)
                            .into(imageView);
                    } else {
                        imageView.setImageResource(android.R.drawable.ic_menu_gallery);
                    }
                });
            }
        });
    }
}

