package com.example.kabsuy.util;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Reads files the user picked (PDFs) into memory. Call from a background thread. */
public final class FileUtils {

    private FileUtils() {
    }

    /** Thrown when a file is bigger than the limit passed to {@link #readBytes}. */
    public static class FileTooLargeException extends IOException {
        public FileTooLargeException(long maxBytes) {
            super("File is larger than " + maxBytes + " bytes");
        }
    }

    public static byte[] readBytes(ContentResolver resolver, Uri uri, long maxBytes) throws IOException {
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) {
                throw new IOException("Couldn't open " + uri);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            long total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new FileTooLargeException(maxBytes);
                }
                out.write(buffer, 0, read);
            }
            return out.toByteArray();
        }
    }

    /** The file name shown in the picker, e.g. "Lecture 3.pdf", or the URI if it has none. */
    public static String getDisplayName(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(0);
                if (name != null) {
                    return name;
                }
            }
        } catch (RuntimeException ignored) {
            // Some providers don't support the query; fall through.
        }
        String last = uri.getLastPathSegment();
        return last != null ? last : uri.toString();
    }
}
