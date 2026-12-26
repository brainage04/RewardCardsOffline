package com.local.rewardcards

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.google.zxing.BarcodeFormat
import com.local.rewardcards.ui.limitInsertion
import java.awt.image.BufferedImage
import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileCardStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val file get() = folder.root.toPath().resolve("data/cards.properties")
    private val first = LoyaltyCard("first", "Caf\u00e9 = 1", 0xFF1565C0.toInt(), "0012345678901", BarcodeFormat.CODE_128, "0007")
    private val second = LoyaltyCard("second", "Second", 0xFF2E7D32.toInt(), "https://example.com/m/1", BarcodeFormat.QR_CODE)

    @Test
    fun cardsKeepTheirOrderAndFieldsAcrossStarts() {
        FileCardStore(file).apply {
            save(first)
            save(second)
            save(first.copy(value = "42"))
        }
        assertEquals(listOf(first.copy(value = "42"), second), FileCardStore(file).savedCards())

        FileCardStore(file).delete(first.id)
        assertEquals(listOf(second), FileCardStore(file).savedCards())
        if ("posix" in file.fileSystem.supportedFileAttributeViews()) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)))
        }
    }

    @Test
    fun aChangeThatCannotBeStoredChangesNothing() {
        val store = FileCardStore(file)
        store.save(first)
        // A folder with something in it cannot be replaced by the new file.
        Files.delete(file)
        Files.createDirectories(file.resolve("blocker"))

        assertThrows(IOException::class.java) { store.save(second) }
        assertThrows(IOException::class.java) { store.delete(first.id) }
        assertEquals(listOf(first), store.savedCards())
        assertEquals(listOf("cards.properties"), file.parent.toFile().list()!!.toList())
    }

    @Test
    fun everyFormatIsDrawnAtEverySizeTheAppAsksFor() {
        val numbers = mapOf(
            BarcodeFormat.EAN_13 to "9340000000008", BarcodeFormat.EAN_8 to "96385074", BarcodeFormat.UPC_A to "036000291452",
            BarcodeFormat.UPC_E to "01234565", BarcodeFormat.ITF to "001234567890",
        )
        for (format in Barcodes.MANUAL_FORMATS) {
            val card = first.copy(value = numbers[format] ?: "123456", format = format)
            for ((width, height) in listOf(500 to 150, 620 to 170, 920 to 250, 1368 to 640)) {
                val drawn = Barcodes.render(card, width, height)
                assertEquals("$format", drawn.width * drawn.height, drawn.argb.size)
                assertEquals("$format", setOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), drawn.argb.toSet())
            }
        }
    }

    @Test
    fun aTooLongInsertionIsShortenedAndNothingElse() {
        fun paste(old: String, at: Int, text: String, limit: Int): String {
            val new = old.take(at) + text + old.drop(at)
            return limitInsertion(TextFieldValue(old, TextRange(at)), TextFieldValue(new, TextRange(at + text.length)), limit).text
        }
        assertEquals("aabc", paste("abc", 0, "aX", 4))
        assertEquals("abcc", paste("abc", 2, "cX", 4))
        assertEquals("abcd", paste("abcd", 0, "X", 4))
        assertEquals("abc", paste("abc", 3, "\uD83D\uDE00", 4))
        assertEquals("abcd", paste("", 0, "abcdef", 4))
        assertEquals("abcX", paste("abc", 3, "X", 4))
        assertEquals("abcde", limitInsertion(TextFieldValue("abcdef", TextRange(6)), TextFieldValue("abcde", TextRange(5)), 4).text)
        assertEquals(TextRange(2), limitInsertion(TextFieldValue("abcdef", TextRange(6)), TextFieldValue("abcdef", TextRange(2)), 4).selection)
        for (limit in listOf(LoyaltyCard.MAX_NAME_LENGTH, LoyaltyCard.MAX_VALUE_LENGTH)) {
            val full = "7".repeat(limit)
            assertEquals(full, paste(full, 0, "7", limit))
            assertEquals("12" + full.drop(2), paste(full.drop(2), 0, "123", limit))
        }
    }

    @Test
    fun aCardIsReadFromAScreenshot() {
        for (card in listOf(first, second, first.copy(id = "third", value = "MEMBER 42", format = BarcodeFormat.PDF_417))) {
            val barcode = Barcodes.render(card, 700, 220)
            val screenshot = BufferedImage(1080, 2200, BufferedImage.TYPE_INT_RGB)
            screenshot.createGraphics().apply { fillRect(0, 0, 1080, 2200) }.dispose()
            screenshot.setRGB(190, 900, barcode.width, barcode.height, barcode.argb, 0, barcode.width)
            val picture = folder.newFile("${card.id}.png")
            ImageIO.write(screenshot, "png", picture)

            val decoded = readBarcode(picture.toPath())
            assertEquals(card.value, decoded.value)
            assertEquals(card.format, decoded.format)
        }
    }
}
