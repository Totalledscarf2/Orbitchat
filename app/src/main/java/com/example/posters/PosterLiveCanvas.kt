package com.example.posters

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.atelier.parseHexColor
import com.example.atelier.toFontFamily
import kotlin.math.roundToInt

@Composable
fun PosterLiveCanvas(
    revision: PosterRevision,
    bitmap: Bitmap?,
    selectedLayerId: String? = null,
    interactive: Boolean = false,
    onSelectLayer: ((String) -> Unit)? = null,
    onDragLayer: ((String, Float, Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ratio = revision.brief.format.resolveAspectRatio(
        revision.brief.customWidthRatio,
        revision.brief.customHeightRatio
    )
    val filter = revision.backgroundFilter
    val palette = revision.artDirection.suggestedPaletteHex.ifEmpty { revision.brief.customPaletteHex }
    val bgTop = parseHexColor(palette.getOrNull(0) ?: "#121826", Color(0xFF121826))
    val bgBot = parseHexColor(palette.getOrNull(1) ?: "#1E3A5F", Color(0xFF1E3A5F))

    val colorFilter = remember(filter.brightness, filter.contrast, filter.saturation) {
        val cm = ColorMatrix().apply { setToSaturation(filter.saturation) }
        val c = filter.contrast
        val t = ((1f - c) * 128f) + (filter.brightness * 255f)
        val contrastM = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.timesAssign(contrastM)
        ColorFilter.colorMatrix(cm)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(bgTop, bgBot)))
    ) {
        val density = LocalDensity.current
        val canvasWidthPx = with(density) { maxWidth.toPx() }
        val canvasHeightPx = with(density) { maxHeight.toPx() }
        val refScale = (maxWidth.value / 360f).coerceIn(0.45f, 1.5f)

        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = revision.brief.mainTitle.ifBlank { "Lienzo de póster" },
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (filter.tintHex.isNotBlank() && filter.tintStrength > 0.01f) {
            val tintColor = parseHexColor(filter.tintHex, Color.Black)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tintColor.copy(alpha = filter.tintStrength.coerceIn(0f, 0.7f)))
            )
        }

        if (filter.vignetteStrength > 0.01f || filter.grainStrength > 0.01f ||
            (revision.brief.textStrategy == PosterTextStrategy.HYBRID_OVERLAY && filter.overlayDensity >= 0.45f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (filter.vignetteStrength > 0.01f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFF04060C).copy(alpha = (filter.vignetteStrength * 0.85f).coerceIn(0f, 0.85f))
                            ),
                            radius = size.maxDimension * 0.72f
                        )
                    )
                }
                if (revision.brief.textStrategy == PosterTextStrategy.HYBRID_OVERLAY && filter.overlayDensity >= 0.45f) {
                    val inset = 12.dp.toPx()
                    drawRect(
                        color = Color.White.copy(alpha = (filter.overlayDensity * 0.45f).coerceIn(0.1f, 0.65f)),
                        topLeft = Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(
                            (size.width - inset * 2).coerceAtLeast(10f),
                            (size.height - inset * 2).coerceAtLeast(10f)
                        ),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }

        if (revision.brief.textStrategy == PosterTextStrategy.HYBRID_OVERLAY) {
            revision.overlayLayers.filter { it.visible && it.text.isNotBlank() }.forEach { layer ->
                val isSelected = interactive && layer.id == selectedLayerId
                val xPx = (layer.xFraction * canvasWidthPx).roundToInt()
                val yPx = (layer.yFraction * canvasHeightPx).roundToInt()
                val boxWidthDp = maxWidth * layer.widthFraction
                val textColor = parseHexColor(layer.colorHex, Color.White).copy(alpha = layer.opacity)
                val pillBg = if (layer.pillBackgroundHex.isNotBlank()) {
                    parseHexColor(layer.pillBackgroundHex, Color.Black).copy(alpha = layer.opacity * 0.9f)
                } else Color.Transparent

                val align = when (layer.alignment) {
                    PosterTextAlignment.START -> TextAlign.Start
                    PosterTextAlignment.CENTER -> TextAlign.Center
                    PosterTextAlignment.END -> TextAlign.End
                }
                val displayText = if (layer.uppercase) layer.text.uppercase() else layer.text

                Box(
                    modifier = Modifier
                        .offset { IntOffset(xPx, yPx) }
                        .width(boxWidthDp)
                        .rotate(layer.rotationDeg)
                        .then(
                            if (isSelected) {
                                Modifier.border(1.5.dp, Color(0xFF00E5FF), RoundedCornerShape(6.dp))
                            } else Modifier
                        )
                        .then(
                            if (pillBg != Color.Transparent) {
                                Modifier
                                    .background(pillBg, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            } else Modifier.padding(2.dp)
                        )
                        .then(
                            if (interactive) {
                                Modifier
                                    .clickable { onSelectLayer?.invoke(layer.id) }
                                    .pointerInput(layer.id, canvasWidthPx, canvasHeightPx) {
                                        detectDragGestures(
                                            onDragStart = { onSelectLayer?.invoke(layer.id) },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                if (canvasWidthPx > 0f && canvasHeightPx > 0f) {
                                                    onDragLayer?.invoke(
                                                        layer.id,
                                                        dragAmount.x / canvasWidthPx,
                                                        dragAmount.y / canvasHeightPx
                                                    )
                                                }
                                            }
                                        )
                                    }
                            } else Modifier
                        )
                ) {
                    Text(
                        text = displayText,
                        style = TextStyle(
                            fontFamily = layer.fontChoice.toFontFamily(),
                            fontSize = (layer.fontSizeSpBase * refScale).sp,
                            fontWeight = if (layer.bold) FontWeight.Bold else FontWeight.Medium,
                            letterSpacing = (layer.letterSpacingSp * refScale).sp,
                            lineHeight = (layer.fontSizeSpBase * refScale * 1.08f).sp,
                            color = textColor,
                            textAlign = align,
                            shadow = if (layer.shadowStrength > 0.02f) {
                                Shadow(
                                    color = Color.Black.copy(alpha = layer.shadowStrength.coerceIn(0f, 0.85f)),
                                    offset = Offset(0f, 3f),
                                    blurRadius = 10f * layer.shadowStrength
                                )
                            } else null
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
