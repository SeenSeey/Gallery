package com.example.gallery.model;

import android.net.Uri;

public class MediaItem {
    public static final int TYPE_PHOTO = 0;
    public static final int TYPE_VIDEO = 1;

    private final Uri uri;
    private final int type;
    private final String displayName;
    private final long dateAdded;
    private final long dateModified;
    private final long size;

    public MediaItem(Uri uri, int type, String displayName, long dateAdded, long dateModified, long size) {
        this.uri = uri;
        this.type = type;
        this.displayName = displayName;
        this.dateAdded = dateAdded;
        this.dateModified = dateModified;
        this.size = size;
    }

    public Uri getUri() {
        return uri;
    }

    public int getType() {
        return type;
    }

    public String getDisplayName() {
        return displayName;
    }

    public long getDateAdded() {
        return dateAdded;
    }

    public long getDateModified() {
        return dateModified;
    }

    public long getSize() {
        return size;
    }

    public boolean isPhoto() {
        return type == TYPE_PHOTO;
    }

    public boolean isVideo() {
        return type == TYPE_VIDEO;
    }
}

