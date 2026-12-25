package com.local.rewardcards.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/** Publishes every tag below it as the view resource id that UiAutomator reads. */
expect fun Modifier.exposeTags(): Modifier

/** True when the user turned system animations off. */
@Composable
expect fun rememberReducedMotion(): Boolean

expect fun imageOf(argb: IntArray, width: Int, height: Int): ImageBitmap
