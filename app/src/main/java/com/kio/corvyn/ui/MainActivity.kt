package com.kio.corvyn.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.fragment.app.FragmentActivity
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.R
import com.kio.corvyn.security.SecurityManager
import com.kio.corvyn.service.CorvynKeyAccessibilityService
import com.kio.corvyn.ui.components.CorvynIntroOverlay
import com.kio.corvyn.ui.screens.CalendarDisguiseScreen
import com.kio.corvyn.ui.screens.HomeScreen
import com.kio.corvyn.ui.screens.KeyMappingScreen
import com.kio.corvyn.ui.screens.LockScreen
import com.kio.corvyn.ui.screens.SetHideFilesScreen
import com.kio.corvyn.ui.screens.SettingsScreen
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.CorvynTheme
import com.kio.corvyn.ui.theme.LocalReducedMotion

private enum class GateStage {
    DISGUISE,
    LOCK,
    VAULT
}

private object Routes {
    const val HOME = "home"
    const val FILES = "files"
    const val KEY_MAPPING = "key_mapping"
    const val SETTINGS = "settings"
}

class MainActivity : FragmentActivity() {

    private val app: CorvynApplication
        get() = application as CorvynApplication

    private var bootEpoch by mutableIntStateOf(0)
    private var isActivityForeground by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enforceEntryGate(intent, freshStart = savedInstanceState == null)
        applyWindowPrivacyFlags()

        setContent {
            val state by app.prefs.state.collectAsState()
            val unlocked by app.securityManager.unlocked.collectAsState()
            val disguiseDismissed by app.securityManager.disguiseDismissed.collectAsState()
            var gateRefreshTick by remember { mutableIntStateOf(0) }

            LaunchedEffect(state.blockScreenshots, state.hideFromRecents, state.enableDisguise) {
                applyWindowPrivacyFlags()
            }

            val stage = remember(state.enableDisguise, state.hasPassword, unlocked, disguiseDismissed, gateRefreshTick) {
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

                    var showBootIntro by remember(bootEpoch) { mutableStateOf(true) }
                    var introFinishing by remember(bootEpoch) { mutableStateOf(false) }
                    val introHandoff = remember(bootEpoch) { Animatable(0f) }
                    var homeIntroPlayed by remember(bootEpoch) { mutableStateOf(false) }
                    var targetCrestBounds by remember(bootEpoch) { mutableStateOf<Rect?>(null) }

                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = stage,
                            transitionSpec = {
                                val relocking = targetState == GateStage.DISGUISE ||
                                    (targetState == GateStage.LOCK && initialState == GateStage.VAULT)
                                CorvynMotion.gateDepthTransform(reducedMotion, relocking = relocking)
                            },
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
                                        allowBiometricPrompt = !showBootIntro && isActivityForeground,
                                        introEpoch = bootEpoch,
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
                                        introEpoch = bootEpoch,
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

                        LaunchedEffect(bootEpoch, introFinishing) {
                            if (introFinishing) {
                                if (reducedMotion) {
                                    introHandoff.animateTo(1f, tween(90))
                                } else {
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

                        if (stage != GateStage.DISGUISE && showBootIntro) {
                            key(bootEpoch) {
                                CorvynIntroOverlay(
                                    handoffProgressProvider = { introHandoff.value },
                                    targetCrestBoundsProvider = { targetCrestBounds },
                                    onIntroFinished = {
                                        if (!introFinishing) {
                                            introFinishing = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Re-arm Disguise & Lock unconditionally on every Quick Tile / Widget / Launcher / Recents re-entry
        app.securityManager.clearSuppressBackgroundLock()
        app.securityManager.lockAndDisguise()
        bootEpoch++
        applyWindowPrivacyFlags()
    }

    override fun onResume() {
        super.onResume()
        isActivityForeground = true
        app.securityManager.clearSuppressBackgroundLock()
        applyWindowPrivacyFlags()
        if (app.prefs.current.isHidden && app.prefs.current.autoHideNewFiles) {
            app.hiderEngine.hideNewAdditionsAsync()
        }
        app.folderWatchManager.syncWatching()
    }

    override fun onPause() {
        isActivityForeground = false
        super.onPause()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        isActivityForeground = false
        // Re-arm Calendar Disguise & App Lock BEFORE Android snapshots the task for Recents
        if (!isChangingConfigurations && !app.securityManager.isSuppressingBackgroundLock()) {
            app.securityManager.lockAndDisguise()
            bootEpoch++
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !app.securityManager.consumeSuppressBackgroundLock()) {
            app.securityManager.lockAndDisguise()
            bootEpoch++
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Fallback for in-app key detection when Accessibility Service is not yet enabled
        if (!CorvynKeyAccessibilityService.isServiceConnected.value &&
            app.keyMappingCoordinator.onKeyEvent(event)
        ) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun enforceEntryGate(launchIntent: Intent?, freshStart: Boolean) {
        val fromRecents = ((launchIntent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        val explicitEntry = launchIntent?.getBooleanExtra(EXTRA_FORCE_DISGUISE_GATE, false) == true
        if (freshStart || fromRecents || explicitEntry) {
            app.securityManager.clearSuppressBackgroundLock()
            app.securityManager.lockAndDisguise()
        }
    }

    private fun applyWindowPrivacyFlags() {
        val state = app.prefs.current
        if (state.blockScreenshots || state.hideFromRecents) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        val label = if (state.enableDisguise) getString(R.string.app_name_calendar) else getString(R.string.app_name)
        val iconRes = if (state.enableDisguise) R.mipmap.ic_launcher_calendar else R.mipmap.ic_launcher
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setTaskDescription(
                    ActivityManager.TaskDescription.Builder()
                        .setLabel(label)
                        .setIcon(iconRes)
                        .build()
                )
            } else {
                @Suppress("DEPRECATION")
                setTaskDescription(
                    ActivityManager.TaskDescription(
                        label,
                        BitmapFactory.decodeResource(resources, iconRes)
                    )
                )
            }
        }

        val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager
        am?.appTasks?.forEach { task ->
            runCatching { task.setExcludeFromRecents(state.hideFromRecents) }
        }
    }

    companion object {
        const val EXTRA_FORCE_DISGUISE_GATE = "com.kio.corvyn.FORCE_DISGUISE_GATE"

        fun createStealthEntryIntent(context: Context): Intent {
            return Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(EXTRA_FORCE_DISGUISE_GATE, true)
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun CorvynNavHost(
    app: CorvynApplication,
    introEpoch: Int,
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
                introEpoch = introEpoch,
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
                onOpenKeyMapping = { navController.navigate(Routes.KEY_MAPPING) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.KEY_MAPPING) {
            KeyMappingScreen(
                state = state,
                prefs = app.prefs,
                coordinator = app.keyMappingCoordinator,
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
                onOpenKeyMapping = { navController.navigate(Routes.KEY_MAPPING) },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
