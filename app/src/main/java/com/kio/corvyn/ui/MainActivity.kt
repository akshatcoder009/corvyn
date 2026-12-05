package com.kio.corvyn.ui

import android.app.ActivityManager
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.security.SecurityManager
import com.kio.corvyn.ui.components.CorvynIntroOverlay
import com.kio.corvyn.ui.screens.CalendarDisguiseScreen
import com.kio.corvyn.ui.screens.GesturesScreen
import com.kio.corvyn.ui.screens.HomeScreen
import com.kio.corvyn.ui.screens.LockScreen
import com.kio.corvyn.ui.screens.SetHideFilesScreen
import com.kio.corvyn.ui.screens.SettingsScreen
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.CorvynTheme
import com.kio.corvyn.ui.theme.LocalReducedMotion
import kotlinx.coroutines.launch

private enum class GateStage {
    DISGUISE,
    LOCK,
    VAULT
}

private object Routes {
    const val HOME = "home"
    const val FILES = "files"
    const val GESTURES = "gestures"
    const val SETTINGS = "settings"
}

class MainActivity : FragmentActivity() {

    private val app: CorvynApplication
        get() = application as CorvynApplication

    private var bootEpoch by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enforceRecentsDisguiseGuard(intent)
        applyWindowPrivacyFlags()

