package com.local.rewardcards

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import java.io.IOException

fun Activity.maximizeBrightness() {
    window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL }
}

class AndroidCardDevice(private val activity: Activity, private val repository: CardRepository) : CardDevice {
    override val storageNote =
        "Card numbers stay in this app’s private storage. Backups are disabled, and the app has no network permission."

    override val hasWidgets: Boolean get() = true

    override fun addWidget(card: LoyaltyCard): Boolean {
        val manager = AppWidgetManager.getInstance(activity)
        if (!manager.isRequestPinAppWidgetSupported) return false
        repository.setPendingWidgetCard(card.id)
        val callback = Intent(activity, WidgetPinnedReceiver::class.java).putExtra(WidgetPinnedReceiver.EXTRA_CARD_ID, card.id)
        // FLAG_CANCEL_CURRENT with one request code: only the latest pin request's callback is live.
        val flags = PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_MUTABLE
        val requested = manager.requestPinAppWidget(
            RewardCardWidgetProvider.componentName(activity), null, PendingIntent.getBroadcast(activity, 0, callback, flags),
        )
        if (requested) {
            Toast.makeText(activity, "Confirm placement for ${card.name}", Toast.LENGTH_LONG).show()
        } else {
            repository.clearPendingWidgetCard()
        }
        return requested
    }

    override fun openCard(card: LoyaltyCard) {
        activity.startActivity(Intent(activity, FullscreenCardActivity::class.java).putExtra(FullscreenCardActivity.EXTRA_CARD_ID, card.id))
    }

    override fun tellSaved(cardName: String) {
        Toast.makeText(activity, "$cardName saved locally", Toast.LENGTH_SHORT).show()
    }

    @Composable
    override fun rememberScreenshotPicker(onPicked: ((() -> DecodedBarcode)?) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val picked = result.data?.takeIf { result.resultCode == Activity.RESULT_OK }
            onPicked(picked?.let { { ScreenshotBarcodeDecoder.decode(activity.contentResolver, it.data ?: throw IOException("That image could not be opened.")) } })
        }
        return { launcher.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")) }
    }
}
