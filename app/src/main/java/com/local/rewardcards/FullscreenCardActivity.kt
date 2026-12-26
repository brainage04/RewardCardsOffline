package com.local.rewardcards

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.local.rewardcards.ui.FullscreenCard
import com.local.rewardcards.ui.RewardTheme

class FullscreenCardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val card = CardRepository(this).get(intent.getStringExtra(EXTRA_CARD_ID))
        if (card == null) {
            finish()
            return
        }
        val theme = CardTheme.forCard(card)
        enableEdgeToEdge(
            statusBarStyle = if (theme.headerIsLight()) SystemBarStyle.light(theme.header, theme.header) else SystemBarStyle.dark(theme.header),
            navigationBarStyle = SystemBarStyle.light(theme.page, theme.page),
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        maximizeBrightness()
        setContent { RewardTheme { FullscreenCard(card, "Maximum brightness", "tap to close", onClose = ::finish) } }
    }

    companion object {
        const val EXTRA_CARD_ID = "card_id"
    }
}
