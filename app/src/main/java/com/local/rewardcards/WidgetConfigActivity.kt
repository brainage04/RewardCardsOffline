package com.local.rewardcards

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.local.rewardcards.ui.RewardTheme
import com.local.rewardcards.ui.WidgetCardChooser

class WidgetConfigActivity : ComponentActivity() {
    private lateinit var repository: CardRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        maximizeBrightness()
        setResult(RESULT_CANCELED)
        repository = CardRepository(this)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val preferred = repository.pendingWidgetCard() ?: repository.widgetCardId(widgetId)
        setContent {
            RewardTheme {
                WidgetCardChooser(repository.savedCards(), preferred, onOpenApp = ::openApp, onChoose = { choose(widgetId, it) })
            }
        }
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun choose(widgetId: Int, card: LoyaltyCard) {
        repository.assignWidget(widgetId, card.id)
        repository.clearPendingWidgetCard()
        RewardCardWidgetProvider.updateAppWidget(this, AppWidgetManager.getInstance(this), widgetId)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    override fun onDestroy() {
        if (isFinishing) repository.clearPendingWidgetCard()
        super.onDestroy()
    }
}
