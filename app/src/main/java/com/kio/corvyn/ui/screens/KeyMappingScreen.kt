package com.kio.corvyn.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.data.CorvynSettingsState
import com.kio.corvyn.data.KeyMappingAction
import com.kio.corvyn.data.KeyTriggerType
import com.kio.corvyn.key.KeyMappingCoordinator
import com.kio.corvyn.service.CorvynKeyAccessibilityService
import com.kio.corvyn.ui.components.CorvynBouncyFilterChip
import com.kio.corvyn.ui.components.CorvynBouncyIconButton
import com.kio.corvyn.ui.components.CorvynBouncySwitch
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalReducedMotion
import com.kio.corvyn.ui.theme.ladderItem
import com.kio.corvyn.ui.theme.niagaraRowTouch
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyMappingScreen(
    state: CorvynSettingsState,
    prefs: CorvynPrefs,
    coordinator: KeyMappingCoordinator,
    onSyncSurfaces: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var hasPlayedLadder by rememberSaveable { mutableStateOf(false) }
    val shouldAnimateLadder = remember { !hasPlayedLadder && !reducedMotion }
    val ladderClock = remember { Animatable(if (shouldAnimateLadder) 0f else 900f) }
    LaunchedEffect(Unit) {
        if (shouldAnimateLadder) {
            ladderClock.animateTo(900f, tween(580, easing = LinearEasing))
            hasPlayedLadder = true
        }
    }

    var lastTestedTrigger by remember { mutableStateOf<KeyTriggerType?>(null) }
    var lastTestTimestamp by remember { mutableLongStateOf(0L) }
    val pulseScale = remember { Animatable(1f) }

    val serviceConnected by CorvynKeyAccessibilityService.isServiceConnected.collectAsState()
    var serviceEnabledInSettings by remember {
        mutableStateOf(CorvynKeyAccessibilityService.isEnabledInSettings(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                serviceEnabledInSettings = CorvynKeyAccessibilityService.isEnabledInSettings(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isGlobalActive = serviceConnected || serviceEnabledInSettings

    // Live tester listener while on this screen
    DisposableEffect(coordinator) {
        coordinator.setCalibrationListener { trigger ->
            scope.launch {
                lastTestedTrigger = trigger
                lastTestTimestamp = System.currentTimeMillis()
                if (!reducedMotion) {
                    pulseScale.snapTo(1.22f)
                    pulseScale.animateTo(1f, CorvynMotion.tactileSpring())
                }
            }
        }
        onDispose {
            coordinator.setCalibrationListener(null)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text("Volume Key Mapping")
                        Text(
                            text = if (state.activeKeyMappingCount == 0) {
                                "No shortcuts assigned"
                            } else {
                                "${state.activeKeyMappingCount} shortcut(s) active"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    CorvynBouncyIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Global Accessibility Service Card
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 20f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (isGlobalActive) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isGlobalActive) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isGlobalActive) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.AccessibilityNew
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isGlobalActive) {
                                            "System-wide key listener active"
                                        } else {
                                            "Enable system-wide key listener"
                                        },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (isGlobalActive) {
                                            "Your Volume shortcuts work anywhere on the phone — inside or outside Corvyn."
                                        } else {
                                            "Turn on \"Corvyn Volume Key Mapper\" in Accessibility so Volume shortcuts work everywhere, even outside the app."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!isGlobalActive) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            CorvynApplication.instance.securityManager.suppressNextBackgroundLock()
                                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            runCatching { context.startActivity(intent) }
                                        },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text("Open Accessibility")
                                    }
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        OutlinedButton(
                                            onClick = {
                                                CorvynApplication.instance.securityManager.suppressNextBackgroundLock()
                                                val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.parse("package:${context.packageName}")
                                                }
                                                runCatching { context.startActivity(appInfo) }
                                            },
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text("Allow restricted")
                                        }
                                    }
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Android 13+ sideload tip: If Accessibility toggle is greyed out, tap \"Allow restricted\" -> 3-dot menu (top-right) -> Allow restricted settings.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Volume Key Tester Pad
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 56f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    LiveKeyTestPad(
                        lastTestedTrigger = lastTestedTrigger,
                        testTick = lastTestTimestamp,
                        pulseScale = { pulseScale.value }
                    )
                }

                KeySectionLabel("Volume Shortcuts (Hide or Unhide Only)")

                // 1. Simultaneous Vol Up + Vol Down
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 96f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    KeyConfigCard(
                        icon = Icons.Rounded.Tune,
                        title = KeyTriggerType.VOL_BOTH.displayName,
                        subtitle = KeyTriggerType.VOL_BOTH.hint,
                        selectedAction = state.volBothAction,
                        onSelectAction = {
                            prefs.setVolBothAction(it)
                            onSyncSurfaces()
                        }
                    )
                }

                // 2. Double-Press Volume Up
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 136f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    KeyConfigCard(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = KeyTriggerType.VOL_UP_DOUBLE.displayName,
                        subtitle = KeyTriggerType.VOL_UP_DOUBLE.hint,
                        selectedAction = state.volUpDoubleAction,
                        onSelectAction = {
                            prefs.setVolUpDoubleAction(it)
                            onSyncSurfaces()
                        }
                    )
                }

                // 3. Double-Press Volume Down
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 176f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    KeyConfigCard(
                        icon = Icons.AutoMirrored.Rounded.VolumeDown,
                        title = KeyTriggerType.VOL_DOWN_DOUBLE.displayName,
                        subtitle = KeyTriggerType.VOL_DOWN_DOUBLE.hint,
                        selectedAction = state.volDownDoubleAction,
                        onSelectAction = {
                            prefs.setVolDownDoubleAction(it)
                            onSyncSurfaces()
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ladderItem({ ladderClock.value }, startMs = 216f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)
                ) {
                    KeySectionLabel("Behavior")
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    KeyToggleRow(
                        icon = Icons.Rounded.Lock,
                        title = "Require unlock for key unhide",
                        subtitle = "Prompt for password or biometrics when a volume shortcut unhides files.",
                        checked = state.keyMappingRequireUnlock,
                        onCheckedChange = { prefs.setKeyMappingRequireUnlock(it) }
                    )

                    KeyToggleRow(
                        icon = Icons.Rounded.Bolt,
                        title = "Haptic confirmation",
                        subtitle = "Crisp vibration pulse when a mapped volume shortcut fires.",
                        checked = state.keyMappingHapticFeedback,
                        onCheckedChange = { prefs.setKeyMappingHapticFeedback(it) }
                    )
                }
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun LiveKeyTestPad(
    lastTestedTrigger: KeyTriggerType?,
    testTick: Long,
    pulseScale: () -> Float
) {
    val reducedMotion = LocalReducedMotion.current
    val active = lastTestedTrigger != null
    val borderColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        },
        animationSpec = CorvynMotion.silkyEffects(),
        label = "keyTestPadBorder"
    )

    val radarTransition = rememberInfiniteTransition(label = "keyRadarPulse")
    val radarPhaseState = radarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = CorvynMotion.AppleFluidOut),
            repeatMode = RepeatMode.Restart
        ),
        label = "keyRadarRing"
    )
    val shockwave = remember { Animatable(1f) }
    LaunchedEffect(testTick) {
        if (testTick > 0L && !reducedMotion) {
            shockwave.snapTo(0f)
            shockwave.animateTo(
                1f,
                tween(
                    durationMillis = 560,
                    easing = CorvynMotion.AppleWeightedOut
                )
            )
        }
    }

    val ringColor = MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(56.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (!reducedMotion) {
                        val rp = radarPhaseState.value
                        val idleRadius = size.minDimension * (0.34f + rp * 0.24f)
                        val idleAlpha = (1f - rp) * 0.22f
                        drawCircle(
                            color = ringColor.copy(alpha = idleAlpha),
                            radius = idleRadius,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                        val s = shockwave.value
                        if (s < 0.99f) {
                            drawCircle(
                                color = ringColor.copy(alpha = (1f - s) * 0.72f),
                                radius = size.minDimension * (0.35f + s * 0.45f),
                                style = Stroke(width = 2.4.dp.toPx())
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            val s = pulseScale()
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "LIVE KEY TESTER",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(3.dp))
                AnimatedContent(
                    targetState = Pair(lastTestedTrigger, testTick),
                    transitionSpec = { CorvynMotion.verticalTextTransform(reducedMotion) },
                    label = "liveKeyFeedback"
                ) { (trigger, _) ->
                    Text(
                        text = if (trigger == null) {
                            "Press Vol Up + Down together or 2× Vol key"
                        } else {
                            "Detected: ${trigger.displayName}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyConfigCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selectedAction: KeyMappingAction,
    onSelectAction: (KeyMappingAction) -> Unit
) {
    val isAssigned = selectedAction != KeyMappingAction.DISABLED
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isAssigned) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isAssigned) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeyMappingAction.entries.forEach { action ->
                    CorvynBouncyFilterChip(
                        selected = selectedAction == action,
                        onClick = { onSelectAction(action) },
                        label = action.displayName
                    )
                }
            }
        }
    }
}

@Composable
private fun KeySectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
    )
}

@Composable
private fun KeyToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .niagaraRowTouch(interactionSource, nudgeDp = 5.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    if (!reducedMotion) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onCheckedChange(!checked)
                }
            )
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        CorvynBouncySwitch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
