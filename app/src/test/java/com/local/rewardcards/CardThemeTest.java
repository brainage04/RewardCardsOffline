package com.local.rewardcards;

import com.google.zxing.BarcodeFormat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public final class CardThemeTest {
    private static LoyaltyCard named(String name, int accent) {
        return new LoyaltyCard("c", name, accent, "12345", BarcodeFormat.CODE_128);
    }

    @Test
    public void brandMatchesInsideALongerCardNameAndKeepsTheNameAsSubtitle() {
        CardTheme theme = CardTheme.forCard(named("Priceline Sister Club", 0xFF000000));

        assertEquals("priceline", theme.wordmark());
        assertEquals("Sister Club", theme.subtitle());
    }

    @Test
    public void aCardNamedExactlyLikeItsBrandHasNoSubtitle() {
        assertEquals("", CardTheme.forCard(named("kfc", 0xFF000000)).subtitle());
        assertEquals("", CardTheme.forCard(named("Flybuys", 0xFF000000)).subtitle());
    }

    @Test
    public void unknownCardUsesItsOwnNameAndAccent() {
        CardTheme theme = CardTheme.forCard(named("Kingpin", 0xFF1565C0));

        assertEquals("Kingpin", theme.wordmark());
        assertEquals(0xFF1565C0, theme.header());
    }

    @Test
    public void darkAccentGetsWhiteTextAndStaysTheInkOnThePlate() {
        CardTheme theme = CardTheme.forCard(named("Kingpin", 0xFF1565C0));

        assertFalse(theme.headerIsLight());
        assertEquals(0xFFFFFFFF, theme.onHeader());
        assertEquals(0xFF1565C0, theme.plateInk());
    }

    @Test
    public void lightAccentGetsDarkTextAndDarkInkOnThePlate() {
        CardTheme theme = CardTheme.forCard(named("Kingpin", 0xFFFFEB3B));

        assertTrue(theme.headerIsLight());
        assertEquals(0xFF171717, theme.onHeader());
        assertTrue((theme.plateInk() & 0xFF) < 0x80);
    }

    @Test
    public void gelatissimoWantsFourDigitsAndOtherCardsAcceptAnyLength() {
        assertEquals(4, CardTheme.memberCodeLengthFor("Gelatissimo"));
        assertEquals(4, CardTheme.memberCodeLengthFor("gelatissimo North"));
        assertEquals(0, CardTheme.memberCodeLengthFor("Flybuys"));
    }

    @Test
    public void memberCodesAreOneToEightDigits() {
        assertTrue(LoyaltyCard.isValidMemberCode("1234"));
        assertTrue(LoyaltyCard.isValidMemberCode("0007"));
        assertFalse(LoyaltyCard.isValidMemberCode(""));
        assertFalse(LoyaltyCard.isValidMemberCode("12a4"));
        assertFalse(LoyaltyCard.isValidMemberCode("123456789"));
        assertThrows(IllegalArgumentException.class,
                () -> new LoyaltyCard("c", "Gelatissimo", 0, "1", BarcodeFormat.CODE_128, "12 34"));
    }
}
