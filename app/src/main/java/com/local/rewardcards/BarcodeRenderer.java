package com.local.rewardcards;

import android.graphics.Bitmap;
import android.graphics.Color;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;

import java.util.EnumMap;
import java.util.Map;

public final class BarcodeRenderer {
    private BarcodeRenderer() {
    }

    /**
     * Whether {@code value} is valid for exactly {@code format}, without {@link #render}'s
     * Code 128 fallback. Used to reject a number that does not fit the format the user chose.
     */
    public static boolean canEncode(String value, BarcodeFormat format) {
        if (value == null || value.isEmpty() || writableFormat(format) != format) {
            return false;
        }
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        try {
            new MultiFormatWriter().encode(value, format, 1, 1, hints);
            return true;
        } catch (WriterException | IllegalArgumentException exception) {
            return false;
        }
    }

    public static Bitmap render(LoyaltyCard card, int requestedWidth, int requestedHeight) {
        if (requestedWidth <= 0 || requestedHeight <= 0) {
            throw new IllegalArgumentException("Barcode dimensions must be positive");
        }

        BarcodeFormat writableFormat = writableFormat(card.format());
        BarcodeFormat renderedFormat = writableFormat;
        int width = requestedWidth;
        int height = requestedHeight;
        if (isSquareFormat(writableFormat)) {
            int side = Math.min(width, height);
            width = side;
            height = side;
        }

        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.MARGIN, isSquareFormat(writableFormat) ? 2 : 12);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");

        int encodingHeight = isOneDimensionalFormat(writableFormat) ? 1 : height;
        BitMatrix matrix;
        try {
            matrix = new MultiFormatWriter().encode(
                    card.value(), writableFormat, width, encodingHeight, hints);
        } catch (WriterException | IllegalArgumentException exception) {
            if (writableFormat == BarcodeFormat.CODE_128) {
                throw new IllegalArgumentException("This card number cannot be rendered", exception);
            }
            try {
                matrix = new MultiFormatWriter().encode(
                        card.value(), BarcodeFormat.CODE_128, requestedWidth, 1, hints);
                width = requestedWidth;
                height = requestedHeight;
                renderedFormat = BarcodeFormat.CODE_128;
            } catch (WriterException | IllegalArgumentException fallbackException) {
                throw new IllegalArgumentException("This card number cannot be rendered", fallbackException);
            }
        }

        int[] pixels = new int[width * height];
        if (isOneDimensionalFormat(renderedFormat)) {
            for (int x = 0; x < width; x++) {
                pixels[x] = matrix.get(x, 0) ? Color.BLACK : Color.WHITE;
            }
            for (int y = 1; y < height; y++) {
                System.arraycopy(pixels, 0, pixels, y * width, width);
            }
        } else {
            for (int y = 0; y < height; y++) {
                int rowOffset = y * width;
                for (int x = 0; x < width; x++) {
                    pixels[rowOffset + x] = matrix.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }
        }

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
        return bitmap;
    }

    static BarcodeFormat writableFormat(BarcodeFormat detectedFormat) {
        return switch (detectedFormat) {
            case AZTEC, CODABAR, CODE_39, CODE_93, CODE_128, DATA_MATRIX,
                    EAN_8, EAN_13, ITF, PDF_417, QR_CODE, UPC_A, UPC_E -> detectedFormat;
            default -> BarcodeFormat.CODE_128;
        };
    }

    static boolean isOneDimensionalFormat(BarcodeFormat format) {
        return switch (format) {
            case CODABAR, CODE_39, CODE_93, CODE_128, EAN_8, EAN_13,
                    ITF, UPC_A, UPC_E -> true;
            default -> false;
        };
    }

    private static boolean isSquareFormat(BarcodeFormat format) {
        return format == BarcodeFormat.QR_CODE
                || format == BarcodeFormat.DATA_MATRIX
                || format == BarcodeFormat.AZTEC;
    }
}