        setContent {
            val state by app.prefs.state.collectAsState()
            val unlocked by app.securityManager.unlocked.collectAsState()
            val disguiseDismissed by app.securityManager.disguiseDismissed.collectAsState()
            var gateRefreshTick by remember { mutableIntStateOf(0) }

            LaunchedEffect(state.blockScreenshots, state.hideFromRecents) {
                applyWindowPrivacyFlags()
            }

            val stage = remember(state, unlocked, disguiseDismissed, gateRefreshTick) {
                when {
                    app.securityManager.isDisguiseNeeded() -> GateStage.DISGUISE
                    app.securityManager.isUnlockRequired() -> GateStage.LOCK
                    else -> GateStage.VAULT
                }
            }

            CorvynTheme(
                themeMode = state.themeMode,
                dynamicColor = state.enableDynamicColor
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val reducedMotion = LocalReducedMotion.current
                    val scope = rememberCoroutineScope()

                    var showBootIntro by remember(bootEpoch) { mutableStateOf(true) }
                    var introFinishing by remember(bootEpoch) { mutableStateOf(false) }
                    val introHandoff = remember(bootEpoch) { Animatable(0f) }
                    var homeIntroPlayed by remember(bootEpoch) { mutableStateOf(false) }
                    var targetCrestBounds by remember(bootEpoch) { mutableStateOf<Rect?>(null) }

                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = stage,
                            transitionSpec = { CorvynMotion.gateDepthTransform(reducedMotion) },
                            label = "gateStage"
                        ) { currentStage ->
                            when (currentStage) {
                                GateStage.DISGUISE -> {
                                    CalendarDisguiseScreen(
                                        onSecretUnlockGesture = {
                                            app.securityManager.dismissDisguise()
                                            gateRefreshTick++
                                        }
                                    )
                                }
                                GateStage.LOCK -> {
                                    LockScreen(
                                        biometricEnabled = state.enableBiometricAuth &&
                                            SecurityManager.isBiometricAvailable(this@MainActivity),
                                        allowBiometricPrompt = !showBootIntro,
                                        introHandoffProvider = { if (showBootIntro) introHandoff.value else 1f },
                                        onLogoPositioned = { bounds ->
                                            if (showBootIntro && introHandoff.value < 0.05f) {
                                                targetCrestBounds = bounds
                                            }
                                        },
                                        onVerifyPassword = { pw ->
                                            app.securityManager.unlockWithPassword(pw)
                                        },
                                        onRequestBiometric = {
                                            SecurityManager.promptBiometric(
                                                activity = this@MainActivity,
                                                onSuccess = {
                                                    app.securityManager.markUnlockedBiometric()
                                                    gateRefreshTick++
                                                },
                                                onError = {}
                                            )
                                        },
                                        onUnlocked = { gateRefreshTick++ }
                                    )
                                }
                                GateStage.VAULT -> {
                                    CorvynNavHost(
                                        app = app,
                                        introHandoffProvider = { if (showBootIntro) introHandoff.value else 1f },
                                        homeIntroPlayed = homeIntroPlayed,
                                        onHomeIntroConsumed = { homeIntroPlayed = true },
                                        onHomeLogoPositioned = { bounds ->
                                            if (showBootIntro && introHandoff.value < 0.05f) {
                                                targetCrestBounds = bounds
                                            }
                                        },
                                        onApplyPrivacyFlags = { applyWindowPrivacyFlags() }
                                    )
                                }
                            }
                        }

                        if (stage != GateStage.DISGUISE && showBootIntro) {
                            CorvynIntroOverlay(
                                handoffProgressProvider = { introHandoff.value },
                                targetCrestBoundsProvider = { targetCrestBounds },
                                onIntroFinished = {
                                    if (!introFinishing) {
                                        introFinishing = true
                                        scope.launch {
                                            if (reducedMotion) {
                                                introHandoff.animateTo(1f, tween(90))
                                            } else {
                                                // Critically damped zero-overshoot flight (never bounces back!)
                                                introHandoff.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = tween(
                                                        durationMillis = 620,
                                                        easing = CorvynMotion.AppleWeightedOut
                                                    )
                                                )
                                            }
                                            homeIntroPlayed = true
                                            showBootIntro = false
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        enforceRecentsDisguiseGuard(intent)
    }

    override fun onResume() {
        super.onResume()
        app.securityManager.clearSuppressBackgroundLock()
        applyWindowPrivacyFlags()
        if (app.prefs.current.isHidden && app.prefs.current.autoHideNewFiles) {
            app.hiderEngine.hideNewAdditionsAsync()
        }
        app.folderWatchManager.syncWatching()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Re-arm Calendar Disguise & App Lock BEFORE Android snapshots the task for Recents!
        if (!isChangingConfigurations && !app.securityManager.isSuppressingBackgroundLock()) {
            val state = app.prefs.current
            if (state.enableDisguise || state.hideFromRecents) {
                app.securityManager.lockAndDisguise()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !app.securityManager.consumeSuppressBackgroundLock()) {
            app.securityManager.lockAndDisguise()
            bootEpoch++
        }
    }

    private fun enforceRecentsDisguiseGuard(launchIntent: Intent?) {
        val fromRecents = ((launchIntent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        val state = app.prefs.current
        if (fromRecents && (state.hideFromRecents || state.enableDisguise || state.hasPassword)) {
            app.securityManager.lockAndDisguise()
            bootEpoch++
        }
    }

    private fun applyWindowPrivacyFlags() {
        val state = app.prefs.current
        if (state.blockScreenshots || state.hideFromRecents) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager
        am?.appTasks?.forEach { task ->
            runCatching { task.setExcludeFromRecents(state.hideFromRecents) }
        }
    }
}

@Composable
private fun CorvynNavHost(
    app: CorvynApplication,
    introHandoffProvider: () -> Float,
    homeIntroPlayed: Boolean,
    onHomeIntroConsumed: () -> Unit,
    onHomeLogoPositioned: (Rect) -> Unit,
    onApplyPrivacyFlags: () -> Unit
) {
    val navController = rememberNavController()
    val state by app.prefs.state.collectAsState()
    val reducedMotion = LocalReducedMotion.current

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = { CorvynMotion.forwardEnter(reducedMotion) },
        exitTransition = { CorvynMotion.forwardExit(reducedMotion) },
        popEnterTransition = { CorvynMotion.popEnter(reducedMotion) },
        popExitTransition = { CorvynMotion.popExit(reducedMotion) }
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                state = state,
                introHandoffProvider = introHandoffProvider,
                homeIntroPlayed = homeIntroPlayed,
                onHomeIntroConsumed = onHomeIntroConsumed,
                onHomeLogoPositioned = onHomeLogoPositioned,
                onToggleHide = { app.hiderEngine.toggleAsync() },
                onOpenSetHideFiles = { navController.navigate(Routes.FILES) },
                onToggleAutoHideNewFiles = {
                    app.prefs.setAutoHideNewFiles(!state.autoHideNewFiles)
                    app.hiderEngine.syncSystemSurfaces()
                    if (!state.autoHideNewFiles && state.isHidden) {
                        app.hiderEngine.hideNewAdditionsAsync()
                    }
                },
                onOpenGestures = { navController.navigate(Routes.GESTURES) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.GESTURES) {
            GesturesScreen(
                state = state,
                prefs = app.prefs,
                coordinator = app.gMotionCoordinator,
                onSyncSurfaces = { app.hiderEngine.syncSystemSurfaces() },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.FILES) {
            SetHideFilesScreen(
                state = state,
                onAddFolder = { path -> app.prefs.addHideFilePath(path) },
                onRemoveFolder = { path -> app.prefs.removeHideFilePath(path) },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                state = state,
                prefs = app.prefs,
                onSyncSurfaces = { app.hiderEngine.syncSystemSurfaces() },
                onForceUnhide = { app.hiderEngine.forceUnhideAsync() },
                onUpdateScreenshotBlock = onApplyPrivacyFlags,
                onOpenGestures = { navController.navigate(Routes.GESTURES) },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
