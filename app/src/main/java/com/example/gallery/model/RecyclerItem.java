package com.example.gallery.model;

public class RecyclerItem {
    public static final int TYPE_DATE_HEADER = 0;
    public static final int TYPE_MEDIA_ITEM = 1;

    private final int type;
    private String dateHeader;
    private MediaItem mediaItem;

    public RecyclerItem(String dateHeader) {
        this.type = TYPE_DATE_HEADER;
        this.dateHeader = dateHeader;
        this.mediaItem = null;
    }

    public RecyclerItem(MediaItem mediaItem) {
        this.type = TYPE_MEDIA_ITEM;
        this.mediaItem = mediaItem;
        this.dateHeader = null;
    }

    public int getType() {
        return type;
    }

    public String getDateHeader() {
        return dateHeader;
    }

    public MediaItem getMediaItem() {
        return mediaItem;
    }

    public boolean isDateHeader() {
        return type == TYPE_DATE_HEADER;
    }

    public boolean isMediaItem() {
        return type == TYPE_MEDIA_ITEM;
    }
}
