package com.local.rewardcards.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.NotFoundException
import com.local.rewardcards.Barcodes
import com.local.rewardcards.CardDevice
import com.local.rewardcards.CardStore
import com.local.rewardcards.DecodedBarcode
import com.local.rewardcards.LoyaltyCard
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val NEW_CARD = ""
private const val LIST_BARCODE_WIDTH = 920
private const val LIST_BARCODE_HEIGHT = 250
private const val PANEL_STROKE_ALPHA = 0.45f
private val PagePadding = 20.dp

private val draftSaver = listSaver<CardDraft?, Any>(
    save = { draft -> draft?.let { listOf(it.id, it.name, it.color, it.memberCode) }.orEmpty() },
    restore = { if (it.isEmpty()) null else CardDraft(it[0] as String, it[1] as String, it[2] as Int, it[3] as String) },
)

private val importedCardSaver = listSaver<LoyaltyCard?, Any>(
    save = { card -> card?.let { listOf(it.id, it.name, it.accentColor, it.value, it.format.name, it.memberCode) }.orEmpty() },
    restore = {
        if (it.isEmpty()) {
            null
        } else {
            LoyaltyCard(
                it[0] as String, it[1] as String, it[2] as Int, it[3] as String, BarcodeFormat.valueOf(it[4] as String), it[5] as String,
            )
        }
    },
)

/** [onReady] is called once when everything in view is drawn, barcodes included. */
@Composable
fun CardsScreen(store: CardStore, device: CardDevice, onReady: () -> Unit) {
    var cards by remember { mutableStateOf(store.savedCards()) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var explainWidgets by rememberSaveable { mutableStateOf(false) }
    var importError by rememberSaveable { mutableStateOf<String?>(null) }
    var storageError by rememberSaveable { mutableStateOf<String?>(null) }
    var unsavedImport by rememberSaveable(stateSaver = importedCardSaver) { mutableStateOf<LoyaltyCard?>(null) }
    var importing by remember { mutableStateOf(false) }
    // The chooser can outlive this process, so the card it is for is saved.
    var draft by rememberSaveable(stateSaver = draftSaver) { mutableStateOf(null) }
    val scope = rememberCoroutineScope()

    fun stored(change: () -> Unit): Boolean = try {
        change()
        cards = store.savedCards()
        true
    } catch (error: IOException) {
        storageError = error.message ?: error.toString()
        false
    }

    fun save(card: LoyaltyCard): Boolean = stored { store.save(card) }.also { if (it) device.tellSaved(card.name) }

    val pickScreenshot = device.rememberScreenshotPicker { read ->
        val target = draft
        draft = null
        if (target != null && read != null) {
            scope.launch {
                importing = true
                try {
                    val card = withContext(Dispatchers.IO) { readCard(target, read) }
                    if (!save(card)) unsavedImport = card
                } catch (error: ImportException) {
                    importError = error.message
                } finally {
                    importing = false
                }
            }
        }
    }

    val list = rememberLazyListState()
    val drawn = remember { mutableStateSetOf<String>() }
    LaunchedEffect(Unit) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.let { inView -> inView.isNotEmpty() && inView.all { it.key !is String || it.key in drawn } } }
            .first { it }
        // The next frame composes and draws the last barcode, the one after it starts when that is done.
        repeat(2) { withFrameNanos {} }
        onReady()
    }

    Surface(Modifier.fillMaxSize().exposeTags(), color = LocalRewardColors.current.surface) {
        CardList(
            cards = cards,
            storageNote = device.storageNote,
            hasWidgets = device.hasWidgets,
            state = list,
            onBarcode = { drawn += it.id },
            onAdd = { editing = NEW_CARD },
            onOpen = device::openCard,
            onAddWidget = { if (!device.addWidget(it)) explainWidgets = true },
            onEdit = { editing = it.id },
            onRemove = { removing = it.id },
        )
    }

    editing?.let { id ->
        CardEditor(
            existing = cards.find { it.id == id },
            onCancel = { editing = null },
            onSave = { if (save(it)) editing = null },
            onFromScreenshot = {
                editing = null
                draft = it
                pickScreenshot()
            },
        )
    }
    cards.find { it.id == removing }?.let { card ->
        MessageDialog(
            title = "Remove ${card.name}?",
            message = "The locally stored card number will be deleted." +
                if (device.hasWidgets) " Any widget for this card will stop showing its barcode." else "",
            confirm = "Remove",
            onDismiss = { removing = null },
            onConfirm = {
                removing = null
                stored { store.delete(card.id) }
            },
        )
    }
    if (explainWidgets) {
        MessageDialog(
            title = "Add the widget from your launcher",
            message = "Touch and hold an empty part of the home screen, choose Widgets, then choose Reward Cards Offline. You will be asked which saved card to display.",
            onDismiss = { explainWidgets = false },
        )
    }
    storageError?.let { error ->
        val card = unsavedImport
        fun close() {
            storageError = null
            unsavedImport = null
        }
        MessageDialog(
            title = "Could not store the change",
            message = error,
            confirm = if (card != null) "Try again" else null,
            onDismiss = ::close,
            onConfirm = {
                close()
                if (card != null && !save(card)) unsavedImport = card
            },
        )
    }
    importError?.let { MessageDialog(title = "Could not import barcode", message = it, onDismiss = { importError = null }) }
    if (importing) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Reading screenshot") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircularProgressIndicator()
                    Text("Looking for a barcode…")
                }
            },
        )
    }
}

