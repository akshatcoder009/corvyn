package com.kio.corvyn.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalDarkTheme
import com.kio.corvyn.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay

private val IntroHeavyOut = CubicBezierEasing(0.14f, 1f, 0.22f, 1f)
private val IntroSineInOut = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)
private val CorvynWordmarkLetters = listOf("C", "o", "r", "v", "y", "n")

/**
 * Single-clock, zero-coroutine-overhead Apple-inspired opening boot animation.
 * Drives all crest stroke, fill, eye gleam, staggered letter rises, optical tracking,
 * sheen sweep, and curved hero-crest handoff from a single float frame clock,
 * seamlessly adapting between OLED Dark and crisp Porcelain Light themes.
 */
@Composable
fun CorvynIntroOverlay(
    handoffProgressProvider: () -> Float,
    targetCrestBoundsProvider: () -> Rect? = { null },
    onIntroFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val isDark = LocalDarkTheme.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val inkColor = MaterialTheme.colorScheme.onSurface
    val subtleInkColor = MaterialTheme.colorScheme.onSurfaceVariant
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    // Single master timeline in milliseconds (0f -> 1220f)
    val masterMs = remember { mutableFloatStateOf(if (reducedMotion) 1220f else 0f) }

    LaunchedEffect(reducedMotion, lifecycleOwner) {
        if (reducedMotion) {
            delay(180L)
            onIntroFinished()
            return@LaunchedEffect
        }

        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (masterMs.floatValue >= 1220f) {
                onIntroFinished()
                return@repeatOnLifecycle
            }
            if (masterMs.floatValue == 0f) {
                withFrameNanos {}
            }
            var lastNanos = withFrameNanos { it }
            while (masterMs.floatValue < 1220f) {
                val now = withFrameNanos { it }
                val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 50f)
                lastNanos = now
                masterMs.floatValue = (masterMs.floatValue + dtMs).coerceAtMost(1220f)
            }
            onIntroFinished()
        }
    }

    val riseDistancePx = with(density) { 20.dp.toPx() }
    val trackingSpreadPx = with(density) { 4.6.dp.toPx() }
    val trackingTightPx = with(density) { (-0.5).dp.toPx() }
    val wordFadeLiftPx = with(density) { 10.dp.toPx() }
    var bootCrestBounds by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val h = handoffProgressProvider().coerceIn(0f, 1f)
                val curtainFrac = ((h - 0.06f) / 0.62f).coerceIn(0f, 1f)
                val scrimAlpha = 1f - CorvynMotion.AppleSoftInOut.transform(curtainFrac)
                if (scrimAlpha > 0.002f) {
                    drawRect(color = surfaceColor, alpha = scrimAlpha)
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onIntroFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        val auraBrush = remember(inkColor, isDark) {
            Brush.radialGradient(
                colors = listOf(
                    inkColor.copy(alpha = if (isDark) 0.16f else 0.09f),
                    subtleInkColor.copy(alpha = if (isDark) 0.06f else 0.03f),
                    Color.Transparent
                )
            )
        }

        Canvas(modifier = Modifier.size(290.dp)) {
            val t = masterMs.floatValue
            val auraIn = IntroHeavyOut.transform((t / 560f).coerceIn(0f, 1f))
            val auraSettle = IntroSineInOut.transform(((t - 960f) / 460f).coerceIn(0f, 1f))
            val aura = auraIn * (1f - 0.58f * auraSettle)

            val h = handoffProgressProvider().coerceIn(0f, 1f)
            val heroAlpha = 1f - CorvynMotion.AppleExitOut.transform((h / 0.42f).coerceIn(0f, 1f))
            val a = aura * heroAlpha
            if (a > 0.005f) {
                drawCircle(
                    brush = auraBrush,
                    alpha = a,
                    center = center,
                    radius = size.minDimension * 0.5f
                )
            }
        }

        val sheenColors = remember {
            listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.38f),
                Color.White.copy(alpha = 0.68f),
                Color.White.copy(alpha = 0.38f),
                Color.Transparent
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .graphicsLayer {
                    val t = masterMs.floatValue
                    val sheenP = IntroSineInOut.transform(((t - 620f) / 600f).coerceIn(0f, 1f))
                    val s = -0.35f + 1.70f * sheenP
                    val isSweeping = t > 620f && t < 1220f && s > -0.3f && s < 1.3f && handoffProgressProvider() < 0.02f
                    compositingStrategy = if (isSweeping) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                }
                .drawWithContent {
                    drawContent()
                    val t = masterMs.floatValue
                    if (t > 620f && t < 1220f && handoffProgressProvider() < 0.02f) {
                        val sheenP = IntroSineInOut.transform(((t - 620f) / 600f).coerceIn(0f, 1f))
                        val s = -0.35f + 1.70f * sheenP
                        if (s > -0.3f && s < 1.3f) {
                            val bandWidth = size.width * 0.34f
                            val startX = s * (size.width + bandWidth) - bandWidth
                            val slant = size.height * 0.28f
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = sheenColors,
                                    start = Offset(startX, 0f),
                                    end = Offset(startX + bandWidth, slant)
                                ),
                                blendMode = BlendMode.SrcAtop
                            )
                        }
                    }
                }
        ) {
            CorvynBootCrest(
                masterMsProvider = { masterMs.floatValue },
                surfaceColor = surfaceColor,
                inkColor = inkColor,
                modifier = Modifier
                    .size(96.dp)
                    .onGloballyPositioned { coords ->
                        if (handoffProgressProvider() <= 0.001f) {
                            bootCrestBounds = coords.boundsInRoot()
                        }
                    }
                    .graphicsLayer {
                        val t = masterMs.floatValue
                        val settle = CorvynMotion.AppleWeightedOut.transform((t / 560f).coerceIn(0f, 1f))
                        val baseScale = 0.85f + 0.15f * settle

                        val h = handoffProgressProvider().coerceIn(0f, 1f)
                        val from = bootCrestBounds
                        val to = targetCrestBoundsProvider()
                        if (h <= 0.0001f) {
                            scaleX = baseScale
                            scaleY = baseScale
                            alpha = 1f
                        } else if (from == null || to == null || from.width <= 1f) {
                            val fallbackFade = 1f - CorvynMotion.AppleExitOut.transform((h / 0.45f).coerceIn(0f, 1f))
                            val s = baseScale * (1f + 0.04f * h)
                            scaleX = s
                            scaleY = s
                            alpha = fallbackFade
                        } else {
                            // Immediate monotonic flight from exact resting crest with zero overshoot
                            val p = (h / 0.94f).coerceIn(0f, 1f)
                            val dx = to.center.x - from.center.x
                            val dy = to.center.y - from.center.y
                            val targetRatio = (to.width / from.width).coerceIn(0.2f, 2f)
                            val s = baseScale * (1f + (targetRatio - 1f) * p)
                            translationX = dx * p
                            translationY = dy * p
                            scaleX = s
                            scaleY = s
                            alpha = 1f - ((h - 0.90f) / 0.10f).coerceIn(0f, 1f)
                        }
                    }
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer {
                    val h = handoffProgressProvider().coerceIn(0f, 1f)
                    val wf = CorvynMotion.AppleExitOut.transform((h / 0.34f).coerceIn(0f, 1f))
                    alpha = (1f - wf).coerceIn(0f, 1f)
                    translationY = -wf * wordFadeLiftPx
                    val s = 1f - 0.04f * wf
                    scaleX = s
                    scaleY = s
                }
            ) {
                val centerIndex = (CorvynWordmarkLetters.size - 1) * 0.5f
                CorvynWordmarkLetters.forEachIndexed { index, glyph ->
                    val offsetFactor = index - centerIndex
                    Text(
                        text = glyph,
                        color = inkColor,
                        fontSize = 38.sp,
                        lineHeight = 44.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.graphicsLayer {
                            val t = masterMs.floatValue
                            val tf = 1f - IntroHeavyOut.transform(((t - 260f) / 760f).coerceIn(0f, 1f))
                            val start = 260f + index * 44f
                            val lAlpha = IntroHeavyOut.transform(((t - start) / 400f).coerceIn(0f, 1f))
                            val rise = 1f - IntroHeavyOut.transform(((t - start) / 600f).coerceIn(0f, 1f))

                            alpha = lAlpha
                            translationY = rise * riseDistancePx
                            translationX = offsetFactor * (trackingTightPx + trackingSpreadPx * tf)
                            val gs = 1f - 0.14f * rise
                            scaleX = gs
                            scaleY = gs
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer {
                    val t = masterMs.floatValue
                    val sAlpha = IntroHeavyOut.transform(((t - 520f) / 440f).coerceIn(0f, 1f))
                    val h = handoffProgressProvider().coerceIn(0f, 1f)
                    val wf = CorvynMotion.AppleExitOut.transform((h / 0.28f).coerceIn(0f, 1f))
                    alpha = (sAlpha * (1f - wf)).coerceIn(0f, 1f)
                    translationY = (1f - sAlpha) * 10f - wf * wordFadeLiftPx * 0.7f
                }
            ) {
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(1.dp)
                        .background(subtleInkColor.copy(alpha = 0.35f))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = subtleInkColor.copy(alpha = 0.85f))) {
                            append("by ")
                        }
                        withStyle(SpanStyle(color = inkColor.copy(alpha = 0.94f))) {
                            append("kio")
                        }
                    },
                    fontSize = 12.sp,
                    letterSpacing = 1.8.sp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(1.dp)
                        .background(subtleInkColor.copy(alpha = 0.35f))
                )
            }
        }
    }
}

