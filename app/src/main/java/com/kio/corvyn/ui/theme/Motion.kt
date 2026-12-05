package com.kio.corvyn.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Ultra-lean Apple-fluid monochrome motion system.
 * Pure RenderNode transforms (graphicsLayer + drawBehind), zero Modifier.composed,
 * zero allocations during animation, tuned for heavy-yet-fast momentum even under Battery Saver.
 */
object CorvynMotion {

    // Heavy yet fast Apple curves: immediate frame-1 response, rich physical glide, feather settle
    val AppleWeightedOut: Easing = CubicBezierEasing(0.20f, 1.0f, 0.32f, 1.0f)
    val AppleFluidOut: Easing = CubicBezierEasing(0.18f, 1.0f, 0.30f, 1.0f)
    val AppleSoftInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.22f, 1f)
    val AppleExitOut: Easing = CubicBezierEasing(0.32f, 0f, 0.67f, 0f)
    val AppleHeavyOut: Easing = AppleWeightedOut

    fun <T> fluidSpatial(
        dampingRatio: Float = 0.87f,
        stiffness: Float = 240f
    ) = spring<T>(dampingRatio = dampingRatio, stiffness = stiffness)

    fun <T> tactileSpring() = spring<T>(
        dampingRatio = 0.72f,
        stiffness = 500f
    )

    fun <T> silkyEffects() = spring<T>(
        dampingRatio = 1.0f,
        stiffness = 820f
    )

    fun <T> playfulSpring() = spring<T>(
        dampingRatio = 0.66f,
        stiffness = 380f
    )

    val intOffsetFluid = spring<IntOffset>(
        dampingRatio = 0.87f,
        stiffness = 260f
    )

    val intOffsetSpring = intOffsetFluid

    fun <T> slowSpatial() = fluidSpatial<T>(dampingRatio = 0.88f, stiffness = 200f)
    fun <T> defaultSpatial() = fluidSpatial<T>()
    fun <T> fastSpatial() = tactileSpring<T>()
    fun <T> fastEffects() = silkyEffects<T>()
    fun <T> defaultEffects() = silkyEffects<T>()

    /**
     * 100% deterministic stacked depth push & pop running purely on RenderThread.
     */
    fun forwardEnter(reducedMotion: Boolean): EnterTransition {
        if (reducedMotion) return fadeIn(tween(100))
        return slideInHorizontally(
            animationSpec = tween(durationMillis = 440, easing = AppleWeightedOut)
        ) { (it * 0.22f).toInt() } +
            fadeIn(animationSpec = tween(durationMillis = 290, easing = AppleFluidOut)) +
            scaleIn(
                animationSpec = tween(durationMillis = 440, easing = AppleWeightedOut),
                initialScale = 0.98f
            )
    }

    fun forwardExit(reducedMotion: Boolean): ExitTransition {
        if (reducedMotion) return fadeOut(tween(100))
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = 440, easing = AppleWeightedOut)
        ) { -(it * 0.08f).toInt() } +
            fadeOut(animationSpec = tween(durationMillis = 250, easing = AppleSoftInOut)) +
            scaleOut(
                animationSpec = tween(durationMillis = 440, easing = AppleWeightedOut),
                targetScale = 0.94f
            )
    }

    fun popEnter(reducedMotion: Boolean): EnterTransition {
        if (reducedMotion) return fadeIn(tween(100))
        return slideInHorizontally(
            animationSpec = tween(durationMillis = 420, easing = AppleWeightedOut)
        ) { -(it * 0.08f).toInt() } +
            fadeIn(animationSpec = tween(durationMillis = 300, delayMillis = 20, easing = AppleFluidOut)) +
            scaleIn(
                animationSpec = tween(durationMillis = 420, easing = AppleWeightedOut),
                initialScale = 0.94f
            )
    }

    fun popExit(reducedMotion: Boolean): ExitTransition {
        if (reducedMotion) return fadeOut(tween(100))
        return slideOutHorizontally(
            animationSpec = tween(durationMillis = 400, easing = AppleWeightedOut)
        ) { (it * 0.22f).toInt() } +
            fadeOut(animationSpec = tween(durationMillis = 200, easing = AppleSoftInOut)) +
            scaleOut(
                animationSpec = tween(durationMillis = 400, easing = AppleWeightedOut),
                targetScale = 0.98f
            )
    }

    fun gateDepthTransform(reducedMotion: Boolean, relocking: Boolean = false): ContentTransform {
        if (relocking) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        if (reducedMotion) return fadeIn(tween(90)) togetherWith fadeOut(tween(90))
        val enter = fadeIn(tween(340, delayMillis = 35, easing = AppleFluidOut)) +
            scaleIn(tween(440, easing = AppleWeightedOut), initialScale = 0.94f)
        val exit = fadeOut(tween(190, easing = AppleExitOut)) +
            scaleOut(tween(380, easing = AppleWeightedOut), targetScale = 1.04f)
        return enter togetherWith exit
    }

    fun verticalTextTransform(reducedMotion: Boolean): ContentTransform {
        if (reducedMotion) return fadeIn(tween(80)) togetherWith fadeOut(tween(80))
        val enter = slideInVertically(
            tween(durationMillis = 360, easing = AppleWeightedOut)
        ) { (it * 0.38f).toInt() } +
            fadeIn(tween(durationMillis = 280, delayMillis = 40, easing = AppleFluidOut)) +
            scaleIn(tween(durationMillis = 360, easing = AppleWeightedOut), initialScale = 0.94f)
        val exit = slideOutVertically(
            tween(durationMillis = 220, easing = AppleSoftInOut)
        ) { -(it * 0.34f).toInt() } +
            fadeOut(tween(durationMillis = 140, easing = AppleExitOut)) +
            scaleOut(tween(durationMillis = 220, easing = AppleSoftInOut), targetScale = 1.02f)
        return enter togetherWith exit
    }
}

