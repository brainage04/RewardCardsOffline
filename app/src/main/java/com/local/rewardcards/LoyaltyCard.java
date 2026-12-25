package com.local.rewardcards;

import com.google.zxing.BarcodeFormat;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public final class LoyaltyCard {
    public static final int MAX_NAME_LENGTH = 40;
    public static final int MAX_VALUE_LENGTH = 512;
    public static final int MAX_MEMBER_CODE_LENGTH = 8;
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_]{1,64}");
    private static final Pattern MEMBER_CODE_PATTERN =
            Pattern.compile("[0-9]{1," + MAX_MEMBER_CODE_LENGTH + "}");

    private final String id;
    private final String name;
    private final int accentColor;
    private final String value;
    private final BarcodeFormat format;
    private final String memberCode;

    public LoyaltyCard(String id, String name, int accentColor, String value, BarcodeFormat format) {
        this(id, name, accentColor, value, format, "");
    }

    /**
     * @param memberCode the short code staff type into the till, or "" when the store scans the
     *     barcode instead. Shown instead of the barcode on the full-screen card.
     */
    public LoyaltyCard(
            String id, String name, int accentColor, String value, BarcodeFormat format, String memberCode) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.accentColor = accentColor;
        this.value = Objects.requireNonNull(value, "value");
        this.format = Objects.requireNonNull(format, "format");
        this.memberCode = Objects.requireNonNull(memberCode, "memberCode");
        if (!memberCode.isEmpty() && !isValidMemberCode(memberCode)) {
            throw new IllegalArgumentException(
                    "Member codes are 1 to " + MAX_MEMBER_CODE_LENGTH + " digits");
        }
        if (!isValidId(id)) {
            throw new IllegalArgumentException("Card IDs use only a-z, 0-9 and _");
        }
        if (name.trim().isEmpty()) {
            throw new IllegalArgumentException("Card name must not be empty");
        }
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Barcode value must not be empty");
        }
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public int accentColor() {
        return accentColor;
    }

    public String value() {
        return value;
    }

    public BarcodeFormat format() {
        return format;
    }

    public String memberCode() {
        return memberCode;
    }

    public boolean hasMemberCode() {
        return !memberCode.isEmpty();
    }

    public LoyaltyCard withBarcode(String newValue, BarcodeFormat newFormat) {
        return new LoyaltyCard(id, name, accentColor, newValue, newFormat, memberCode);
    }

    public static boolean isValidMemberCode(String code) {
        return code != null && MEMBER_CODE_PATTERN.matcher(code).matches();
    }

    /** Groups linear barcode numbers in fours; 2D payloads (URLs, tokens) are shown as stored. */
    public String displayValue() {
        if (!BarcodeRenderer.isOneDimensionalFormat(BarcodeRenderer.writableFormat(format))) {
            return value;
        }
        StringBuilder grouped = new StringBuilder(value.length() + value.length() / 4);
        for (int index = 0; index < value.length(); index++) {
            if (index > 0 && index % 4 == 0) {
                grouped.append(' ');
            }
            grouped.append(value.charAt(index));
        }
        return grouped.toString();
    }

    public static boolean isValidId(String id) {
        return id != null && ID_PATTERN.matcher(id).matches();
    }

    public static String newId() {
        return "card_" + UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * Linear barcodes cannot contain whitespace, so any typed spacing is dropped. 2D formats can
     * carry spaces (e.g. a URL or a sentence), so they are only trimmed.
     */
    public static String normalizeManualValue(String value, BarcodeFormat format) {
        if (value == null) {
            return "";
        }
        if (!BarcodeRenderer.isOneDimensionalFormat(format)) {
            return value.trim();
        }
        StringBuilder normalized = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (!Character.isWhitespace(character)) {
                normalized.append(character);
            }
        }
        return normalized.toString();
    }
}
