package com.kio.corvyn.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalDarkTheme
import com.kio.corvyn.ui.theme.LocalReducedMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Hardware-cached, zero-allocation monochrome Corvyn crest.
 * Rotation, translation, and scale run on Android RenderThread via graphicsLayer
 * so Skia caches the cubic Bezier crest vector once instead of re-tessellating per frame.
 */
@Composable
fun CorvynMinimalLogo(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    isHidden: Boolean = false,
    ambientAlive: Boolean = true,
    interactiveTap: Boolean = true,
    onTap: (() -> Unit)? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val isDark = LocalDarkTheme.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val batterySaverState = remember { mutableStateOf(powerManager?.isPowerSaveMode == true) }

    val cloakTiltState = animateFloatAsState(
        targetValue = if (isHidden) -7f else 0f,
        animationSpec = if (reducedMotion) tween(80) else CorvynMotion.fluidSpatial(),
        label = "logoCloakTilt"
    )

    val aliveClock = remember { mutableFloatStateOf(0f) }
    val tapScale = remember { Animatable(1f) }
    val tapTilt = remember { Animatable(0f) }
    val tapRing = remember { Animatable(1f) }
    val tapSheen = remember { Animatable(-1f) }

    if (ambientAlive && !reducedMotion) {
        LaunchedEffect(lifecycleOwner) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val isSaver = powerManager?.isPowerSaveMode == true
                batterySaverState.value = isSaver
                // Pause idle drift in Battery Saver Mode so CPU/GPU rest at 0% while keeping taps crisp
                if (isSaver) return@repeatOnLifecycle

                val intervalNs = 24_000_000L // ~41fps balanced fluid ambient tick
                var lastNanos = withFrameNanos { it }
                var accNs = 0L
                while (true) {
                    val now = withFrameNanos { it }
                    val delta = now - lastNanos
                    lastNanos = now
                    accNs += delta
                    if (accNs >= intervalNs) {
                        val dt = (accNs / 1_000_000_000f).coerceIn(0f, 0.08f)
                        accNs = 0L
                        aliveClock.floatValue = (aliveClock.floatValue + dt) % 628.3185f
                    }
                }
            }
        }
    }

    val triggerFlap: () -> Unit = {
        if (!reducedMotion) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
                coroutineScope {
                    launch {
                        tapScale.snapTo(0.84f)
                        tapScale.animateTo(1f, CorvynMotion.playfulSpring())
                    }
                    launch {
                        tapTilt.snapTo(-11f)
                        tapTilt.animateTo(0f, CorvynMotion.playfulSpring())
                    }
                    launch {
                        tapRing.snapTo(0f)
                        tapRing.animateTo(1f, tween(520, easing = CorvynMotion.AppleWeightedOut))
                    }
                    launch {
                        tapSheen.snapTo(-0.35f)
                        tapSheen.animateTo(1.4f, tween(480, easing = FastOutSlowInEasing))
                        tapSheen.snapTo(-1f)
                    }
                }
            }
        }
        onTap?.invoke()
    }

    val tapInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .then(
                if (interactiveTap) {
                    Modifier.clickable(
                        interactionSource = tapInteraction,
                        indication = null,
                        onClick = triggerFlap
                    )
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                val t = aliveClock.floatValue
                val alive = ambientAlive && !reducedMotion && !batterySaverState.value
                val liveTilt = if (alive) sin(t * 0.95f) * 2.4f else 0f
                rotationZ = cloakTiltState.value + liveTilt + tapTilt.value

                if (alive) {
                    translationY = sin(t * 1.45f) * 2.8f * density
                    val breath = (1f + sin(t * 1.9f) * 0.020f) * tapScale.value
                    scaleX = breath
                    scaleY = breath
                } else if (tapScale.value != 1f) {
                    scaleX = tapScale.value
                    scaleY = tapScale.value
                }
            }
            .drawWithCache {
                val w = size.width
                val h = size.height

                val crestPath = Path().apply {
                    moveTo(w * 0.14f, h * 0.42f)
                    cubicTo(w * 0.34f, h * 0.14f, w * 0.66f, h * 0.14f, w * 0.88f, h * 0.38f)
                    lineTo(w * 0.72f, h * 0.46f)
                    cubicTo(w * 0.64f, h * 0.64f, w * 0.50f, h * 0.78f, w * 0.34f, h * 0.86f)
                    lineTo(w * 0.42f, h * 0.62f)
                    lineTo(w * 0.22f, h * 0.68f)
                    lineTo(w * 0.32f, h * 0.48f)
                    close()
                }
                val eyePath = Path().apply {
                    moveTo(w * 0.56f, h * 0.34f)
                    lineTo(w * 0.68f, h * 0.37f)
                    lineTo(w * 0.59f, h * 0.42f)
                    close()
                }
                val haloCenter = Offset(w * 0.52f, h * 0.48f)
                val haloRadius = w * 0.72f
                val haloBrush = Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = if (isDark) 0.14f else 0.08f), Color.Transparent),
                    center = haloCenter,
                    radius = haloRadius
                )
                val sheenColor = if (isDark) {
                    Color.White.copy(alpha = 0.55f)
                } else {
                    Color.White.copy(alpha = 0.78f)
                }
                val ringStroke = Stroke(width = 1.6f * density)
                val eyeTintHidden = tint.copy(alpha = 0.22f)
                val eyeTintVisible = surfaceColor

                onDrawBehind {
                    val t = aliveClock.floatValue
                    val alive = ambientAlive && !reducedMotion && !batterySaverState.value

                    if (alive) {
                        val glowAlpha = if (isHidden) {
                            0.30f + 0.20f * (0.5f + 0.5f * sin(t * 1.3f))
                        } else {
                            0.55f + 0.45f * (0.5f + 0.5f * sin(t * 1.3f))
                        }
                        drawCircle(
                            brush = haloBrush,
                            alpha = glowAlpha,
                            radius = haloRadius,
                            center = haloCenter
                        )
                    }
                    val rp = tapRing.value
                    if (!reducedMotion && rp < 0.99f) {
                        drawCircle(
                            color = tint.copy(alpha = (1f - rp) * 0.46f),
                            radius = w * (0.42f + rp * 0.56f),
                            center = Offset(w * 0.5f, h * 0.5f),
                            style = ringStroke
                        )
                    }

                    drawPath(path = crestPath, color = tint)

                    // Single-pass clipPath sheen (zero offscreen FBO)
                    val autoCycle = t % 5.6f
                    val autoSweep = if (alive && autoCycle in 4.7f..5.35f) {
                        val p = (autoCycle - 4.7f) / 0.65f
                        -0.35f + 1.75f * FastOutSlowInEasing.transform(p)
                    } else {
                        -1f
                    }
                    val sweep = if (tapSheen.value >= -0.35f) tapSheen.value else autoSweep
                    if (!reducedMotion && sweep in -0.35f..1.4f) {
                        val band = w * 0.34f
                        val cx = w * sweep
                        clipPath(crestPath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Transparent, sheenColor, Color.Transparent),
                                    start = Offset(cx - band, h * 0.05f),
                                    end = Offset(cx + band, h * 0.95f)
                                )
                            )
                        }
                    }

                    val blinkFactor = if (alive) {
                        val bCycle = t % 4.6f
                        if (bCycle in 4.24f..4.54f) {
                            val u = (bCycle - 4.24f) / 0.30f
                            val tri = if (u < 0.45f) u / 0.45f else (1f - u) / 0.55f
                            tri.coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                    } else {
                        0f
                    }

                    val hoodFactor = if (isHidden) 0.55f else 1f
                    val openScaleY = (1f - blinkFactor * 0.90f) * hoodFactor
                    withTransform({
                        scale(
                            scaleX = 1f,
                            scaleY = openScaleY.coerceAtLeast(0.08f),
                            pivot = Offset(w * 0.61f, h * 0.375f)
                        )
                    }) {
                        drawPath(
                            path = eyePath,
                            color = if (isHidden) eyeTintHidden else eyeTintVisible
                        )
                    }
                }
            }
    )
}

