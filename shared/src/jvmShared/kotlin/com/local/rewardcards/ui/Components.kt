package com.local.rewardcards.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private const val PRESS_SCALE = 0.97f
private const val PRESS_MS = 100
private val LINE_HEIGHT = 1.31.em

internal fun Modifier.id(name: String): Modifier = testTag("com.local.rewardcards:id/$name")

@Composable
internal fun Label(
    text: String,
    size: Int,
    color: Color,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    centered: Boolean = false,
    mono: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = size.sp,
        letterSpacing = 0.sp,
        lineHeight = LINE_HEIGHT,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
    )
}

@Composable
internal fun RewardButton(
    label: String,
    background: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    corner: Dp = 12.dp,
    onClick: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !rememberReducedMotion()) PRESS_SCALE else 1f, tween(PRESS_MS), label = "press")
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp).graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = RoundedCornerShape(corner),
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = textColor),
        border = border,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        interactionSource = interactions,
    ) {
        Text(label, fontSize = 14.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}
