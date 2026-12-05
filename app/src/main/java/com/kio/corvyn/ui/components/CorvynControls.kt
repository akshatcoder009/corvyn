package com.kio.corvyn.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalReducedMotion
import com.kio.corvyn.ui.theme.bouncyTap

/**
 * Zero-recomposition Apple liquid stretch-thumb pill switch.
 * All animated floats & colors are read exclusively during Draw / graphicsLayer phases.
 */
@Composable
fun CorvynBouncySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressedState = interactionSource.collectIsPressedAsState()

    val thumbFractionState = animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (reducedMotion) tween(60) else CorvynMotion.tactileSpring(),
        label = "appleSwitchFraction"
    )

    val trackStretch = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (!reducedMotion) {
            trackStretch.snapTo(1.24f)
            trackStretch.animateTo(1f, CorvynMotion.playfulSpring())
        }
    }

    val pressStretchState = animateFloatAsState(
        targetValue = if (pressedState.value && !reducedMotion) 1f else 0f,
        animationSpec = if (reducedMotion) tween(60) else CorvynMotion.tactileSpring(),
        label = "switchPressStretch"
    )

    val haloAlphaState = animateFloatAsState(
        targetValue = if (checked && !reducedMotion) 0.14f else 0f,
        animationSpec = CorvynMotion.silkyEffects(),
        label = "switchHaloAlpha"
    )

    val trackColorState = animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = CorvynMotion.silkyEffects(),
        label = "switchTrackColor"
    )

    val borderColorState = animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        animationSpec = CorvynMotion.silkyEffects(),
        label = "switchBorderColor"
    )

    val thumbColorState = animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CorvynMotion.silkyEffects(),
        label = "switchThumbColor"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 54.dp, minHeight = 48.dp)
            .semantics {
                stateDescription = if (checked) "On" else "Off"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onClick = {
                    if (!reducedMotion) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onCheckedChange(!checked)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val travelPx = with(density) { 20.dp.toPx() }
        val baseThumbSize = if (checked) 22.dp else 18.dp
        val borderWidthPx = with(density) { 1.2.dp.toPx() }
        val thumbOffPadPx = with(density) { 2.dp.toPx() }
        val haloColor = MaterialTheme.colorScheme.onSurface

        Box(
            modifier = Modifier
                .width(52.dp)
                .height(30.dp)
                .graphicsLayer {
                    val ps = 1f - pressStretchState.value * 0.06f
                    scaleX = ps * (if (enabled) 1f else 0.96f)
                    scaleY = ps
                    alpha = if (enabled) 1f else 0.45f
                }
                .clip(CircleShape)
                .drawBehind {
                    val halo = haloAlphaState.value
                    if (halo > 0.005f) {
                        drawRoundRect(
                            color = haloColor.copy(alpha = halo),
                            cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                        )
                    }
                    drawRoundRect(
                        color = trackColorState.value,
                        cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                    )
                    drawRoundRect(
                        color = borderColorState.value,
                        cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f),
                        style = Stroke(width = borderWidthPx)
                    )
                }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .size(baseThumbSize)
                    .graphicsLayer {
                        val pos = thumbFractionState.value.coerceIn(-0.08f, 1.08f)
                        translationX = pos * travelPx + if (checked) 0f else thumbOffPadPx
                        val anticipativeWiden = 1f + pressStretchState.value * 0.28f
                        scaleX = trackStretch.value * anticipativeWiden
                        scaleY = 1f / ((trackStretch.value - 1f) * 0.32f + 1f)
                    }
                    .clip(CircleShape)
                    .drawBehind {
                        drawCircle(color = thumbColorState.value)
                    }
            )
        }
    }
}

/**
 * Tactile monochrome pill chip with spring detent & zero-recomposition color draws.
 */
@Composable
fun CorvynBouncyFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val bgState = animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = CorvynMotion.silkyEffects(),
        label = "chipBg"
    )
    val fgState = animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CorvynMotion.silkyEffects(),
        label = "chipFg"
    )
    val borderState = animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        animationSpec = CorvynMotion.silkyEffects(),
        label = "chipBorder"
    )

    val popAnim = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected && !reducedMotion) {
            popAnim.snapTo(0.91f)
            popAnim.animateTo(1f, CorvynMotion.playfulSpring())
        }
    }

    Surface(
        onClick = {
            if (!reducedMotion) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        color = bgState.value,
        border = BorderStroke(1.dp, borderState.value),
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .bouncyTap(interactionSource = interactionSource, pressedScale = 0.90f)
            .graphicsLayer {
                scaleX = popAnim.value
                scaleY = popAnim.value
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = fgState.value
            )
        }
    }
}

/**
 * Tactile 48dp IconButton with elastic press compression & haptic feedback.
 */
@Composable
fun CorvynBouncyIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    IconButton(
        onClick = {
            if (!reducedMotion) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        },
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource,
        modifier = modifier.bouncyTap(
            interactionSource = interactionSource,
            pressedScale = 0.85f
        ),
        content = content
    )
}
