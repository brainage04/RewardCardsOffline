package com.local.rewardcards;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import com.google.zxing.NotFoundException;

import java.io.IOException;
import java.io.InputStream;

public final class ScreenshotBarcodeDecoder {
    private static final int MAX_IMAGE_DIMENSION = 1800;

    private ScreenshotBarcodeDecoder() {
    }

    public static DecodedBarcode decode(ContentResolver resolver, Uri uri) throws IOException, NotFoundException {
        Bitmap screenshot = decodeSampledBitmap(resolver, uri);
        if (screenshot == null) {
            throw new IOException("The selected file is not a readable image");
        }

        try {
            int width = screenshot.getWidth();
            int height = screenshot.getHeight();
            int[] pixels = new int[width * height];
            screenshot.getPixels(pixels, 0, width, 0, 0, width, height);

            return Barcodes.decode(new Pixels(width, height, pixels));
        } finally {
            screenshot.recycle();
        }
    }

    private static Bitmap decodeSampledBitmap(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) {
                throw new IOException("The selected image could not be opened");
            }
            BitmapFactory.decodeStream(input, null, bounds);
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("The selected file is not a readable image");
        }

        int sampleSize = 1;
        while (Math.max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_IMAGE_DIMENSION) {
            sampleSize *= 2;
        }

        BitmapFactory.Options decoded = new BitmapFactory.Options();
        decoded.inSampleSize = sampleSize;
        decoded.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) {
                throw new IOException("The selected image could not be opened");
            }
            return BitmapFactory.decodeStream(input, null, decoded);
        }
    }
}
