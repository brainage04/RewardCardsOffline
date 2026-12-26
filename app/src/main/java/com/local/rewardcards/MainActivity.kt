package com.local.rewardcards

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.local.rewardcards.ui.CardsScreen
import com.local.rewardcards.ui.RewardTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        maximizeBrightness()
        val repository = CardRepository(this)
        val device = AndroidCardDevice(this, repository)
        setContent { RewardTheme { CardsScreen(repository, device, onReady = ::reportFullyDrawn) } }
    }
}
