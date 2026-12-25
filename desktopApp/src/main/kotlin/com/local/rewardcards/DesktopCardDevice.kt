package com.local.rewardcards

import androidx.compose.runtime.Composable
import java.awt.FileDialog
import java.awt.Frame
import java.io.IOException
import java.nio.file.Path
import javax.imageio.ImageIO

class DesktopCardDevice(
    private val window: Frame,
    private val onOpen: (LoyaltyCard) -> Unit,
    private val onSaved: (String) -> Unit,
) : CardDevice {
    override val storageNote = "Card numbers stay in a file on this computer."

    override val hasWidgets: Boolean get() = false

    override fun addWidget(card: LoyaltyCard): Boolean = false

    override fun openCard(card: LoyaltyCard) = onOpen(card)

    override fun tellSaved(cardName: String) = onSaved(cardName)

    @Composable
    override fun rememberScreenshotPicker(onPicked: ((() -> DecodedBarcode)?) -> Unit): () -> Unit = {
        val dialog = FileDialog(window, "Choose a screenshot", FileDialog.LOAD)
        dialog.isVisible = true
        val picture = dialog.file?.let { Path.of(dialog.directory, it) }
        onPicked(picture?.let { { readBarcode(it) } })
    }
}

internal fun readBarcode(picture: Path): DecodedBarcode {
    val image = ImageIO.read(picture.toFile()) ?: throw IOException("The selected file is not a readable image")
    return Barcodes.decode(Pixels(image.width, image.height, image.getRGB(0, 0, image.width, image.height, null, 0, image.width)))
}
