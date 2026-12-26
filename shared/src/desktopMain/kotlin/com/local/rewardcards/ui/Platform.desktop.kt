package com.local.rewardcards.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage

actual fun Modifier.exposeTags(): Modifier = this

@Composable
actual fun rememberReducedMotion(): Boolean = false

actual fun imageOf(argb: IntArray, width: Int, height: Int): ImageBitmap =
    BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).apply { setRGB(0, 0, width, height, argb, 0, width) }.toComposeImageBitmap()
