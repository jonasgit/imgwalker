package com.mozoft.imgwalker;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import java.io.IOException;

/** Downloads images and sorts out those that are not worth showing. */
class ImageLoader {
    private static final String TAG = "ImageLoader";

    private static final int MAX_IMAGE_BYTES = 32 * 1024 * 1024;
    private static final int MIN_PIXELS = 60 * 70;
    private static final double MAX_RATIO = 3.0;

    private ImageLoader() {
    }

    /**
     * Returns the next image from the walker that is worth showing, or null if the walker
     * is paused or finished.
     *
     * @param maxSize the length in pixels of the longest side of the screen
     */
    static Bitmap loadNext(PageWalker walker, int maxSize) {
        String address;
        while ((address = walker.nextImage()) != null) {
            try (Download download = Download.open(address)) {
                Bitmap bitmap = decode(download.getBytes(MAX_IMAGE_BYTES), maxSize);
                if (bitmap != null) {
                    Log.d(TAG, "Showing " + address);
                    return bitmap;
                }
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.d(TAG, "Skipping " + address + ": " + e);
            }
        }
        return null;
    }

    private static Bitmap decode(byte[] data, int maxSize) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, options);
        if (!isWorthShowing(options.outWidth, options.outHeight)) {
            return null;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sampleSize(options.outWidth, options.outHeight, maxSize);
        return BitmapFactory.decodeByteArray(data, 0, data.length, options);
    }

    /** Sorts out icons, spacers and banners. */
    static boolean isWorthShowing(int width, int height) {
        if (width <= 0 || height <= 0 || (long) width * height <= MIN_PIXELS) {
            return false;
        }
        return (double) Math.max(width, height) / Math.min(width, height) < MAX_RATIO;
    }

    /** Android refuses to draw very big bitmaps, so scale down what does not fit the screen. */
    static int sampleSize(int width, int height, int maxSize) {
        int sampleSize = 1;
        while (Math.max(width, height) / (sampleSize * 2) >= maxSize) {
            sampleSize *= 2;
        }
        return sampleSize;
    }
}
