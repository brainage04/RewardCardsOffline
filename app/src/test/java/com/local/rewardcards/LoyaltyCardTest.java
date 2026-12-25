package com.local.rewardcards;

import com.google.zxing.BarcodeFormat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public final class LoyaltyCardTest {
    @Test
    public void manualEntryIgnoresSpacingButPreservesLeadingZeroes() {
        assertEquals("001234567890",
                LoyaltyCard.normalizeManualValue(" 0012 3456\t7890\n", BarcodeFormat.CODE_128));
    }

    @Test
    public void manualEntryKeepsInnerSpacesFor2dFormats() {
        assertEquals("MEMBER 42", LoyaltyCard.normalizeManualValue("  MEMBER 42 ", BarcodeFormat.QR_CODE));
    }

    @Test
    public void displayValueGroupsLinearNumbersWithoutChangingBarcodeData() {
        LoyaltyCard card = card("0012345678901", BarcodeFormat.CODE_128);

        assertEquals("0012345678901", card.value());
        assertEquals("0012 3456 7890 1", card.displayValue());
    }

    @Test
    public void displayValueLeaves2dPayloadsUngrouped() {
        assertEquals("https://example.com/m/1",
                card("https://example.com/m/1", BarcodeFormat.QR_CODE).displayValue());
    }

    @Test
    public void unsupportedDetectedFormatFallsBackToCode128() {
        assertEquals(BarcodeFormat.CODE_128, Barcodes.writableFormat(BarcodeFormat.RSS_14));
        assertEquals(BarcodeFormat.EAN_13, Barcodes.writableFormat(BarcodeFormat.EAN_13));
    }

    @Test
    public void canEncodeRejectsValuesThatDoNotFitTheChosenFormat() {
        assertTrue(Barcodes.canEncode("9340000000008", BarcodeFormat.EAN_13));
        assertFalse(Barcodes.canEncode("9340000000001", BarcodeFormat.EAN_13));
        assertTrue(Barcodes.canEncode("#ABC1234567?", BarcodeFormat.CODE_128));
        assertTrue(Barcodes.canEncode("https://example.com/m/1", BarcodeFormat.QR_CODE));
        assertFalse(Barcodes.canEncode("", BarcodeFormat.CODE_128));
        assertFalse(Barcodes.canEncode("123", BarcodeFormat.RSS_14));
    }

    @Test
    public void generatedIdsAreValidAndDistinct() {
        String first = LoyaltyCard.newId();
        String second = LoyaltyCard.newId();
        assertTrue(LoyaltyCard.isValidId(first));
        assertNotEquals(first, second);
        assertFalse(LoyaltyCard.isValidId("bad,id"));
        assertThrows(IllegalArgumentException.class,
                () -> new LoyaltyCard("x", " ", 0, "1", BarcodeFormat.CODE_128));
    }

    @Test
    public void legacySlotKeysStayValidCardIds() {
        for (CardPreset preset : CardPreset.values()) {
            assertTrue(preset.storageKey(), LoyaltyCard.isValidId(preset.storageKey()));
        }
    }

    @Test
    public void presetsMatchTypedNamesIgnoringCaseAndSpacing() {
        assertEquals(CardPreset.BETTYS_BURGERS, CardPreset.fromDisplayName(" betty's burgers "));
        assertEquals(CardPreset.GELATISSIMO, CardPreset.fromDisplayName("Gelatissimo"));
        assertNull(CardPreset.fromDisplayName("Kingpin"));
    }

    private static LoyaltyCard card(String value, BarcodeFormat format) {
        return new LoyaltyCard("test", "Test", 0xFF000000, value, format);
    }
}
