package com.example.kabsuy.util;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;

import androidx.annotation.RequiresApi;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Shrinks photos before they go to Gemini: a 12-megapixel photo is several MB, but text is
 * still readable at about 1600 px. Smaller requests are faster and stay under the size limit.
 * Call from a background thread.
 */
public final class ImageUtils {

    private ImageUtils() {
    }

    public static byte[] loadAsJpeg(ContentResolver resolver, Uri uri, int maxSide) throws IOException {
        Bitmap bitmap = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                ? decodeWithImageDecoder(resolver, uri, maxSide)   // also applies the photo's rotation
                : decodeWithBitmapFactory(resolver, uri, maxSide);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out);
        bitmap.recycle();
        return out.toByteArray();
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private static Bitmap decodeWithImageDecoder(ContentResolver resolver, Uri uri, int maxSide) throws IOException {
        ImageDecoder.Source source = ImageDecoder.createSource(resolver, uri);
        return ImageDecoder.decodeBitmap(source, (decoder, info, src) -> {
            int width = info.getSize().getWidth();
            int height = info.getSize().getHeight();
            int largest = Math.max(width, height);
            if (largest > maxSide) {
                float scale = maxSide / (float) largest;
                decoder.setTargetSize(Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)));
            }
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        });
    }

    private static Bitmap decodeWithBitmapFactory(ContentResolver resolver, Uri uri, int maxSide) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Not an image: " + uri);
        }
        int sampleSize = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= maxSide) {
            sampleSize *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        Bitmap bitmap;
        try (InputStream in = resolver.openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(in, null, options);
        }
        if (bitmap == null) {
            throw new IOException("Couldn't decode image: " + uri);
        }
        return bitmap;
    }
}
