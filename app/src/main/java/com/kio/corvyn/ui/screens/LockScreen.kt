package com.kio.corvyn.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kio.corvyn.ui.components.CorvynBouncyIconButton
import com.kio.corvyn.ui.components.CorvynMinimalLogo
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalReducedMotion
import com.kio.corvyn.ui.theme.bouncyTap
import com.kio.corvyn.ui.theme.cascadeItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LockScreen(
    biometricEnabled: Boolean,
    allowBiometricPrompt: Boolean = true,
    introEpoch: Int = 0,
    introHandoffProvider: () -> Float = { 1f },
    onLogoPositioned: (Rect) -> Unit = {},
    onVerifyPassword: (String) -> Boolean,
    onRequestBiometric: () -> Unit,
    onUnlocked: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    val shakeOffset = remember { Animatable(0f) }
    val cascadeClock = remember(introEpoch, reducedMotion) { Animatable(if (reducedMotion) 700f else 0f) }

    LaunchedEffect(introEpoch, reducedMotion) {
        if (!reducedMotion) {
            androidx.compose.runtime.snapshotFlow { introHandoffProvider() }
                .collect { h ->
                    if (h >= 0.16f && !cascadeClock.isRunning && cascadeClock.value == 0f) {
                        cascadeClock.animateTo(700f, tween(650, easing = LinearEasing))
                    }
                }
        }
    }

    LaunchedEffect(biometricEnabled, allowBiometricPrompt) {
        if (biometricEnabled && allowBiometricPrompt) {
            onRequestBiometric()
        }
    }

    fun submit() {
        if (isVerifying) return
        val candidate = password
        isVerifying = true
        scope.launch {
            // Run PBKDF2-HMAC-SHA256 (50,000 iterations) off the UI thread so animations never drop a frame
            val matched = withContext(Dispatchers.Default) { onVerifyPassword(candidate) }
            isVerifying = false
            if (matched) {
                errorText = null
                if (!reducedMotion) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onUnlocked()
            } else {
                errorText = "Password incorrect. Please try again."
                if (!reducedMotion) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val deltas = listOf(-18f, 18f, -12f, 12f, -6f, 0f)
                    for (d in deltas) {
                        shakeOffset.animateTo(d, CorvynMotion.tactileSpring())
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .graphicsLayer {
                        translationX = shakeOffset.value
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CorvynMinimalLogo(
                    tint = MaterialTheme.colorScheme.onSurface,
                    ambientAlive = true,
                    interactiveTap = true,
                    modifier = Modifier
                        .size(54.dp)
                        .onGloballyPositioned { coords -> onLogoPositioned(coords.boundsInRoot()) }
                        .graphicsLayer {
                            if (!reducedMotion) {
                                val h = introHandoffProvider().coerceIn(0f, 1f)
                                alpha = ((h - 0.86f) / 0.12f).coerceIn(0f, 1f)
                            }
                        }
                )

                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.cascadeItem({ cascadeClock.value }, startMs = 60f, durMs = 360f)
                ) {
                    Text(
                        text = "Unlock Corvyn",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Enter your password to access your vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorText = null
                    },
                    label = { Text("Password") },
                    singleLine = true,
                    isError = errorText != null,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    trailingIcon = {
                        CorvynBouncyIconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .cascadeItem({ cascadeClock.value }, startMs = 115f, durMs = 360f)
                )

                AnimatedVisibility(visible = errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, start = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .cascadeItem({ cascadeClock.value }, startMs = 170f, durMs = 360f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (biometricEnabled) {
                        val bioInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = {
                                if (!reducedMotion) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onRequestBiometric()
                            },
                            interactionSource = bioInteraction,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .height(48.dp)
                                .bouncyTap(bioInteraction, pressedScale = 0.92f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = "Biometric unlock",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Biometric")
                        }
                    }

                    val unlockInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = { submit() },
                        interactionSource = unlockInteraction,
                        enabled = password.isNotEmpty() && !isVerifying,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .bouncyTap(unlockInteraction, pressedScale = 0.94f)
                    ) {
                        Text(if (isVerifying) "Checking…" else "Unlock")
                    }
                }
            }
        }
    }
}