private data class NocturnalMote(
    val xSeed: Float,
    val ySeed: Float,
    val speed: Float,
    val radius: Float,
    val alpha: Float,
    val driftAmp: Float
)

/**
 * Split-layer Niagara backdrop for near-zero Skia draw-command overhead:
 * - Child 1 (RidgeLayer): Hardware-cached mountain ridges & mist gradients; only updates on hide/process state change!
 * - Child 2 (MotesLayer): Ultra-light 10-particle drift layer (auto-paused in Battery Saver & during boot flight).
 */
@Composable
fun NiagaraRidgeBackdrop(
    isHidden: Boolean,
    isProcessing: Boolean,
    modifier: Modifier = Modifier,
    animateBackground: Boolean = true
) {
    val reducedMotion = LocalReducedMotion.current
    val isDark = LocalDarkTheme.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val baseColor = MaterialTheme.colorScheme.surface
    val highlightColor = MaterialTheme.colorScheme.onSurface

    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val batterySaverState = remember { mutableStateOf(powerManager?.isPowerSaveMode == true) }

    val stealthShiftState = animateFloatAsState(
        targetValue = if (isHidden) 1f else 0f,
        animationSpec = if (reducedMotion) tween(100) else CorvynMotion.fluidSpatial(),
        label = "ridgeStealthShift"
    )

    val processingState = animateFloatAsState(
        targetValue = if (isProcessing) 1f else 0f,
        animationSpec = if (reducedMotion) tween(80) else CorvynMotion.silkyEffects(),
        label = "ridgeProcessing"
    )

    val moteClock = remember { mutableFloatStateOf(0f) }
    if (animateBackground && !reducedMotion) {
        LaunchedEffect(lifecycleOwner) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val isSaver = powerManager?.isPowerSaveMode == true
                batterySaverState.value = isSaver
                // Complete zero-wakeup idle under Battery Saver
                if (isSaver) return@repeatOnLifecycle

                val frameBudgetNs = 28_000_000L // ~35fps gentle particle drift cuts 144Hz draw wakeups by 4x
                var last = withFrameNanos { it }
                var accNs = 0L
                while (true) {
                    val now = withFrameNanos { it }
                    val delta = now - last
                    last = now
                    accNs += delta
                    if (accNs >= frameBudgetNs) {
                        val dt = (accNs / 1_000_000_000f).coerceIn(0f, 0.08f)
                        accNs = 0L
                        moteClock.floatValue = (moteClock.floatValue + dt) % 1000f
                    }
                }
            }
        }
    }

    val motes = remember {
        List(10) { i ->
            NocturnalMote(
                xSeed = 0.24f + ((i * 37) % 100) / 135f,
                ySeed = ((i * 53) % 100) / 100f,
                speed = 0.018f + (i % 4) * 0.007f,
                radius = 1.4f + (i % 3) * 0.8f,
                alpha = 0.14f + (i % 5) * 0.04f,
                driftAmp = 0.015f + (i % 3) * 0.009f
            )
        }
    }

    Box(modifier = modifier) {
        // Layer 1: Cached mountain ridge & mist gradients (ONLY invalidates on stealth/processing change!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height

                    val primaryRidge = Path().apply {
                        moveTo(w * 1.05f, -h * 0.04f)
                        lineTo(w * 0.86f, h * 0.14f)
                        lineTo(w * 0.78f, h * 0.25f)
                        lineTo(w * 0.83f, h * 0.34f)
                        lineTo(w * 0.69f, h * 0.47f)
                        lineTo(w * 0.64f, h * 0.60f)
                        lineTo(w * 0.53f, h * 0.72f)
                        lineTo(w * 0.44f, h * 0.86f)
                        lineTo(w * 0.34f, h * 1.04f)
                        lineTo(w * 1.08f, h * 1.04f)
                        close()
                    }

                    val secondaryRidge = Path().apply {
                        moveTo(w * 1.05f, h * 0.18f)
                        lineTo(w * 0.90f, h * 0.33f)
                        lineTo(w * 0.76f, h * 0.52f)
                        lineTo(w * 0.68f, h * 0.68f)
                        lineTo(w * 0.58f, h * 0.83f)
                        lineTo(w * 0.49f, h * 1.04f)
                        lineTo(w * 1.08f, h * 1.04f)
                        close()
                    }

                    val crestLine = Path().apply {
                        moveTo(w * 0.86f, h * 0.14f)
                        lineTo(w * 0.78f, h * 0.25f)
                        lineTo(w * 0.83f, h * 0.34f)
                        lineTo(w * 0.69f, h * 0.47f)
                        lineTo(w * 0.64f, h * 0.60f)
                        lineTo(w * 0.53f, h * 0.72f)
                        lineTo(w * 0.44f, h * 0.86f)
                        lineTo(w * 0.34f, h * 1.04f)
                    }

                    val secondaryCrestLine = Path().apply {
                        moveTo(w * 0.90f, h * 0.33f)
                        lineTo(w * 0.76f, h * 0.52f)
                        lineTo(w * 0.68f, h * 0.68f)
                        lineTo(w * 0.58f, h * 0.83f)
                        lineTo(w * 0.49f, h * 1.04f)
                    }

                    val ridgeFillBrush = Brush.linearGradient(
                        colors = listOf(
                            highlightColor.copy(alpha = if (isDark) 0.14f else 0.06f),
                            highlightColor.copy(alpha = if (isDark) 0.05f else 0.025f),
                            baseColor.copy(alpha = 0.96f)
                        ),
                        start = Offset(w * 0.45f, h * 0.25f),
                        end = Offset(w * 1.0f, h * 0.85f)
                    )

                    val secondaryFillBrush = Brush.linearGradient(
                        colors = listOf(
                            highlightColor.copy(alpha = if (isDark) 0.20f else 0.09f),
                            highlightColor.copy(alpha = if (isDark) 0.04f else 0.02f),
                            baseColor.copy(alpha = 0.98f)
                        ),
                        start = Offset(w * 0.60f, h * 0.35f),
                        end = Offset(w * 1.0f, h * 0.95f)
                    )

                    val mistBrush = Brush.radialGradient(
                        colors = listOf(
                            highlightColor.copy(alpha = if (isDark) 0.095f else 0.055f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.80f, h * 0.36f),
                        radius = w * 0.72f
                    )

                    val primaryStroke = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val secondaryStroke = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)

                    onDrawBehind {
                        drawRect(color = baseColor)

                        val stealthShift = stealthShiftState.value
                        val proc = processingState.value
                        drawRect(brush = mistBrush, alpha = 1f - 0.35f * stealthShift)

                        val xDrift = w * 0.045f * stealthShift
                        val yDrift = h * 0.016f * stealthShift
                        val baseRim = if (isDark) 0.44f else 0.26f
                        val rimAlpha = (baseRim - 0.18f * stealthShift) + 0.18f * proc

                        withTransform({
                            translate(left = xDrift, top = yDrift)
                        }) {
                            drawPath(path = primaryRidge, brush = ridgeFillBrush)
                            drawPath(
                                path = crestLine,
                                color = highlightColor.copy(alpha = rimAlpha * 0.75f),
                                style = primaryStroke
                            )
                            drawPath(path = secondaryRidge, brush = secondaryFillBrush)
                            drawPath(
                                path = secondaryCrestLine,
                                color = highlightColor.copy(alpha = rimAlpha),
                                style = secondaryStroke
                            )
                        }
                    }
                }
        )

        // Layer 2: Isolated ultra-cheap nocturnal motes overlay (never invalidates Layer 1!)
        if (animateBackground && !reducedMotion && !batterySaverState.value) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        val t = moteClock.floatValue
                        val stealthDim = 1f - stealthShiftState.value * 0.42f
                        val moteAlphaScale = if (isDark) 1f else 0.65f
                        for (i in motes.indices) {
                            val m = motes[i]
                            val rawY = (m.ySeed - t * m.speed) % 1f
                            val ny = if (rawY < 0f) rawY + 1f else rawY
                            val nx = (m.xSeed + sin((t * 0.55f + i).toDouble()).toFloat() * m.driftAmp)
                                .coerceIn(0.05f, 0.98f)
                            val edgeFade = (sin(ny * PI)).toFloat().pow(0.75f)
                            drawCircle(
                                color = highlightColor.copy(alpha = m.alpha * edgeFade * stealthDim * moteAlphaScale),
                                radius = m.radius * density,
                                center = Offset(w * nx, h * ny)
                            )
                        }
                    }
            )
        }
    }
}
