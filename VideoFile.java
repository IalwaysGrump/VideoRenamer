package com.videorenamer.model;

import android.net.Uri;
import java.util.Locale;

public class VideoFile {
    private final Uri uri;
    private final String name;
    private final String mimeType;
    private final long size;
    private final long lastModified;

    public VideoFile(Uri uri, String name, String mimeType, long size, long lastModified) {
        this.uri = uri;
        this.name = name;
        this.mimeType = mimeType;
        this.size = size;
        this.lastModified = lastModified;
    }

    public Uri getUri() { return uri; }
    public String getName() { return name; }
    public String getMimeType() { return mimeType; }
    public long getSize() { return size; }
    public long getLastModified() { return lastModified; }

    public String getFormattedSize() {
        if (size <= 0) return "Размер неизвестен";
        double mb = size / (1024.0 * 1024.0);
        if (mb >= 1024) {
            return String.format(Locale.US, "%.2f GB", mb / 1024.0);
        }
        return String.format(Locale.US, "%.1f MB", mb);
    }
}
