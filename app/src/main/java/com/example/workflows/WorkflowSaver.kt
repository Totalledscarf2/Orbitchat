package com.example.workflows

import android.view.WindowManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.atelier.AestheticPackage
import com.example.atelier.WorkflowSaverMotif
import com.example.atelier.resolvedWorkflowSaver
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun WorkflowSaver(
    aesthetic: AestheticPackage, title: String, current: String, completed: Int, onCancel: () -> Unit
) {
    val style = remember(aesthetic) { aesthetic.resolvedWorkflowSaver() }
    val c = aesthetic.colors
    var motion by remember(aesthetic.id) { mutableStateOf(aesthetic.motion.enableAmbientAnimation) }

    Dialog(onDismissRequest = {}, properties = DialogProperties(
        dismissOnBackPress = false, dismissOnClickOutside = false,
        usePlatformDefaultWidth = false, decorFitsSystemWindows = false
    )) {
        val view = LocalView.current
        DisposableEffect(view) {
            val window = (view.parent as? DialogWindowProvider)?.window
            val wasOn = (window?.attributes?.flags?.and(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) ?: 0) != 0
            val wasKeepingOn = view.keepScreenOn
            view.keepScreenOn = true
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onDispose {
                view.keepScreenOn = wasKeepingOn
                if (!wasOn) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        val phase: State<Float> = if (motion) {
            val animation = rememberInfiniteTransition(label = "salvapantallas")
            animation.animateFloat(0f, 1f, infiniteRepeatable(
                tween((25_000 - style.pace * 12_000).toInt().coerceIn(13_000, 22_000), easing = LinearEasing)
            ), label = "fase")
        } else remember { mutableFloatStateOf(0.25f) }

        Box(Modifier.fillMaxSize().testTag("workflows_foreground_saver")) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(brush = Brush.verticalGradient(listOf(c.background, c.backgroundSecondary, c.background)))
                val w = size.width
                val h = size.height
                val span = size.minDimension
                val angle = phase.value * 2.0 * PI
                val palette = listOf(c.primary, c.secondary, c.tertiary, c.glow)
                val count = style.density.coerceIn(3, 10)
                for (i in 0 until count) {
                    val t = angle + i * 2.399963
                    val drift = sin(t).toFloat()
                    val rise = cos(t).toFloat()
                    val ink = palette[i % palette.size]
                    val scale = span * (0.037f + (i % 4) * 0.013f)
                    val x = w * (0.15f + ((i * 31) % 72) / 100f) + drift * span * 0.10f
                    val y = h * (0.12f + ((i * 43) % 75) / 100f) + rise * span * 0.12f
                    val point = Offset(x, y)
                    when (style.motif) {
                        WorkflowSaverMotif.BUBBLES -> {
                            drawCircle(ink.copy(alpha = 0.12f), scale * 1.65f, point)
                            drawCircle(ink.copy(alpha = 0.45f), scale * 1.65f, point, style = Stroke(2.dp.toPx()))
                            drawCircle(Color.White.copy(alpha = 0.28f), scale * 0.22f, point - Offset(scale * 0.4f, scale * 0.8f))
                        }
                        WorkflowSaverMotif.RIBBONS -> {
                            drawArc(ink.copy(alpha = 0.37f), 200f + drift * 18, 105f, false,
                                topLeft = Offset(-w * 0.30f + i * w * 0.07f, y - h * 0.52f),
                                size = Size(w * 1.55f, h * 0.73f), style = Stroke(scale))
                        }
                        WorkflowSaverMotif.SPARKLES, WorkflowSaverMotif.STARBURSTS -> {
                            drawCircle(ink.copy(alpha = 0.2f), scale * 0.50f, point)
                            val rays = if (style.motif == WorkflowSaverMotif.SPARKLES) 4 else 8
                            repeat(rays) { ray ->
                                val theta = ray * 2.0 * PI / rays
                                drawLine(ink.copy(alpha = 0.48f), point,
                                    point + Offset(cos(theta).toFloat() * scale, sin(theta).toFloat() * scale),
                                    2.dp.toPx())
                            }
                        }
                        WorkflowSaverMotif.FILM -> {
                            val tint = ink.copy(alpha = if (i % 2 == 0) 0.20f else 0.34f)
                            drawRect(tint, Offset(x - scale, 0f), Size(scale * 2.8f, h))
                            repeat(8) { tile ->
                                drawRect(c.background.copy(alpha = 0.75f),
                                    Offset(x - scale * 0.75f, h * (0.08f + tile * 0.115f)), Size(scale * 0.5f, scale * 0.33f))
                            }
                        }
                        WorkflowSaverMotif.GRID, WorkflowSaverMotif.PAPER -> {
                            val gy = h * (i + 0.5f) / count + rise * scale * 0.3f
                            drawLine(ink.copy(alpha = 0.27f), Offset(0f, gy), Offset(w, gy), 1.dp.toPx())
                            if (style.motif == WorkflowSaverMotif.GRID) {
                                val gx = w * (i + 0.5f) / count
                                drawLine(ink.copy(alpha = 0.24f), Offset(gx, 0f), Offset(gx, h), 1.dp.toPx())
                            }
                        }
                        WorkflowSaverMotif.ORBITS -> {
                            drawCircle(ink.copy(alpha = 0.28f), scale * (2f + i * 0.36f),
                                Offset(w * 0.50f + rise * scale * 0.6f, h * 0.45f),
                                style = Stroke(1.5.dp.toPx()))
                            drawCircle(ink.copy(alpha = 0.5f), scale * 0.18f, point)
                        }
                        WorkflowSaverMotif.QUADRANTS -> {
                            if (i < 4) {
                                drawRect(ink.copy(alpha = 0.38f),
                                    Offset((i % 2) * w * 0.5f, (i / 2) * h * 0.5f), Size(w * 0.5f, h * 0.5f))
                            }
                            drawCircle(ink.copy(alpha = 0.28f), scale * 1.55f, point)
                        }
                    }
                }
            }
            Surface(
                modifier = Modifier.align(Alignment.Center).safeDrawingPadding().padding(22.dp).widthIn(max = 408.dp),
                shape = MaterialTheme.shapes.large, color = materialColor(c.isDark)
            ) {
                val ink = if (c.isDark) Color(0xFFF2F5FA) else Color(0xFF162333)
                Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(aesthetic.name, color = ink, style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(title, color = ink, style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(current, color = ink, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(if (completed == 1) "1 paso en el registro" else "$completed pasos en el registro", color = ink)
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = ink, trackColor = ink.copy(alpha = 0.18f))
                    TextButton(onClick = { motion = !motion }) {
                        Text(if (motion) "Pausar animación" else "Activar animación", color = ink)
                    }
                    TextButton(onClick = onCancel, modifier = Modifier.testTag("workflows_saver_cancel")) {
                        Text("Cancelar ejecución", color = ink)
                    }
                }
            }
        }
    }
}

private fun materialColor(dark: Boolean) = if (dark) Color(0xFF111A26) else Color(0xFFF3F7FB)
