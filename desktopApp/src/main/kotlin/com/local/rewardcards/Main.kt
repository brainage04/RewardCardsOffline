package com.local.rewardcards

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.local.rewardcards.ui.CardsScreen
import com.local.rewardcards.ui.FullscreenCard
import com.local.rewardcards.ui.RewardTheme
import java.nio.file.Path
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image

private val WINDOW_SIZE = DpSize(480.dp, 900.dp)

fun main() {
    val store = FileCardStore(dataFolder(System.getProperty("os.name"), System.getenv(), Path.of(System.getProperty("user.home"))).resolve("cards.properties"))
    application {
        val icon = remember { icon() }
        Window(onCloseRequest = ::exitApplication, title = "Reward Cards Offline", icon = icon, state = rememberWindowState(size = WINDOW_SIZE)) {
            var open by remember { mutableStateOf<LoyaltyCard?>(null) }
            val messages = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()
            val device = remember {
                DesktopCardDevice(window, onOpen = { open = it }, onSaved = { scope.launch { messages.showSnackbar("$it saved locally") } })
            }
            RewardTheme {
                val card = open
                Box {
                    if (card == null) CardsScreen(store, device, onReady = {}) else FullscreenCard(card, null, "click to close", onClose = { open = null })
                    SnackbarHost(messages, Modifier.align(Alignment.BottomCenter))
                }
            }
        }
    }
}

private fun icon(): Painter = checkNotNull(object {}.javaClass.getResourceAsStream("/icon.png")) { "icon.png is missing from the app" }
    .use { BitmapPainter(Image.makeFromEncoded(it.readAllBytes()).toComposeImageBitmap()) }
