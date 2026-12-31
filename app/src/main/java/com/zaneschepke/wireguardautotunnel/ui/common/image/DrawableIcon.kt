package com.zaneschepke.wireguardautotunnel.ui.common.image

import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap

/** Draws [drawable] rasterized once at [size], which covers adaptive launcher icons. */
@Composable
fun DrawableIcon(drawable: Drawable, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val px = with(LocalDensity.current) { size.roundToPx() }.coerceAtLeast(1)
    val painter =
        remember(drawable, px) { BitmapPainter(drawable.toBitmap(px, px).asImageBitmap()) }
    Image(painter = painter, contentDescription = null, modifier = modifier.size(size))
}