private class ImportException(message: String) : Exception(message)

private fun readCard(draft: CardDraft, read: () -> DecodedBarcode): LoyaltyCard = try {
    val decoded = read()
    LoyaltyCard(draft.id, draft.name, draft.color, decoded.value, decoded.format, draft.memberCode)
        .also { Barcodes.render(it, LIST_BARCODE_WIDTH, LIST_BARCODE_HEIGHT) }
} catch (_: NotFoundException) {
    throw ImportException("No supported barcode was found. Try a screenshot cropped around the barcode, or enter the number manually.")
} catch (error: IOException) {
    throw ImportException(error.message ?: "The screenshot could not be read.")
} catch (_: RuntimeException) {
    throw ImportException("The barcode was found but could not be rendered. Enter the number manually instead.")
}

@Composable
private fun CardList(
    cards: List<LoyaltyCard>,
    storageNote: String,
    hasWidgets: Boolean,
    state: LazyListState,
    onBarcode: (LoyaltyCard) -> Unit,
    onAdd: () -> Unit,
    onOpen: (LoyaltyCard) -> Unit,
    onAddWidget: (LoyaltyCard) -> Unit,
    onEdit: (LoyaltyCard) -> Unit,
    onRemove: (LoyaltyCard) -> Unit,
) {
    val colors = LocalRewardColors.current
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = state,
        contentPadding = PaddingValues(
            start = insets.calculateStartPadding(direction) + PagePadding,
            top = insets.calculateTopPadding() + 24.dp,
            end = insets.calculateEndPadding(direction) + PagePadding,
            bottom = insets.calculateBottomPadding() + 16.dp,
        ),
    ) {
        item {
            Text(
                "Reward cards",
                Modifier.id("screen_title").semantics { heading() },
                color = colors.ink,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.025).em,
                lineHeight = 1.31.em,
            )
            Label("Instant barcodes, even when the network is not.", 17, colors.inkSoft, Modifier.padding(top = 4.dp).id("screen_subtitle"))
        }
        item {
            Surface(
                Modifier.fillMaxWidth().padding(top = 18.dp).id("privacy_panel"),
                shape = RoundedCornerShape(20.dp),
                color = colors.privacyFill,
                border = BorderStroke(1.dp, colors.privacyStroke),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Label("Local by design", 15, colors.privacyTitle, bold = true)
                    Label(storageNote, 14, colors.privacyBody, Modifier.padding(top = 4.dp))
                }
            }
        }
        item {
            Label(
                "Add a card by importing a screenshot of its barcode from the official app, or by typing the number printed under the barcode.",
                14,
                colors.inkSoft,
                Modifier.padding(vertical = 18.dp),
            )
            RewardButton(
                "Add card",
                colors.buttonPrimary,
                colors.onButtonPrimary,
                Modifier.fillMaxWidth().padding(bottom = 16.dp).id("add_card"),
                onClick = onAdd,
            )
        }
        if (cards.isEmpty()) {
            item {
                Label("No cards saved on this device yet.", 14, colors.inkSoft, Modifier.fillMaxWidth().id("empty_cards"), centered = true)
            }
        }
        items(cards, key = { it.id }) { card ->
            CardPanel(
                card = card,
                onBarcode = { onBarcode(card) },
                onOpen = { onOpen(card) },
                onAddWidget = if (hasWidgets) ({ onAddWidget(card) }) else null,
                onEdit = { onEdit(card) },
                onRemove = { onRemove(card) },
            )
        }
    }
}

