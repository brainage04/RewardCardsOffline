package com.local.rewardcards;

import java.util.Locale;

/**
 * How a card's full-screen page looks: the header colour, the wordmark and the page tint of the
 * brand's own app. A card whose name matches no brand uses its own accent colour and name, so every
 * card still gets the same layout.
 *
 * <p>Brand colours are approximations of each brand's app; changing a look means editing {@link #BRANDS}.
 */
final class CardTheme {
    private static final int WHITE = 0xFFFFFFFF;
    private static final int NEAR_BLACK = 0xFF171717;
    private static final float PAGE_TINT_OF_WHITE = 0.93f;
    private static final double LUMINANCE_FOR_DARK_TEXT = 0.55;

    private record Brand(String[] keywords, String wordmark, int header, int onHeader, int memberCodeLength) {
    }

    private static final Brand[] BRANDS = {
            new Brand(new String[] {"everyday rewards", "woolworths"}, "Everyday Rewards", 0xFFE35205, WHITE, 0),
            new Brand(new String[] {"flybuys", "coles"}, "flybuys", 0xFF0062B8, WHITE, 0),
            new Brand(new String[] {"gelatissimo"}, "Gelatissimo", 0xFFD81B60, WHITE, 4),
            new Brand(new String[] {"boost"}, "boost", 0xFFE40046, WHITE, 0),
            new Brand(new String[] {"kfc"}, "KFC", 0xFFE4002B, WHITE, 0),
            new Brand(new String[] {"priceline"}, "priceline", 0xFFE0007A, WHITE, 0),
            new Brand(new String[] {"ikea"}, "IKEA", 0xFF0058A3, 0xFFFFDA1A, 0),
            new Brand(new String[] {"chemist warehouse"}, "CHEMIST WAREHOUSE", 0xFFD6001C, WHITE, 0),
            new Brand(new String[] {"betty"}, "Betty's Burgers", 0xFFE65F50, WHITE, 0),
    };

    private final String wordmark;
    private final String subtitle;
    private final int header;
    private final int onHeader;
    private final int page;
    private final int memberCodeLength;

    private CardTheme(String wordmark, String subtitle, int header, int onHeader, int memberCodeLength) {
        this.wordmark = wordmark;
        this.subtitle = subtitle;
        this.header = header;
        this.onHeader = onHeader;
        this.page = mix(header, WHITE, PAGE_TINT_OF_WHITE);
        this.memberCodeLength = memberCodeLength;
    }

    static CardTheme forCard(LoyaltyCard card) {
        Brand brand = brandFor(card.name());
        if (brand != null) {
            String name = card.name().trim();
            String subtitle = name.regionMatches(true, 0, brand.wordmark, 0, brand.wordmark.length())
                    ? name.substring(brand.wordmark.length()).trim()
                    : name;
            return new CardTheme(brand.wordmark, subtitle, brand.header, brand.onHeader, brand.memberCodeLength);
        }
        int accent = card.accentColor() | 0xFF000000;
        return new CardTheme(card.name(), "", accent, readableOn(accent), 0);
    }

    /** Digits a member code must have for this brand, or 0 when any length up to the maximum is fine. */
    static int memberCodeLengthFor(String cardName) {
        Brand brand = brandFor(cardName);
        return brand == null ? 0 : brand.memberCodeLength;
    }

    private static Brand brandFor(String cardName) {
        String lowered = cardName.toLowerCase(Locale.ROOT);
        for (Brand brand : BRANDS) {
            for (String keyword : brand.keywords) {
                if (lowered.contains(keyword)) {
                    return brand;
                }
            }
        }
        return null;
    }

    String wordmark() {
        return wordmark;
    }

    /** What the card's name adds to the wordmark ("Sister Club" for "Priceline Sister Club"), else empty. */
    String subtitle() {
        return subtitle;
    }

    int header() {
        return header;
    }

    int onHeader() {
        return onHeader;
    }

    int page() {
        return page;
    }

    /** Whether the status bar icons over the header should be dark. */
    boolean headerIsLight() {
        return luminance(header) > LUMINANCE_FOR_DARK_TEXT;
    }

    /** The header colour, darkened when it is too light to read as text on the white plate. */
    int plateInk() {
        return headerIsLight() ? mix(header, 0xFF000000, 0.6f) : header;
    }

    int memberCodeLength() {
        return memberCodeLength;
    }

    private static int readableOn(int background) {
        return luminance(background) > LUMINANCE_FOR_DARK_TEXT ? NEAR_BLACK : WHITE;
    }

    private static int channel(int color, int shift) {
        return (color >> shift) & 0xFF;
    }

    private static double luminance(int color) {
        return (0.2126 * channel(color, 16) + 0.7152 * channel(color, 8) + 0.0722 * channel(color, 0)) / 255.0;
    }

    private static int mix(int from, int to, float toFraction) {
        float fromFraction = 1f - toFraction;
        int mixed = 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int value = Math.round(channel(from, shift) * fromFraction + channel(to, shift) * toFraction);
            mixed |= value << shift;
        }
        return mixed;
    }
}
