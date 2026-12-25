package com.local.rewardcards;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.zxing.BarcodeFormat;

import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public final class OfflineCardInstrumentedTest {
    @Test
    public void repositoryRoundTripStaysInAppPrivateStorage() {
        CardRepository repository = new CardRepository(context());
        LoyaltyCard expected = new LoyaltyCard(
                LoyaltyCard.newId(),
                "Round trip",
                0xFF1565C0,
                "6014355512345678",
                BarcodeFormat.CODE_128);

        try {
            repository.save(expected);
            LoyaltyCard actual = repository.get(expected.id());
            assertNotNull(actual);
            assertEquals(expected.name(), actual.name());
            assertEquals(expected.accentColor(), actual.accentColor());
            assertEquals(expected.value(), actual.value());
            assertEquals(expected.format(), actual.format());

            int testWidgetId = 987654;
            repository.assignWidget(testWidgetId, expected.id());
            assertEquals(expected.id(), repository.widgetCardId(testWidgetId));
            repository.deleteWidget(testWidgetId);
            assertNull(repository.widgetCardId(testWidgetId));
        } finally {
            repository.delete(expected.id());
        }
        assertNull(repository.get(expected.id()));
    }

    @Test
    public void fixedSlotCardsMigrateWithTheirWidgetsAndMoreCardsCanFollow() {
        SharedPreferences preferences =
                context().getSharedPreferences("local_reward_cards", Context.MODE_PRIVATE);
        Map<String, ?> saved = new HashMap<>(preferences.getAll());
        try {
            SharedPreferences.Editor legacy = preferences.edit().clear();
            for (CardPreset preset : CardPreset.values()) {
                legacy.putString(preset.storageKey() + ".value", "1234" + preset.ordinal());
                legacy.putString(preset.storageKey() + ".format", "CODE_128");
            }
            legacy.putString("widget.16", CardPreset.BETTYS_BURGERS.storageKey());
            assertTrue(legacy.commit());

            CardRepository repository = new CardRepository(context());
            List<LoyaltyCard> migrated = repository.savedCards();
            assertEquals(CardPreset.values().length, migrated.size());
            for (CardPreset preset : CardPreset.values()) {
                LoyaltyCard card = migrated.get(preset.ordinal());
                assertEquals(preset.storageKey(), card.id());
                assertEquals(preset.displayName(), card.name());
                assertEquals(preset.accentColor(), card.accentColor());
                assertEquals("1234" + preset.ordinal(), card.value());
            }
            assertEquals(CardPreset.BETTYS_BURGERS.storageKey(), repository.widgetCardId(16));

            for (int extra = 0; extra < 3; extra++) {
                repository.save(new LoyaltyCard(
                        LoyaltyCard.newId(), "Extra " + extra, 0xFF2E7D32, "99" + extra, BarcodeFormat.CODE_128));
            }
            // A second repository (as a widget update creates) must not migrate again.
            assertEquals(CardPreset.values().length + 3, new CardRepository(context()).savedCards().size());
        } finally {
            SharedPreferences.Editor restore = preferences.edit().clear();
            for (Map.Entry<String, ?> entry : saved.entrySet()) {
                if (entry.getValue() instanceof String value) {
                    restore.putString(entry.getKey(), value);
                } else if (entry.getValue() instanceof Integer value) {
                    restore.putInt(entry.getKey(), value);
                }
            }
            restore.commit();
        }
    }

    @Test
    public void renderedBarcodesCanBeRecoveredFromFullScreenshots() throws Exception {
        assertScreenshotRoundTrip(card("9340000000001", BarcodeFormat.CODE_128));
        assertScreenshotRoundTrip(card("9340000000008", BarcodeFormat.EAN_13));
        assertScreenshotRoundTrip(card("https://example.com/member/42", BarcodeFormat.QR_CODE));
    }

    private static LoyaltyCard card(String value, BarcodeFormat format) {
        return new LoyaltyCard("screenshot_test", "Screenshot test", 0xFF000000, value, format);
    }

    private void assertScreenshotRoundTrip(LoyaltyCard expected) throws Exception {
        Bitmap barcode = BarcodeRenderer.render(expected, 700, 220);
        Bitmap screenshot = Bitmap.createBitmap(1080, 2200, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(screenshot);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(barcode, 190f, 900f, null);

        File imageFile = new File(
                context().getCacheDir(),
                "barcode-screenshot-" + expected.format().name() + ".png");
        try (FileOutputStream output = new FileOutputStream(imageFile)) {
            assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output));
        } finally {
            barcode.recycle();
            screenshot.recycle();
        }

        try {
            DecodedBarcode decoded = ScreenshotBarcodeDecoder.decode(
                    context().getContentResolver(),
                    Uri.fromFile(imageFile));
            assertEquals(expected.value(), decoded.value());
            assertEquals(expected.format(), decoded.format());
        } finally {
            assertTrue(imageFile.delete() || !imageFile.exists());
        }
    }

    @Test
    public void packagedAppHasNoPermissionsAndCannotBeBackedUp() throws Exception {
        PackageManager manager = context().getPackageManager();
        PackageInfo packageInfo = manager.getPackageInfo(
                context().getPackageName(),
                PackageManager.GET_PERMISSIONS);
        // AndroidX declares this signature permission for the app itself.
        String own = context().getPackageName() + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION";
        assertArrayEquals(new String[] {own}, packageInfo.requestedPermissions);

        ApplicationInfo applicationInfo = manager.getApplicationInfo(context().getPackageName(), 0);
        assertEquals(0, applicationInfo.flags & ApplicationInfo.FLAG_ALLOW_BACKUP);
    }

    private Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }
}
