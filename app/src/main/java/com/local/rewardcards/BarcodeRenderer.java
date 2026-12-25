package com.local.rewardcards;

import android.graphics.Bitmap;

/** Draws a card's barcode for the home-screen widget. */
public final class BarcodeRenderer {
    private BarcodeRenderer() {
    }

    public static Bitmap render(LoyaltyCard card, int requestedWidth, int requestedHeight) {
        Pixels pixels = Barcodes.render(card, requestedWidth, requestedHeight);
        return Bitmap.createBitmap(pixels.argb(), pixels.width(), pixels.height(), Bitmap.Config.ARGB_8888);
    }
}
