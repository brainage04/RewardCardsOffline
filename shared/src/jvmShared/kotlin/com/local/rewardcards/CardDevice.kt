package com.local.rewardcards

import androidx.compose.runtime.Composable

/** What the screens need from the system they run on. */
interface CardDevice {
    val storageNote: String

    val hasWidgets: Boolean

    /** Asks the launcher to place a widget. Returns false when it cannot be asked. */
    fun addWidget(card: LoyaltyCard): Boolean

    fun openCard(card: LoyaltyCard)

    fun tellSaved(cardName: String)

    /** Returns the action that opens the picture chooser. [onPicked] gets null when nothing was chosen. */
    @Composable
    fun rememberScreenshotPicker(onPicked: ((() -> DecodedBarcode)?) -> Unit): () -> Unit
}