@Composable
private fun CorvynBootCrest(
    masterMsProvider: () -> Float,
    surfaceColor: Color,
    inkColor: Color,
    modifier: Modifier = Modifier
) {
    val crestMeasure = remember { PathMeasure() }
    val crestSegment = remember { Path() }
    val crestFullPath = remember { Path() }
    val eyePath = remember { Path() }
    val cachedSizePx = remember { floatArrayOf(0f) }
    var cachedStroke = remember<Stroke?> { null }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val minDim = size.minDimension

        if (cachedSizePx[0] != minDim) {
            cachedSizePx[0] = minDim
            cachedStroke = Stroke(
                width = minDim * 0.036f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )

            crestFullPath.reset()
            crestFullPath.apply {
                moveTo(w * 0.14f, h * 0.42f)
                cubicTo(w * 0.34f, h * 0.14f, w * 0.66f, h * 0.14f, w * 0.88f, h * 0.38f)
                lineTo(w * 0.72f, h * 0.46f)
                cubicTo(w * 0.64f, h * 0.64f, w * 0.50f, h * 0.78f, w * 0.34f, h * 0.86f)
                lineTo(w * 0.42f, h * 0.62f)
                lineTo(w * 0.22f, h * 0.68f)
                lineTo(w * 0.32f, h * 0.48f)
                close()
            }
            crestMeasure.setPath(crestFullPath, true)

            eyePath.reset()
            eyePath.apply {
                moveTo(w * 0.56f, h * 0.34f)
                lineTo(w * 0.68f, h * 0.37f)
                lineTo(w * 0.59f, h * 0.42f)
                close()
            }
        }

        val t = masterMsProvider()
        val strokeP = IntroHeavyOut.transform((t / 560f).coerceIn(0f, 1f))
        val fillA = IntroHeavyOut.transform(((t - 240f) / 420f).coerceIn(0f, 1f))

        if (strokeP > 0.001f && fillA < 0.99f) {
            crestSegment.reset()
            crestMeasure.getSegment(0f, crestMeasure.length * strokeP, crestSegment, true)
            cachedStroke?.let { st ->
                drawPath(
                    path = crestSegment,
                    color = inkColor,
                    style = st
                )
            }
        }

        if (fillA > 0.005f) {
            drawPath(
                path = crestFullPath,
                color = inkColor.copy(alpha = fillA)
            )
            drawPath(
                path = eyePath,
                color = surfaceColor.copy(alpha = fillA)
            )
        }

        val eyeP = IntroHeavyOut.transform(((t - 380f) / 360f).coerceIn(0f, 1f))
        val haloIn = IntroHeavyOut.transform(((t - 380f) / 160f).coerceIn(0f, 1f))
        val haloOut = IntroHeavyOut.transform(((t - 540f) / 440f).coerceIn(0f, 1f))
        val haloA = (haloIn * 0.62f) * (1f - haloOut)

        val eyeCenter = Offset(w * 0.61f, h * 0.375f)
        if (haloA > 0.005f) {
            drawCircle(
                color = inkColor.copy(alpha = haloA * 0.5f),
                radius = minDim * (0.04f + haloOut * 0.16f),
                center = eyeCenter
            )
        }
        if (eyeP > 0.01f && fillA < 0.8f) {
            drawCircle(
                color = inkColor.copy(alpha = eyeP),
                radius = minDim * 0.025f * eyeP,
                center = eyeCenter
            )
        }
    }
}
