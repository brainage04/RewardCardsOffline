package com.local.rewardcards

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import com.google.zxing.BarcodeFormat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetConfigTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun existingWidgetWinsOverAnAbandonedPinRequest() {
        val context: Context = RuntimeEnvironment.getApplication()
        val store = CardRepository(context)
        val pending = LoyaltyCard("pending", "Pending", 0, "0123", BarcodeFormat.CODE_128)
        val assigned = LoyaltyCard("assigned", "Assigned", 0, "4567", BarcodeFormat.CODE_128)
        store.save(pending)
        store.save(assigned)
        store.assignWidget(17, assigned.id)
        store.setPendingWidgetCard(pending.id)
        val intent = Intent(context, WidgetConfigActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 17)
        ActivityScenario.launch<WidgetConfigActivity>(intent).use {
            compose.onNodeWithText("Assigned\n4567").assertIsSelected()
        }
    }
}
