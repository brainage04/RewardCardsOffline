package com.local.rewardcards

import com.google.zxing.BarcodeFormat
import java.util.UUID

private val ID_PATTERN = Regex("[a-z0-9_]{1,64}")
private val MEMBER_CODE_PATTERN = Regex("[0-9]{1,${LoyaltyCard.MAX_MEMBER_CODE_LENGTH}}")

/**
 * @property memberCode The short code staff type into the till, or "" when the store scans the barcode instead. Shown instead of
 *   the barcode on the full-screen card.
 */
data class LoyaltyCard @JvmOverloads constructor(
    @get:JvmName("id") val id: String,
    @get:JvmName("name") val name: String,
    @get:JvmName("accentColor") val accentColor: Int,
    @get:JvmName("value") val value: String,
    @get:JvmName("format") val format: BarcodeFormat,
    @get:JvmName("memberCode") val memberCode: String = "",
) {
    init {
        require(memberCode.isEmpty() || isValidMemberCode(memberCode)) { "Member codes are 1 to $MAX_MEMBER_CODE_LENGTH digits" }
        require(isValidId(id)) { "Card IDs use only a-z, 0-9 and _" }
        require(trimmed(name).isNotEmpty()) { "Card name must not be empty" }
        require(value.isNotEmpty()) { "Barcode value must not be empty" }
    }

    fun hasMemberCode(): Boolean = memberCode.isNotEmpty()

    /** Groups linear barcode numbers in fours. 2D payloads (URLs, tokens) are shown as stored. */
    fun displayValue(): String =
        if (Barcodes.isOneDimensional(Barcodes.writableFormat(format))) value.chunked(4).joinToString(" ") else value

    companion object {
        const val MAX_NAME_LENGTH = 40
        const val MAX_VALUE_LENGTH = 512
        const val MAX_MEMBER_CODE_LENGTH = 8

        @JvmStatic
        fun isValidMemberCode(code: String): Boolean = MEMBER_CODE_PATTERN.matches(code)

        @JvmStatic
        fun isValidId(id: String?): Boolean = id != null && ID_PATTERN.matches(id)

        @JvmStatic
        fun newId(): String = "card_" + UUID.randomUUID().toString().replace("-", "")

        /** Java's trim, which stored cards were checked with. Kotlin's also removes non-breaking spaces, which a QR code may hold. */
        fun trimmed(text: String): String = text.trim { it <= ' ' }

        /**
         * Linear barcodes cannot contain whitespace, so any typed spacing is dropped. 2D formats can carry spaces (e.g. a URL or
         * a sentence), so they are only trimmed.
         */
        @JvmStatic
        fun normalizeManualValue(value: String, format: BarcodeFormat): String =
            if (Barcodes.isOneDimensional(format)) value.filterNot(Character::isWhitespace) else trimmed(value)
    }
}
