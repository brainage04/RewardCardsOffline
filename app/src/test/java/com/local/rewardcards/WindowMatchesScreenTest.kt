package com.local.rewardcards

import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.local.rewardcards.ui.LocalRewardColors
import com.local.rewardcards.ui.RewardTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The window shows before the first frame, so a different colour would flash. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WindowMatchesScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "night")
    fun atNight() = assertSameSurface()

    @Test
    @Config(qualifiers = "notnight")
    fun byDay() = assertSameSurface()

    private fun assertSameSurface() {
        var surface = Color.Unspecified
        compose.setContent { RewardTheme { surface = LocalRewardColors.current.surface } }
        compose.waitForIdle()
        val window = TypedValue()
        val themed = ContextThemeWrapper(compose.activity, R.style.Theme_RewardCards)
        assertTrue(themed.theme.resolveAttribute(android.R.attr.windowBackground, window, true))
        assertEquals(surface, Color(window.data))
    }
}