@Composable
private fun CardPanel(
    card: LoyaltyCard,
    onBarcode: () -> Unit,
    onOpen: () -> Unit,
    onAddWidget: (() -> Unit)?,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalRewardColors.current
    val accent = Color(card.accentColor)
    Surface(
        Modifier.fillMaxWidth().padding(bottom = 16.dp),
        shape = RoundedCornerShape(20.dp),
        color = colors.panel,
        border = BorderStroke(1.dp, accent.copy(alpha = PANEL_STROKE_ALPHA)),
    ) {
        Column(Modifier.padding(18.dp)) {
            Label(card.name, 22, legibleOn(accent, colors.panel), Modifier.id("card_heading"), bold = true)
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(160.dp).background(Color.White).padding(top = 8.dp, bottom = 4.dp)) {
                BarcodeImage(card, LIST_BARCODE_WIDTH, LIST_BARCODE_HEIGHT, Modifier.fillMaxSize().id("card_barcode"), onBarcode)
            }
            SelectionContainer(Modifier.fillMaxWidth()) {
                Label(card.displayValue(), 15, colors.inkBody, Modifier.fillMaxWidth().id("card_number"), bold = true, centered = true, mono = true)
            }
            Label(
                "Format: " + Barcodes.label(card.format),
                12,
                colors.inkMuted,
                Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 12.dp).id("card_format"),
                centered = true,
            )
            if (card.hasMemberCode()) {
                Label("Member code ${card.memberCode}", 13, colors.inkSoft, Modifier.fillMaxWidth().padding(bottom = 10.dp), bold = true, centered = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RewardButton("Open full screen", accent, Color.White, Modifier.weight(1f).id("card_open_fullscreen"), onClick = onOpen)
                if (onAddWidget != null) {
                    RewardButton("Add widget", colors.buttonPrimary, colors.onButtonPrimary, Modifier.weight(1f).id("card_add_widget"), onClick = onAddWidget)
                }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RewardButton("Edit", colors.buttonSecondary, colors.inkBody, Modifier.weight(1f).id("card_edit"), onClick = onEdit)
                RewardButton("Remove", colors.buttonSecondary, colors.danger, Modifier.weight(1f).id("card_remove"), onClick = onRemove)
            }
        }
    }
}

@Composable
internal fun BarcodeImage(card: LoyaltyCard, width: Int, height: Int, modifier: Modifier, onShown: () -> Unit = {}) {
    var rendered by remember(card, width, height) { mutableStateOf<Result<ImageBitmap>?>(null) }
    LaunchedEffect(card, width, height) {
        rendered = withContext(Dispatchers.Default) {
            runCatching { Barcodes.render(card, width, height).let { imageOf(it.argb, it.width, it.height) } }
        }
        onShown()
    }
    val image = rendered?.getOrNull()
    when {
        image != null -> Image(image, "${card.name} barcode", modifier, contentScale = ContentScale.Fit)
        rendered != null -> Box(modifier, contentAlignment = Alignment.Center) { Label("Could not render this number", 14, Color.Black) }
        else -> Box(modifier)
    }
}

@Composable
private fun MessageDialog(title: String, message: String, confirm: String? = null, onDismiss: () -> Unit, onConfirm: () -> Unit = onDismiss) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.exposeTags(),
        title = { Text(title) },
        text = { Text(message) },
        dismissButton = confirm?.let { { TextButton(onClick = onDismiss) { Text("Cancel") } } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm ?: "OK") } },
    )
}
