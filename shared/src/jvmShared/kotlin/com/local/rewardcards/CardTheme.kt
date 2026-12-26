package com.local.rewardcards

import java.util.Locale
import kotlin.math.roundToInt

private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()
private const val NEAR_BLACK = 0xFF171717.toInt()
private const val PAGE_TINT_OF_WHITE = 0.93f
private const val INK_TINT_OF_BLACK = 0.6f
private const val LUMINANCE_FOR_DARK_TEXT = 0.55

private class Brand(val keywords: List<String>, val wordmark: String, val header: Long, val onHeader: Int = WHITE, val memberCodeLength: Int = 0)

private val BRANDS = listOf(
    Brand(listOf("everyday rewards", "woolworths"), "Everyday Rewards", 0xFFE35205),
    Brand(listOf("flybuys", "coles"), "flybuys", 0xFF0062B8),
    Brand(listOf("gelatissimo"), "Gelatissimo", 0xFFD81B60, memberCodeLength = 4),
    Brand(listOf("boost"), "boost", 0xFFE40046),
    Brand(listOf("kfc"), "KFC", 0xFFE4002B),
    Brand(listOf("priceline"), "priceline", 0xFFE0007A),
    Brand(listOf("ikea"), "IKEA", 0xFF0058A3, onHeader = 0xFFFFDA1A.toInt()),
    Brand(listOf("chemist warehouse"), "CHEMIST WAREHOUSE", 0xFFD6001C),
    Brand(listOf("betty"), "Betty's Burgers", 0xFFE65F50),
)

/**
 * How a card's full-screen page looks: the header colour, the wordmark and the page tint of the brand's own app. A card whose
 * name matches no brand uses its own accent colour and name, so every card still gets the same layout.
 *
 * Brand colours are approximations of each brand's app. Changing a look means editing [BRANDS].
 *
 * @property subtitle What the card's name adds to the wordmark ("Sister Club" for "Priceline Sister Club"), else empty.
 */
class CardTheme private constructor(
    @get:JvmName("wordmark") val wordmark: String,
    @get:JvmName("subtitle") val subtitle: String,
    @get:JvmName("header") val header: Int,
    @get:JvmName("onHeader") val onHeader: Int,
) {
    val page: Int = mix(header, WHITE, PAGE_TINT_OF_WHITE)

    /** Whether the status bar icons over the header should be dark. */
    fun headerIsLight(): Boolean = luminance(header) > LUMINANCE_FOR_DARK_TEXT

    /** The header colour, darkened when it is too light to read as text on the white plate. */
    fun plateInk(): Int = if (headerIsLight()) mix(header, BLACK, INK_TINT_OF_BLACK) else header

    companion object {
        @JvmStatic
        fun forCard(card: LoyaltyCard): CardTheme {
            val brand = brandFor(card.name)
            if (brand != null) {
                val name = LoyaltyCard.trimmed(card.name)
                val subtitle = if (name.startsWith(brand.wordmark, ignoreCase = true)) LoyaltyCard.trimmed(name.substring(brand.wordmark.length)) else name
                return CardTheme(brand.wordmark, subtitle, brand.header.toInt(), brand.onHeader)
            }
            val accent = card.accentColor or BLACK
            return CardTheme(card.name, "", accent, if (luminance(accent) > LUMINANCE_FOR_DARK_TEXT) NEAR_BLACK else WHITE)
        }

        /** Digits a member code must have for this brand, or 0 when any length up to the maximum is fine. */
        @JvmStatic
        fun memberCodeLengthFor(cardName: String): Int = brandFor(cardName)?.memberCodeLength ?: 0
    }
}

private fun brandFor(cardName: String): Brand? {
    val lowered = cardName.lowercase(Locale.ROOT)
    return BRANDS.find { brand -> brand.keywords.any { it in lowered } }
}

private fun channel(color: Int, shift: Int) = (color shr shift) and 0xFF

private fun luminance(color: Int): Double =
    (0.2126 * channel(color, 16) + 0.7152 * channel(color, 8) + 0.0722 * channel(color, 0)) / 255.0

private fun mix(from: Int, to: Int, toFraction: Float): Int =
    listOf(16, 8, 0).fold(BLACK) { mixed, shift ->
        mixed or ((channel(from, shift) * (1f - toFraction) + channel(to, shift) * toFraction).roundToInt() shl shift)
    }
