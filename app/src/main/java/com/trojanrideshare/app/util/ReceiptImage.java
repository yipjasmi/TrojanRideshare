package com.trojanrideshare.app.util;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Shrinks a picked receipt photo to a JPEG small enough to store with the ride. */
public final class ReceiptImage {
    /** Long edge in pixels. Plenty to read a receipt total. */
    static final int MAX_EDGE = 1280;
    private static final int START_QUALITY = 85;
    private static final int MIN_QUALITY = 40;

    private ReceiptImage() {}

    /** Returns JPEG bytes no larger than {@code maxBytes}, or throws if that is not possible. */
    public static byte[] compress(ContentResolver resolver, Uri uri, int maxBytes)
            throws IOException {
        Bitmap bitmap = decode(resolver, uri);
        try {
            for (int quality = START_QUALITY; quality >= MIN_QUALITY; quality -= 15) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out);
                if (out.size() <= maxBytes) {
                    return out.toByteArray();
                }
            }
        } finally {
            bitmap.recycle();
        }
        throw new IOException("Receipt photo is too large even after compression");
    }

    private static Bitmap decode(ContentResolver resolver, Uri uri) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder also applies the photo's EXIF rotation.
            return ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(resolver, uri),
                    (decoder, info, source) -> {
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                        int[] size = targetSize(info.getSize().getWidth(), info.getSize().getHeight());
                        decoder.setTargetSize(size[0], size[1]);
                    }
            );
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight);
        Bitmap sampled;
        try (InputStream in = resolver.openInputStream(uri)) {
            sampled = BitmapFactory.decodeStream(in, null, options);
        }
        if (sampled == null) {
            throw new IOException("Could not read the receipt photo");
        }
        int[] size = targetSize(sampled.getWidth(), sampled.getHeight());
        if (size[0] == sampled.getWidth() && size[1] == sampled.getHeight()) {
            return sampled;
        }
        Bitmap scaled = Bitmap.createScaledBitmap(sampled, size[0], size[1], true);
        sampled.recycle();
        return scaled;
    }

    /** Scales {@code width} x {@code height} down so the long edge is at most {@link #MAX_EDGE}. */
    static int[] targetSize(int width, int height) {
        int longEdge = Math.max(width, height);
        if (longEdge <= MAX_EDGE || longEdge <= 0) {
            return new int[] {Math.max(width, 1), Math.max(height, 1)};
        }
        double scale = (double) MAX_EDGE / longEdge;
        return new int[] {
                Math.max(1, (int) Math.round(width * scale)),
                Math.max(1, (int) Math.round(height * scale))
        };
    }

    /** The largest power of two that keeps the long edge at or above {@link #MAX_EDGE}. */
    static int sampleSize(int width, int height) {
        int sample = 1;
        int longEdge = Math.max(width, height);
        while (longEdge / (sample * 2) >= MAX_EDGE) {
            sample *= 2;
        }
        return sample;
    }
}
