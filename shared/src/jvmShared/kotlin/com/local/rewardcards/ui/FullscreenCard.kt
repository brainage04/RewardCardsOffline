package com.local.rewardcards.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.local.rewardcards.CardTheme
import com.local.rewardcards.LoyaltyCard

private val HeaderCorner = 32.dp
private val PlateOverlap = 40.dp
private const val WORDMARK_MAX_LINES = 4
private const val SUBTITLE_ALPHA = 0.85f
private val Ink = Color(0xFF171717)
private val Muted = Color(0xFF606060)
private const val MIN_BARCODE_WIDTH_PX = 640
private const val MIN_BARCODE_HEIGHT_PX = 280
private const val MAX_BARCODE_HEIGHT_PX = 640

/**
 * The card as the store's staff expect to see it: the brand's header and wordmark above a white plate. A card with a member code
 * shows that code in large digits first and keeps the barcode one tap away. Every other card shows its barcode on the plate.
 */
@Composable
fun FullscreenCard(card: LoyaltyCard, note: String?, closeHint: String, onClose: () -> Unit) {
    val theme = remember(card) { CardTheme.forCard(card) }
    var showBarcode by rememberSaveable(card.id) { mutableStateOf(!card.hasMemberCode()) }
    Column(
        Modifier.fillMaxSize().background(Color(theme.page)).clickable(interactionSource = null, indication = null, onClick = onClose).exposeTags(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Header(theme)
        Surface(
            Modifier.weight(1f).reachUp().padding(horizontal = 16.dp).fillMaxSize(),
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            shadowElevation = 8.dp,
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (showBarcode) Barcode(card, Modifier.weight(1f)) else MemberCode(card, Color(theme.plateInk()), Modifier.weight(1f))
                if (card.hasMemberCode()) {
                    RewardButton(
                        label = if (showBarcode) "Show member code" else "Show barcode",
                        background = Color.White,
                        textColor = Color(theme.plateInk()),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp),
                        border = BorderStroke(2.dp, Color(theme.plateInk())),
                        corner = 24.dp,
                    ) { showBarcode = !showBarcode }
                }
            }
        }
        val wanted = CardTheme.memberCodeLengthFor(card.name)
        val shown = if (wanted > 0 && !card.hasMemberCode()) "Add your $wanted-digit code with Edit in Reward cards" else note
        Label(
            listOfNotNull(shown, closeHint).joinToString(" • ").replaceFirstChar(Char::uppercase),
            13,
            Muted,
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).padding(14.dp).id("fullscreen_hint"),
            centered = true,
        )
    }
}

/** Starts [PlateOverlap] higher than its place and keeps its lower edge. */
private fun Modifier.reachUp(): Modifier = layout { measurable, constraints ->
    val overlap = PlateOverlap.roundToPx()
    val height = constraints.maxHeight + overlap
    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placeable.width, constraints.maxHeight) { placeable.place(0, -overlap) }
}

@Composable
private fun Header(theme: CardTheme) {
    Column(
        Modifier.fillMaxWidth()
            .background(Color(theme.header), RoundedCornerShape(bottomStart = HeaderCorner, bottomEnd = HeaderCorner))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 24.dp + PlateOverlap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            theme.wordmark,
            Modifier.id("fullscreen_title"),
            style = TextStyle(
                color = Color(theme.onHeader),
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.02).em,
                lineHeight = 1.31.em,
                textAlign = TextAlign.Center,
            ),
            maxLines = WORDMARK_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 32.sp, stepSize = 1.sp),
        )
        if (theme.subtitle.isNotEmpty()) {
            Text(
                theme.subtitle,
                color = Color(theme.onHeader).copy(alpha = SUBTITLE_ALPHA),
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                maxLines = WORDMARK_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlateLabel(text: String, size: Int) {
    Text(text, color = Muted, fontSize = size.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.12.em, textAlign = TextAlign.Center)
}

@Composable
private fun MemberCode(card: LoyaltyCard, ink: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        PlateLabel("MEMBER CODE", 14)
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            BasicText(
                card.memberCode,
                Modifier.semantics { contentDescription = "Member code ${card.memberCode}" },
                style = TextStyle(
                    color = ink,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = 0.1.em,
                    textAlign = TextAlign.Center,
                ),
                softWrap = false,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 132.sp, stepSize = 2.sp),
            )
        }
        Label("Tell the team this code at the register", 16, Ink, centered = true)
    }
}

@Composable
private fun Barcode(card: LoyaltyCard, modifier: Modifier) {
    val window = LocalWindowInfo.current.containerSize
    val sideSpace = with(LocalDensity.current) { 72.dp.roundToPx() }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        PlateLabel("SCAN AT THE REGISTER", 13)
        BarcodeImage(
            card = card,
            width = maxOf(MIN_BARCODE_WIDTH_PX, window.width - sideSpace),
            height = (window.height / 2).coerceIn(MIN_BARCODE_HEIGHT_PX, MAX_BARCODE_HEIGHT_PX),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
        )
        SelectionContainer {
            Label(card.displayValue(), 20, Ink, Modifier.id("fullscreen_number"), bold = true, centered = true, mono = true)
        }
    }
}
