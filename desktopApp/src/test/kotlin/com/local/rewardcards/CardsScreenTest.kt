package com.local.rewardcards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.google.zxing.BarcodeFormat
import com.local.rewardcards.ui.CardsScreen
import com.local.rewardcards.ui.RewardTheme
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

private const val WAIT_MS = 10_000L

class CardsScreenTest {
    @get:Rule val compose = createComposeRule()

    private class Store(vararg cards: LoyaltyCard) : CardStore {
        var full = false
        private var stored = cards.toList()

        override fun savedCards() = stored

        override fun save(card: LoyaltyCard) {
            if (full) throw IOException("No space left")
            stored = stored + card
        }

        override fun delete(id: String) {
            if (full) throw IOException("No space left")
            stored = stored.filterNot { it.id == id }
        }
    }

    private class Device(override val hasWidgets: Boolean) : CardDevice {
        override val storageNote = "note"
        override fun addWidget(card: LoyaltyCard) = false
        override fun openCard(card: LoyaltyCard) = Unit
        override fun tellSaved(cardName: String) = Unit

        @Composable
        override fun rememberScreenshotPicker(onPicked: ((() -> DecodedBarcode)?) -> Unit): () -> Unit =
            { onPicked { DecodedBarcode("0012345678901", BarcodeFormat.CODE_128) } }
    }

    private val card = LoyaltyCard("slate", "Slate Club", 0xFF37474F.toInt(), "0012345678901", BarcodeFormat.CODE_128)

    private fun show(store: CardStore, hasWidgets: Boolean = false, onReady: () -> Unit = {}) =
        compose.setContent { RewardTheme { CardsScreen(store, Device(hasWidgets), onReady) } }

    private fun waitFor(text: String) = compose.waitUntil(WAIT_MS) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun warnsAboutWidgets(hasWidgets: Boolean): Boolean {
        show(Store(card), hasWidgets)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Remove", substring = true))
        compose.onNodeWithText("Remove").performClick()
        waitFor("Remove Slate Club?")
        return compose.onAllNodesWithText("Any widget for this card", substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun removingWarnsAboutWidgetsWhereTheyExist() = assertTrue(warnsAboutWidgets(hasWidgets = true))

    @Test
    fun removingOnAComputerDoesNotNameWidgets() = assertFalse(warnsAboutWidgets(hasWidgets = false))

    @Test
    fun anImportedCardThatCannotBeStoredCanBeTriedAgain() {
        val store = Store().apply { full = true }
        show(store)
        compose.onNodeWithText("Add card").performClick()
        waitFor("From screenshot")
        compose.onNodeWithText("Card name, e.g. Flybuys").performTextInput("Kingpin")
        compose.onNodeWithText("From screenshot").performClick()
        waitFor("No space left")
        compose.onNodeWithText("Try again").performClick()
        waitFor("No space left")

        store.full = false
        compose.onNodeWithText("Try again").performClick()
        compose.waitUntil(WAIT_MS) { store.savedCards().isNotEmpty() }
        assertEquals("Kingpin" to "0012345678901", store.savedCards().single().let { it.name to it.value })
    }

    @Test
    fun anImportedCardThatCouldNotBeStoredCanBeTriedAgainAfterRecreation() {
        val store = Store().apply { full = true }
        val mounted = mutableStateOf(true)
        var saved: Map<String, List<Any?>> = emptyMap()
        lateinit var registry: SaveableStateRegistry
        compose.setContent {
            RewardTheme {
                if (mounted.value) {
                    val current = remember {
                        SaveableStateRegistry(saved, canBeSaved = { true }).also { registry = it }
                    }
                    CompositionLocalProvider(LocalSaveableStateRegistry provides current) {
                        CardsScreen(store, Device(false), {})
                    }
                }
            }
        }
        compose.onNodeWithText("Add card").performClick()
        waitFor("From screenshot")
        compose.onNodeWithText("Card name, e.g. Flybuys").performTextInput("Kingpin")
        compose.onNodeWithText("From screenshot").performClick()
        waitFor("No space left")

        compose.runOnIdle {
            saved = registry.performSave()
            mounted.value = false
        }
        compose.runOnIdle { mounted.value = true }
        waitFor("Try again")
        store.full = false
        compose.onNodeWithText("Try again").performClick()
        compose.waitUntil(WAIT_MS) { store.savedCards().isNotEmpty() }
        assertEquals("Kingpin" to "0012345678901", store.savedCards().single().let { it.name to it.value })
    }

    @Test
    fun everyColourShowsInTwoRowsAndTheButtonsSitOnBothSides() {
        show(Store())
        compose.onNodeWithText("Add card").performClick()
        waitFor("From screenshot")
        val colours = compose.onAllNodesWithContentDescription("Colour").fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(listOf(5, 5), colours.groupBy { it.top }.map { it.value.size })
        val field = compose.onNodeWithText("Card number or code").fetchSemanticsNode().boundsInRoot
        assertTrue(colours.all { it.left >= field.left && it.right <= field.right })
        assertEquals(field.left, compose.onNodeWithText("From screenshot", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left, 1f)
        assertEquals(field.right, compose.onNodeWithText("Save", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.right, 1f)
    }

    @Test
    fun startIsReportedOnceTheBarcodeInViewIsShown() {
        var reports = 0
        show(Store(card)) { reports++ }
        compose.waitUntil(WAIT_MS) { reports > 0 }
        compose.waitForIdle()
        assertEquals(1, reports)
        compose.onNodeWithContentDescription("Slate Club barcode").assertExists()
    }

    @Test
    fun startIsReportedWithoutCards() {
        var ready = false
        show(Store()) { ready = true }
        compose.waitUntil(WAIT_MS) { ready }
        assertTrue(ready)
    }
}
