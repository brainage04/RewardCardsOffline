package com.local.rewardcards

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.HybridBinarizer

private const val BLACK = 0xFF000000.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()
private const val QR_MARGIN = 4
private const val SQUARE_MARGIN = 2
private const val LINEAR_MARGIN = 12

/** ARGB pixels, row by row. */
class Pixels(@get:JvmName("width") val width: Int, @get:JvmName("height") val height: Int, @get:JvmName("argb") val argb: IntArray)

class DecodedBarcode(@get:JvmName("value") val value: String, @get:JvmName("format") val format: BarcodeFormat)

object Barcodes {
    /** Formats offered for manual entry, most common first. */
    val MANUAL_FORMATS = listOf(
        BarcodeFormat.CODE_128, BarcodeFormat.QR_CODE, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A,
        BarcodeFormat.UPC_E, BarcodeFormat.CODE_39, BarcodeFormat.CODE_93, BarcodeFormat.ITF, BarcodeFormat.CODABAR,
        BarcodeFormat.PDF_417, BarcodeFormat.DATA_MATRIX, BarcodeFormat.AZTEC,
    )
    private val LINEAR_FORMATS = setOf(
        BarcodeFormat.CODABAR, BarcodeFormat.CODE_39, BarcodeFormat.CODE_93, BarcodeFormat.CODE_128, BarcodeFormat.EAN_8,
        BarcodeFormat.EAN_13, BarcodeFormat.ITF, BarcodeFormat.UPC_A, BarcodeFormat.UPC_E,
    )
    private val SQUARE_FORMATS = setOf(BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX, BarcodeFormat.AZTEC)
    private val NUMERIC_FORMATS =
        setOf(BarcodeFormat.EAN_8, BarcodeFormat.EAN_13, BarcodeFormat.UPC_A, BarcodeFormat.UPC_E, BarcodeFormat.ITF)

    @JvmStatic
    fun writableFormat(detected: BarcodeFormat): BarcodeFormat = if (detected in MANUAL_FORMATS) detected else BarcodeFormat.CODE_128

    @JvmStatic
    fun isOneDimensional(format: BarcodeFormat): Boolean = format in LINEAR_FORMATS

    fun isNumeric(format: BarcodeFormat): Boolean = format in NUMERIC_FORMATS

    fun label(format: BarcodeFormat): String = when (format) {
        BarcodeFormat.QR_CODE -> "QR code"
        BarcodeFormat.EAN_13 -> "EAN-13"
        BarcodeFormat.EAN_8 -> "EAN-8"
        BarcodeFormat.UPC_A -> "UPC-A"
        BarcodeFormat.UPC_E -> "UPC-E"
        BarcodeFormat.PDF_417 -> "PDF417"
        BarcodeFormat.DATA_MATRIX -> "Data Matrix"
        BarcodeFormat.AZTEC -> "Aztec"
        BarcodeFormat.CODABAR -> "Codabar"
        else -> format.name.replace('_', ' ').replace("CODE", "Code")
    }

    /** Whether [value] is valid for exactly [format], without the Code 128 fallback of [render]. */
    @JvmStatic
    fun canEncode(value: String, format: BarcodeFormat): Boolean =
        value.isNotEmpty() && writableFormat(format) == format &&
            encode(value, format, 1, 1, mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")) != null

    /** @throws IllegalArgumentException when the number fits neither its own format nor Code 128. */
    @JvmStatic
    fun render(card: LoyaltyCard, requestedWidth: Int, requestedHeight: Int): Pixels {
        require(requestedWidth > 0 && requestedHeight > 0) { "Barcode dimensions must be positive" }
        val format = writableFormat(card.format)
        val square = format in SQUARE_FORMATS
        val margin = when {
            format == BarcodeFormat.QR_CODE -> QR_MARGIN
            square -> SQUARE_MARGIN
            else -> LINEAR_MARGIN
        }
        val hints = mapOf(EncodeHintType.MARGIN to margin, EncodeHintType.CHARACTER_SET to "UTF-8")
        val side = minOf(requestedWidth, requestedHeight)
        val width = if (square) side else requestedWidth
        val height = if (square) side else requestedHeight
        encode(card.value, format, width, if (isOneDimensional(format)) 1 else height, hints)?.let { return pixels(it, height) }
        val fallback = if (format == BarcodeFormat.CODE_128) null else encode(
            card.value, BarcodeFormat.CODE_128, requestedWidth, 1, mapOf(EncodeHintType.MARGIN to LINEAR_MARGIN),
        )
        return pixels(requireNotNull(fallback) { "This card number cannot be rendered" }, requestedHeight)
    }

    /** @throws com.google.zxing.NotFoundException when the picture holds no barcode of a known format. */
    @JvmStatic
    fun decode(picture: Pixels): DecodedBarcode {
        val source = RGBLuminanceSource(picture.width, picture.height, picture.argb)
        // No CHARACTER_SET hint: it overrides ZXing's charset detection for 2D payloads written without an ECI segment.
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.ALSO_INVERTED to true,
            DecodeHintType.POSSIBLE_FORMATS to MANUAL_FORMATS,
        )
        val result = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), hints)
        return DecodedBarcode(result.text, result.barcodeFormat)
    }

    private fun encode(value: String, format: BarcodeFormat, width: Int, height: Int, hints: Map<EncodeHintType, Any>): BitMatrix? = try {
        MultiFormatWriter().encode(value, format, width, height, hints)
    } catch (_: WriterException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    /** ZXing can return another size than the requested one. A linear barcode comes as one row, which is repeated here. */
    private fun pixels(matrix: BitMatrix, requestedHeight: Int): Pixels {
        val width = matrix.width
        val height = if (matrix.height == 1) requestedHeight else matrix.height
        val argb = IntArray(width * height)
        for (y in 0 until height) {
            if (y < matrix.height) {
                for (x in 0 until width) argb[y * width + x] = if (matrix.get(x, y)) BLACK else WHITE
            } else {
                argb.copyInto(argb, y * width, 0, width)
            }
        }
        return Pixels(width, height, argb)
    }
}
