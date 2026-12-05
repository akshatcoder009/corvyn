package com.kio.corvyn.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kio.corvyn.data.CorvynSettingsState
import com.kio.corvyn.data.FileHiderMode
import com.kio.corvyn.ui.components.CorvynMinimalLogo
import com.kio.corvyn.ui.components.NiagaraRidgeBackdrop
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalReducedMotion
import com.kio.corvyn.ui.theme.bouncyTap
import com.kio.corvyn.ui.theme.ladderItem
import com.kio.corvyn.ui.theme.niagaraRowTouch
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    state: CorvynSettingsState,
    introHandoffProvider: () -> Float = { 1f },
    homeIntroPlayed: Boolean = true,
    onHomeIntroConsumed: () -> Unit = {},
    onHomeLogoPositioned: (Rect) -> Unit = {},
    onToggleHide: () -> Unit,
    onOpenSetHideFiles: () -> Unit,
    onToggleAutoHideNewFiles: () -> Unit,
    onOpenKeyMapping: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showNoHiderDialog by remember { mutableStateOf(false) }

    val noHiderConfigured = state.fileHiderMode == FileHiderMode.NONE

    val todayFormatted = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
    }

    // Play the Apple ladder reveal cleanly once out of the boot hero flight.
    val shouldAnimateEntrance = remember(homeIntroPlayed, reducedMotion) {
        !homeIntroPlayed && !reducedMotion
    }
    val ladderClock = remember(shouldAnimateEntrance) {
        Animatable(if (shouldAnimateEntrance) 0f else 900f)
    }

    LaunchedEffect(shouldAnimateEntrance) {
        if (shouldAnimateEntrance) {
            androidx.compose.runtime.snapshotFlow { introHandoffProvider() }
                .collect { h ->
                    if (h >= 0.02f && !ladderClock.isRunning && ladderClock.value == 0f) {
                        ladderClock.animateTo(
                            targetValue = 900f,
                            animationSpec = tween(durationMillis = 640, easing = LinearEasing)
                        )
                        onHomeIntroConsumed()
                    }
                }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NiagaraRidgeBackdrop(
            isHidden = state.isHidden,
            isProcessing = state.isProcessing,
            animateBackground = homeIntroPlayed,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (shouldAnimateEntrance) {
                        val h = introHandoffProvider().coerceIn(0f, 1f)
                        val p = ((h - 0.04f) / 0.86f).coerceIn(0f, 1f)
                        val eased = CorvynMotion.AppleWeightedOut.transform(p)
                        // Non-zero floor (0.002f) pre-warms drawWithCache BEFORE flight starts!
                        alpha = eased.coerceAtLeast(0.002f)
                        translationX = (1f - eased) * 20f * density
                    }
                }
        )

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Editorial Niagara Header with seamless hero-landed living Corvyn crest
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CorvynMinimalLogo(
                                isHidden = state.isHidden,
                                tint = MaterialTheme.colorScheme.onSurface,
                                ambientAlive = homeIntroPlayed,
                                interactiveTap = true,
                                modifier = Modifier
                                    .size(34.dp)
                                    .onGloballyPositioned { coords ->
                                        onHomeLogoPositioned(coords.boundsInRoot())
                                    }
                                    .graphicsLayer {
                                        if (!homeIntroPlayed && !reducedMotion) {
                                            val h = introHandoffProvider().coerceIn(0f, 1f)
                                            // Pre-warm geometry at 0.002f, swap invisibly at 0.90..1.0
                                            alpha = ((h - 0.90f) / 0.10f).coerceIn(0.002f, 1f)
                                        }
                                    }
                            )
                            Text(
                                text = "CORVYN",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 2.8.sp,
                                modifier = Modifier.ladderItem(
                                    clockMsProvider = { ladderClock.value },
                                    startMs = 60f,
                                    durMs = 340f,
                                    riseDp = 10.dp,
                                    shiftXDp = (-8).dp,
                                    animate = shouldAnimateEntrance
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        val eyebrow = when {
                            state.isProcessing -> "STEALTH ENGINE ACTIVE"
                            state.isHidden -> "SECRETS UNDER THE SUN"
                            else -> "NIGHT HAS FALLEN"
                        }
                        Text(
                            text = eyebrow,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.6.sp,
                            modifier = Modifier.ladderItem(
                                clockMsProvider = { ladderClock.value },
                                startMs = 95f,
                                durMs = 340f,
                                riseDp = 14.dp,
                                animate = shouldAnimateEntrance
                            )
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        val bigStatus = when {
                            state.isProcessing -> "WORKING..."
                            state.isHidden -> "IT'S HIDDEN"
                            else -> "IT'S VISIBLE"
                        }

                        AnimatedContent(
                            targetState = bigStatus,
                            transitionSpec = { CorvynMotion.verticalTextTransform(reducedMotion) },
                            label = "niagaraHeroTitle",
                            modifier = Modifier.ladderItem(
                                clockMsProvider = { ladderClock.value },
                                startMs = 135f,
                                durMs = 380f,
                                riseDp = 18.dp,
                                startScale = 0.94f,
                                animate = shouldAnimateEntrance
                            )
                        ) { title ->
                            Text(
                                text = title,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.8).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val summaryMeta = buildString {
                            append(todayFormatted)
                            append(" · ")
                            append("${state.hideFilePaths.size} folders")
                            append(" · ")
                            append(state.fileHiderMode.displayName)
                        }
                        Text(
                            text = summaryMeta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.ladderItem(
                                clockMsProvider = { ladderClock.value },
                                startMs = 175f,
                                durMs = 340f,
                                riseDp = 12.dp,
                                animate = shouldAnimateEntrance
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(36.dp))

                    // Bottom-left Niagara monochrome vertical action list
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val primaryLabel = when {
                            state.isProcessing -> "Processing…"
                            state.isHidden -> "Unhide Vault"
                            else -> "Hide Vault"
                        }
                        val primaryMeta = when {
                            state.isProcessing -> "Applying rules"
                            state.isHidden -> "Tap to restore"
                            else -> "Tap to conceal"
                        }

                        NiagaraActionRow(
                            icon = if (state.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            title = primaryLabel,
                            trailingMeta = primaryMeta,
                            isProcessing = state.isProcessing,
                            highlightPill = true,
                            isHiddenState = state.isHidden,
                            cascadeClockProvider = { ladderClock.value },
                            cascadeStartMs = 210f,
                            animateEntrance = shouldAnimateEntrance,
                            onClick = {
                                if (!state.isProcessing) {
                                    if (noHiderConfigured && !state.isHidden) {
                                        showNoHiderDialog = true
                                    } else {
                                        onToggleHide()
                                    }
                                }
                            }
                        )

                        val filesMeta = when {
                            state.fileHiderMode == FileHiderMode.NONE -> "Disabled"
                            state.hideFilePaths.isEmpty() -> state.fileHiderMode.displayName
                            else -> "${state.hideFilePaths.size} · ${state.fileHiderMode.displayName}"
                        }
                        NiagaraActionRow(
                            icon = Icons.Rounded.Folder,
                            title = "Hidden Files",
                            trailingMeta = filesMeta,
                            locked = state.isHidden,
                            cascadeClockProvider = { ladderClock.value },
                            cascadeStartMs = 250f,
                            animateEntrance = shouldAnimateEntrance,
                            onClick = {
                                if (state.isHidden) {
                                    scope.launch {
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Unhide first to modify hidden folders.",
                                            actionLabel = "Unhide"
                                        )
                                        if (res == SnackbarResult.ActionPerformed) onToggleHide()
                                    }
                                } else {
                                    onOpenSetHideFiles()
                                }
                            }
                        )

                        NiagaraActionRow(
                            icon = Icons.Rounded.AutoMode,
                            title = "Auto-Hide New Files",
                            trailingMeta = if (state.autoHideNewFiles) "Active" else "Off",
                            cascadeClockProvider = { ladderClock.value },
                            cascadeStartMs = 290f,
                            animateEntrance = shouldAnimateEntrance,
                            onClick = onToggleAutoHideNewFiles
                        )

                        NiagaraActionRow(
                            icon = Icons.Rounded.Keyboard,
                            title = "Volume Key Mapping",
                            trailingMeta = if (state.activeKeyMappingCount == 0) {
                                "Off"
                            } else {
                                "${state.activeKeyMappingCount} active"
                            },
                            cascadeClockProvider = { ladderClock.value },
                            cascadeStartMs = 330f,
                            animateEntrance = shouldAnimateEntrance,
                            onClick = onOpenKeyMapping
                        )

                        NiagaraActionRow(
                            icon = Icons.Rounded.Settings,
                            title = "Settings",
                            trailingMeta = buildString {
                                if (state.hideLauncherIcon) append("Icon hidden")
                                else if (state.enableDisguise) append("Disguised")
                            }.ifEmpty { null },
                            cascadeClockProvider = { ladderClock.value },
                            cascadeStartMs = 370f,
                            animateEntrance = shouldAnimateEntrance,
                            onClick = onOpenSettings
                        )
                    }
                }
            }
        }
    }

    if (showNoHiderDialog) {
        AlertDialog(
            onDismissRequest = { showNoHiderDialog = false },
            title = { Text("File hiding disabled") },
            text = {
                Text("Select a file-hiding mode in Settings before hiding.")
            },
            confirmButton = {
                val confirmInteraction = remember { MutableInteractionSource() }
                TextButton(
                    interactionSource = confirmInteraction,
                    modifier = Modifier.bouncyTap(confirmInteraction, pressedScale = 0.90f),
                    onClick = {
                        showNoHiderDialog = false
                        onOpenSettings()
                    }
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                val cancelInteraction = remember { MutableInteractionSource() }
                TextButton(
                    interactionSource = cancelInteraction,
                    modifier = Modifier.bouncyTap(cancelInteraction, pressedScale = 0.90f),
                    onClick = { showNoHiderDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun NiagaraActionRow(
    icon: ImageVector,
    title: String,
    trailingMeta: String? = null,
    locked: Boolean = false,
    isProcessing: Boolean = false,
    highlightPill: Boolean = false,
    isHiddenState: Boolean = false,
    cascadeClockProvider: () -> Float,
    cascadeStartMs: Float,
    animateEntrance: Boolean,
    onClick: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val alphaDim = if (locked) 0.45f else 1f
    val pillBg by animateColorAsState(
        targetValue = if (isHiddenState) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
        },
        animationSpec = CorvynMotion.defaultEffects(),
        label = "niagaraPillBg"
    )
    val pillFg by animateColorAsState(
        targetValue = if (isHiddenState) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = CorvynMotion.defaultEffects(),
        label = "niagaraPillFg"
    )
    val pillPop = remember { Animatable(1f) }
    val iconHop = remember { Animatable(1f) }
    LaunchedEffect(isHiddenState, isProcessing, trailingMeta) {
        if (!reducedMotion) {
            iconHop.snapTo(1.20f)
            iconHop.animateTo(1f, CorvynMotion.playfulSpring())
            if (highlightPill) {
                pillPop.snapTo(0.92f)
                pillPop.animateTo(1f, CorvynMotion.playfulSpring())
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .ladderItem(
                clockMsProvider = cascadeClockProvider,
                startMs = cascadeStartMs,
                durMs = 350f,
                riseDp = 22.dp,
                shiftXDp = (-6).dp,
                startScale = 0.955f,
                animate = animateEntrance
            )
            .clip(RoundedCornerShape(16.dp))
            .niagaraRowTouch(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = MaterialTheme.colorScheme.onSurface),
                role = Role.Button,
                onClick = {
                    if (!reducedMotion) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(28.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isProcessing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = alphaDim),
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = iconHop.value
                            scaleY = iconHop.value
                        }
                )
            }
        }

        Spacer(modifier = Modifier.width(18.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (highlightPill) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alphaDim),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (locked) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Locked while hidden",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(14.dp)
            )
        }

        if (!trailingMeta.isNullOrEmpty()) {
            if (highlightPill) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = pillBg,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.onSurface.copy(alpha = if (isHiddenState) 0.85f else 0.16f)
                    ),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = pillPop.value
                            scaleY = pillPop.value
                        }
                        .animateContentSize(animationSpec = CorvynMotion.fluidSpatial())
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isHiddenState && !isProcessing) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = pillFg,
                                modifier = Modifier
                                    .padding(end = 5.dp)
                                    .size(13.dp)
                            )
                        }
                        Text(
                            text = trailingMeta,
                            style = MaterialTheme.typography.labelSmall,
                            color = pillFg
                        )
                    }
                }
            } else {
                Text(
                    text = trailingMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alphaDim),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
