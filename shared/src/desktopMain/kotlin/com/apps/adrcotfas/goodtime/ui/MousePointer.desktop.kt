package com.apps.adrcotfas.goodtime.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import java.awt.Point
import java.awt.Toolkit
import java.awt.image.BufferedImage

private val invisiblePointer by lazy {
    val toolkit = Toolkit.getDefaultToolkit()
    val size = toolkit.getBestCursorSize(16, 16)
    val image = BufferedImage(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1), BufferedImage.TYPE_INT_ARGB)
    PointerIcon(toolkit.createCustomCursor(image, Point(0, 0), "Hidden pointer"))
}

internal actual fun Modifier.immersiveMousePointer(hidden: Boolean): Modifier =
    pointerHoverIcon(if (hidden) invisiblePointer else PointerIcon.Default, overrideDescendants = hidden)
