package com.kio.corvyn.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.core.content.ContextCompat
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.data.CorvynSettingsState
import com.kio.corvyn.data.GestureAction
import com.kio.corvyn.data.GestureSensitivity
import com.kio.corvyn.data.GestureType
import com.kio.corvyn.gesture.GMotionCoordinator
import com.kio.corvyn.ui.components.CorvynBouncyFilterChip
import com.kio.corvyn.ui.components.CorvynBouncyIconButton
import com.kio.corvyn.ui.components.CorvynBouncySwitch
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalReducedMotion
import com.kio.corvyn.ui.theme.cascadeItem
import com.kio.corvyn.ui.theme.ladderItem
import com.kio.corvyn.ui.theme.niagaraRowTouch
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GesturesScreen(
    state: CorvynSettingsState,
    prefs: CorvynPrefs,
    coordinator: GMotionCoordinator,
    onSyncSurfaces: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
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

    var lastTestedGesture by remember { mutableStateOf<GestureType?>(null) }
    var lastTestTimestamp by remember { mutableLongStateOf(0L) }
    val pulseScale = remember { Animatable(1f) }

    var hasNotifPerm by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        onSyncSurfaces()
    }

    // Activate live calibration listener while user is on this screen
    DisposableEffect(coordinator) {
        coordinator.setCalibrationListener { gesture ->
            scope.launch {
                lastTestedGesture = gesture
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
                        Text("G-Motion Gestures")
                        Text(
                            text = if (state.activeGestureCount == 0) {
                                "No gestures assigned"
                            } else {
                                "${state.activeGestureCount} active"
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
                // Live Hardware Gesture Test Pad
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 20f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    LiveGestureTestPad(
                        lastTestedGesture = lastTestedGesture,
                        testTick = lastTestTimestamp,
                        pulseScale = { pulseScale.value }
                    )
                }

                if (state.hasAnyGestureEnabled && !hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Keep G-Motion active in background",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Allow notifications so gestures work even when Corvyn is minimized.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Button(
                                onClick = {
                                    CorvynApplication.instance.securityManager.suppressNextBackgroundLock()
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                shape = RoundedCornerShape(50)
                            ) {
                                Text("Allow")
                            }
                        }
                    }
                }

                GestureSectionLabel("Motion Triggers")

                // 1. Double Twist
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 68f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    GestureConfigCard(
                        icon = Icons.Rounded.ScreenRotation,
                        title = GestureType.DOUBLE_TWIST.displayName,
                        subtitle = if (coordinator.detector.hasGyroscope) {
                            GestureType.DOUBLE_TWIST.hint
                        } else {
                            "Gyroscope sensor not available on this device"
                        },
                        enabled = coordinator.detector.hasGyroscope,
                        selectedAction = state.twistAction,
                        onSelectAction = {
                            prefs.setTwistAction(it)
                            onSyncSurfaces()
                        }
                    )
                }

                // 2. Shake
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 112f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    GestureConfigCard(
                        icon = Icons.Rounded.Vibration,
                        title = GestureType.SHAKE.displayName,
                        subtitle = if (coordinator.detector.hasAccelerometer) {
                            GestureType.SHAKE.hint
                        } else {
                            "Accelerometer not available on this device"
                        },
                        enabled = coordinator.detector.hasAccelerometer,
                        selectedAction = state.shakeAction,
                        onSelectAction = {
                            prefs.setShakeAction(it)
                            onSyncSurfaces()
                        }
                    )
                }

                // 3. Double Back Tap
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 156f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)) {
                    GestureConfigCard(
                        icon = Icons.Rounded.TouchApp,
                        title = GestureType.BACK_TAP.displayName,
                        subtitle = if (coordinator.detector.hasAccelerometer) {
                            GestureType.BACK_TAP.hint
                        } else {
                            "Accelerometer not available on this device"
                        },
                        enabled = coordinator.detector.hasAccelerometer,
                        selectedAction = state.backTapAction,
                        onSelectAction = {
                            prefs.setBackTapAction(it)
                            onSyncSurfaces()
                        }
                    )
                }

                // Tuning & Preferences
                Spacer(modifier = Modifier.height(4.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .ladderItem({ ladderClock.value }, startMs = 200f, durMs = 340f, riseDp = 16.dp, shiftXDp = 10.dp, animate = shouldAnimateLadder)
                ) {
                    GestureSectionLabel("Sensitivity & Behavior")

                    Text(
                        text = "Detection sensitivity",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GestureSensitivity.entries.forEach { level ->
                            CorvynBouncyFilterChip(
                                selected = state.gestureSensitivity == level,
                                onClick = {
                                    prefs.setGestureSensitivity(level)
                                    onSyncSurfaces()
                                },
                                label = level.displayName
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    GestureToggleRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = "Only when screen is on",
                        subtitle = "Pauses sensors when screen turns off to save battery and avoid pocket triggers.",
                        checked = state.gestureOnlyScreenOn,
                        onCheckedChange = {
                            prefs.setGestureOnlyScreenOn(it)
                            onSyncSurfaces()
                        }
                    )

                    GestureToggleRow(
                        icon = Icons.Rounded.Lock,
                        title = "Require unlock for gesture unhide",
                        subtitle = "Prompt for password or biometrics when a gesture unhides files.",
                        checked = state.gestureRequireUnlock,
                        onCheckedChange = { prefs.setGestureRequireUnlock(it) }
                    )

                    GestureToggleRow(
                        icon = Icons.Rounded.Bolt,
                        title = "Haptic confirmation",
                        subtitle = "Crisp vibration pulse when a G-Motion gesture fires.",
                        checked = state.gestureHapticFeedback,
                        onCheckedChange = { prefs.setGestureHapticFeedback(it) }
                    )
                }
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun LiveGestureTestPad(
    lastTestedGesture: GestureType?,
    testTick: Long,
    pulseScale: () -> Float
) {
    val reducedMotion = LocalReducedMotion.current
    val active = lastTestedGesture != null
    val borderColor by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        },
        animationSpec = CorvynMotion.silkyEffects(),
        label = "testPadBorder"
    )

    val radarTransition = rememberInfiniteTransition(label = "radarPulse")
    val radarPhaseState = radarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = CorvynMotion.AppleFluidOut),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarRing"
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
                            imageVector = Icons.Rounded.Sensors,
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
                    text = "LIVE GESTURE TESTER",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(3.dp))
                AnimatedContent(
                    targetState = Pair(lastTestedGesture, testTick),
                    transitionSpec = { CorvynMotion.verticalTextTransform(reducedMotion) },
                    label = "liveGestureFeedback"
                ) { (gesture, _) ->
                    Text(
                        text = if (gesture == null) {
                            "Try Double Twist, Shake, or Back Tap now"
                        } else {
                            "Detected: ${gesture.displayName}"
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
private fun GestureConfigCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    selectedAction: GestureAction,
    onSelectAction: (GestureAction) -> Unit
) {
    val isAssigned = selectedAction != GestureAction.DISABLED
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
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f)
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.4f)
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
                GestureAction.entries.forEach { action ->
                    if (enabled) {
                        CorvynBouncyFilterChip(
                            selected = selectedAction == action,
                            onClick = { onSelectAction(action) },
                            label = action.displayName
                        )
                    } else {
                        FilterChip(
                            enabled = false,
                            selected = selectedAction == action,
                            onClick = {},
                            label = { Text(action.displayName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureSectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
    )
}

@Composable
private fun GestureToggleRow(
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
