package com.local.rewardcards

import android.app.Activity
import android.content.Intent
import android.util.TypedValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import com.google.zxing.BarcodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val DARK = 0.2f
private const val LIGHT = 0.8f
private const val MIN_BRAND_TEXT_LUMINANCE = 0.3f

/** The app follows the device's dark mode: a night device gets the dark palette, a day device the light one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemDarkModeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val card = LoyaltyCard("slate", "Slate Club", 0xFF37474F.toInt(), "0012345678901", BarcodeFormat.CODE_128)

    @Test
    @Config(qualifiers = "night")
    fun nightDeviceShowsDarkPageWithLightText() {
        assertTrue(windowBackground(compose.activity).luminance() < DARK)
        assertFalse("light status bar icons would vanish on a dark page", lightStatusBar(compose.activity))
        assertTrue(textColor("Reward cards").luminance() > LIGHT)
    }

    @Test
    @Config(qualifiers = "notnight")
    fun dayDeviceShowsLightPageWithDarkText() {
        assertTrue(windowBackground(compose.activity).luminance() > LIGHT)
        assertTrue(lightStatusBar(compose.activity))
        assertTrue(textColor("Reward cards").luminance() < DARK)
    }

    @Test
    @Config(qualifiers = "h3000dp-night")
    fun darkBrandColourStaysReadableOnNightPanel() {
        CardRepository(RuntimeEnvironment.getApplication()).save(card)
        compose.activityRule.scenario.recreate()

        assertTrue(textColor(card.name).luminance() > MIN_BRAND_TEXT_LUMINANCE)
    }

    @Test
    @Config(qualifiers = "h3000dp-notnight")
    fun brandColourIsUnchangedOnDayPanel() {
        CardRepository(RuntimeEnvironment.getApplication()).save(card)
        compose.activityRule.scenario.recreate()

        assertEquals(Color(card.accentColor), textColor(card.name))
    }

    @Test
    @Config(qualifiers = "night")
    fun barcodePageStaysWhiteOnNightDevice() {
        CardRepository(RuntimeEnvironment.getApplication()).save(card)
        val intent = Intent(RuntimeEnvironment.getApplication(), FullscreenCardActivity::class.java)
            .putExtra(FullscreenCardActivity.EXTRA_CARD_ID, card.id)
        val activity = Robolectric.buildActivity(FullscreenCardActivity::class.java, intent).setup().get()

        assertEquals(Color.White, windowBackground(activity))
        assertTrue("dark status bar icons stay visible on the white page", lightStatusBar(activity))
    }

    private fun textColor(text: String): Color {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        return layouts.single().layoutInput.style.color
    }

    private fun lightStatusBar(activity: Activity) = attribute(activity, android.R.attr.windowLightStatusBar) != 0

    private fun windowBackground(activity: Activity) = Color(attribute(activity, android.R.attr.windowBackground))

    private fun attribute(activity: Activity, id: Int): Int {
        val value = TypedValue()
        assertTrue(activity.theme.resolveAttribute(id, value, true))
        return value.data
    }
}