@Composable
fun Modifier.ladderItem(
    clockMsProvider: () -> Float,
    startMs: Float,
    durMs: Float = 360f,
    riseDp: Dp = 18.dp,
    shiftXDp: Dp = 0.dp,
    startScale: Float = 0.96f,
    animate: Boolean = true
): Modifier {
    if (!animate || LocalReducedMotion.current) return this

    val density = LocalDensity.current
    val risePx = with(density) { riseDp.toPx() }
    val shiftXPx = with(density) { shiftXDp.toPx() }
    return this.graphicsLayer {
        val raw = ((clockMsProvider() - startMs) / durMs).coerceIn(0f, 1f)
        val eased = CorvynMotion.AppleWeightedOut.transform(raw)
        val alphaEased = CorvynMotion.AppleFluidOut.transform((raw * 1.15f).coerceIn(0f, 1f))
        alpha = alphaEased.coerceAtLeast(0.002f)
        translationY = (1f - eased) * risePx
        translationX = (1f - eased) * shiftXPx
        val s = startScale + (1f - startScale) * eased
        scaleX = s
        scaleY = s
    }
}

@Composable
fun Modifier.cascadeItem(
    clockMsProvider: () -> Float,
    startMs: Float,
    durMs: Float = 360f,
    riseDp: Dp = 18.dp,
    startScale: Float = 0.96f,
    animate: Boolean = true
): Modifier = ladderItem(
    clockMsProvider = clockMsProvider,
    startMs = startMs,
    durMs = durMs,
    riseDp = riseDp,
    startScale = startScale,
    animate = animate
)

@Composable
fun Modifier.bouncyTap(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.935f
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    val pressedState = interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (pressedState.value && !reducedMotion) pressedScale else 1f,
        animationSpec = if (reducedMotion) tween(60) else CorvynMotion.tactileSpring(),
        label = "appleBouncyTap"
    )
    return this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

@Composable
fun Modifier.springPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.95f
): Modifier = bouncyTap(interactionSource = interactionSource, pressedScale = pressedScale)

/**
 * Zero-recomposition Niagara + Apple magnetic row touch (theme-contrast aware).
 */
@Composable
fun Modifier.niagaraRowTouch(
    interactionSource: InteractionSource,
    nudgeDp: Dp = 9.dp,
    highlightColor: Color = MaterialTheme.colorScheme.onSurface,
    cornerDp: Dp = 18.dp
): Modifier {
    val reducedMotion = LocalReducedMotion.current
    val pressedState = interactionSource.collectIsPressedAsState()
    val density = LocalDensity.current
    val nudgePx = with(density) { nudgeDp.toPx() }
    val cornerPx = with(density) { cornerDp.toPx() }

    val progressState = animateFloatAsState(
        targetValue = if (pressedState.value && !reducedMotion) 1f else 0f,
        animationSpec = if (reducedMotion) tween(60) else CorvynMotion.tactileSpring(),
        label = "niagaraAppleTouch"
    )
    return this
        .drawBehind {
            val p = progressState.value
            if (p > 0.01f) {
                drawRoundRect(
                    color = highlightColor.copy(alpha = 0.08f * p),
                    cornerRadius = CornerRadius(cornerPx, cornerPx)
                )
            }
        }
        .graphicsLayer {
            val p = progressState.value
            translationX = p * nudgePx
            val s = 1f - p * 0.014f
            scaleX = s
            scaleY = s
        }
}
