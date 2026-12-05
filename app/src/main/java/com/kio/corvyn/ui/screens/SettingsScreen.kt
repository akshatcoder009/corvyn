package com.kio.corvyn.ui.screens

import android.Manifest
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.kio.corvyn.BuildConfig
import com.kio.corvyn.CorvynApplication
import com.kio.corvyn.R
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.data.CorvynSettingsState
import com.kio.corvyn.data.FileHiderMode
import com.kio.corvyn.data.ThemeMode
import com.kio.corvyn.hider.filehider.FileHiderFactory
import com.kio.corvyn.security.SecurityManager
import com.kio.corvyn.service.OpenCorvynQSTileService
import com.kio.corvyn.ui.components.CorvynBouncyIconButton
import com.kio.corvyn.ui.components.CorvynBouncySwitch
import com.kio.corvyn.ui.components.CorvynMinimalLogo
import com.kio.corvyn.util.LauncherIconController
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalReducedMotion
import com.kio.corvyn.ui.theme.cascadeItem
import com.kio.corvyn.ui.theme.ladderItem
import com.kio.corvyn.ui.theme.niagaraRowTouch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: CorvynSettingsState,
    prefs: CorvynPrefs,
    onSyncSurfaces: () -> Unit,
    onForceUnhide: () -> Unit,
    onUpdateScreenshotBlock: () -> Unit,
    onOpenKeyMapping: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var hasPlayedLadder by rememberSaveable { mutableStateOf(false) }
    val shouldAnimateLadder = remember { !hasPlayedLadder && !reducedMotion }
    val ladderClock = remember { Animatable(if (shouldAnimateLadder) 0f else 900f) }

    LaunchedEffect(Unit) {
        if (shouldAnimateLadder) {
            ladderClock.animateTo(900f, tween(600, easing = LinearEasing))
            hasPlayedLadder = true
        }
    }

    var showFileHiderDialog by remember { mutableStateOf(false) }
    var showObfuscateDialog by remember { mutableStateOf(false) }
    var showAutoHideDelayDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showForceUnhideDialog by remember { mutableStateOf(false) }
    var showHideIconDialog by remember { mutableStateOf(false) }
    var showDisguiseInfoDialog by remember { mutableStateOf(false) }
    var showDebugDialog by remember { mutableStateOf(false) }
    var showChmodWarningDialog by remember { mutableStateOf(false) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            prefs.setEnableQuickHideService(true)
            onSyncSurfaces()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Notification permission denied.")
            }
        }
    }

    fun guardUnhidden(action: () -> Unit) {
        if (state.isHidden) {
            scope.launch {
                snackbarHostState.showSnackbar("This setting is only available after unhiding.")
            }
        } else {
            action()
        }
    }

    fun requestAddOpenCorvynTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = context.getSystemService(StatusBarManager::class.java)
            if (sbm != null) {
                val tileLabel = if (state.enableDisguise) "Calendar" else "Open Corvyn"
                val tileIcon = if (state.enableDisguise) R.drawable.ic_qs_calendar else R.drawable.ic_qs_tile
                CorvynApplication.instance.securityManager.suppressNextBackgroundLock()
                sbm.requestAddTileService(
                    ComponentName(context, OpenCorvynQSTileService::class.java),
                    tileLabel,
                    AndroidIcon.createWithResource(context, tileIcon),
                    ContextCompat.getMainExecutor(context)
                ) { result ->
                    scope.launch {
                        val msg = when (result) {
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "\"$tileLabel\" added to Quick Settings!"
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "\"$tileLabel\" tile is already in Quick Settings."
                            else -> "You can add \"$tileLabel\" anytime from Quick Settings edit."
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                }
                return
            }
        }
        scope.launch {
            val tileLabel = if (state.enableDisguise) "Calendar" else "Open Corvyn"
            snackbarHostState.showSnackbar("Swipe down Quick Settings, tap Edit, and drag in \"$tileLabel\".")
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LargeTopAppBar(
                title = { Text("Settings") },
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
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                // SECTION: File Vault
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 20f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                    SectionHeader("File Vault")
                }
                Column(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 52f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                        SettingsNavRow(
                            icon = Icons.Rounded.Folder,
                            title = "File-hiding mode",
                            subtitle = "Current: ${state.fileHiderMode.displayName}",
                            enabled = !state.isHidden,
                            onClick = { guardUnhidden { showFileHiderDialog = true } }
                        )
                        AnimatedVisibility(visible = state.fileHiderMode == FileHiderMode.OBFUSCATE) {
                            SettingsNavRow(
                                icon = Icons.Rounded.Tune,
                                title = "Obfuscation options",
                                subtitle = buildString {
                                    append("Filenames")
                                    if (state.enableObfuscateFileHeader) append(" + File headers")
                                    if (state.enableObfuscateTextFile) append(" + Text content")
                                },
                                enabled = !state.isHidden,
                                onClick = { guardUnhidden { showObfuscateDialog = true } }
                            )
                        }
                        SettingsSwitchRow(
                            icon = Icons.Rounded.AutoMode,
                            title = "Auto-hide new files",
                            subtitle = "Automatically hide new items added inside hidden folders.",
                            checked = state.autoHideNewFiles,
                            onCheckedChange = {
                                prefs.setAutoHideNewFiles(it)
                                onSyncSurfaces()
                            }
                        )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }

                // SECTION: Quick Hide & Key Mapping
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 95f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                    SectionHeader("Quick Hide & Key Mapping")
                }
                Column(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 125f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                        SettingsNavRow(
                            icon = Icons.Rounded.Keyboard,
                            title = "Volume Key Mapping",
                            subtitle = if (state.activeKeyMappingCount == 0) {
                                "Map Vol Up + Down or 2× Vol clicks to Hide or Unhide"
                            } else {
                                "${state.activeKeyMappingCount} volume shortcut(s) active"
                            },
                            onClick = onOpenKeyMapping
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Quick Hide notification",
                            subtitle = "Persistent one-tap Hide notification while visible.",
                            checked = state.enableQuickHideService,
                            onCheckedChange = { checked ->
                                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        CorvynApplication.instance.securityManager.suppressNextBackgroundLock()
                                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        return@SettingsSwitchRow
                                    }
                                }
                                prefs.setEnableQuickHideService(checked)
                                onSyncSurfaces()
                            }
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Timer,
                            title = "Auto hide on screen off",
                            subtitle = "Automatically hide after the screen turns off.",
                            checked = state.enableAutoHide,
                            onCheckedChange = { prefs.setEnableAutoHide(it) }
                        )
                        AnimatedVisibility(visible = state.enableAutoHide) {
                            SettingsNavRow(
                                icon = Icons.Rounded.Timer,
                                title = "Auto hide delay",
                                subtitle = if (state.autoHideDelayMinutes == 0) {
                                    "Immediately when screen turns off"
                                } else {
                                    "${state.autoHideDelayMinutes} minute(s) after screen off"
                                },
                                onClick = { showAutoHideDelayDialog = true }
                            )
                        }
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Tune,
                            title = "Invert Quick Settings tile",
                            subtitle = "Highlight QS tile when Hidden instead of Visible.",
                            checked = state.invertTileColor,
                            onCheckedChange = {
                                prefs.setInvertTileColor(it)
                                onSyncSurfaces()
                            }
                        )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }

                // SECTION: Security & Stealth
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 170f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                    SectionHeader("Security & Stealth")
                }
                Column(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 200f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                    SettingsNavRow(
                        icon = Icons.Rounded.Lock,
                        title = "App lock password",
                        subtitle = if (state.hasPassword) "Password configured (tap to change or clear)" else "Require password to open Corvyn",
                        onClick = { showPasswordDialog = true }
                    )
                    AnimatedVisibility(visible = state.hasPassword && SecurityManager.isBiometricAvailable(context)) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = "Biometric authentication",
                            subtitle = "Use fingerprint or face unlock when available.",
                            checked = state.enableBiometricAuth,
                            onCheckedChange = { prefs.setEnableBiometricAuth(it) }
                        )
                    }
                    SettingsSwitchRow(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "App disguise (Calendar)",
                        subtitle = if (state.hideLauncherIcon) {
                            "Unavailable while launcher icon is hidden. Turn off Hide icon first."
                        } else {
                            "Disguise Corvyn as Calendar. Long-press Year (or tap 5×) to enter."
                        },
                        checked = state.enableDisguise,
                        enabled = !state.hideLauncherIcon,
                        onDisabledClick = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Turn off Hide launcher icon first to use Calendar disguise.")
                            }
                        },
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showDisguiseInfoDialog = true
                            } else {
                                prefs.setEnableDisguise(false)
                                LauncherIconController.syncLauncherIcon(context, prefs.current)
                                onSyncSurfaces()
                            }
                        }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "Hide launcher icon",
                        subtitle = if (state.enableDisguise) {
                            "Unavailable while App disguise is active. Turn off App disguise first."
                        } else {
                            "Hide Corvyn from launcher. Dial *#*#267896#*#* (corvyn) or use Quick Tile to open."
                        },
                        checked = state.hideLauncherIcon,
                        enabled = !state.enableDisguise,
                        onDisabledClick = {
                            scope.launch {
                                snackbarHostState.showSnackbar("Turn off App disguise first to hide the launcher icon.")
                            }
                        },
                        onCheckedChange = { checked ->
                            if (checked) {
                                showHideIconDialog = true
                            } else {
                                prefs.setHideLauncherIcon(false)
                                LauncherIconController.syncLauncherIcon(context, prefs.current)
                                onSyncSurfaces()
                            }
                        }
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.DashboardCustomize,
                        title = if (state.enableDisguise) "Add \"Calendar\" Quick Tile" else "Add \"Open Corvyn\" Quick Tile",
                        subtitle = "1-tap access from notification shade even when launcher icon is hidden.",
                        onClick = { requestAddOpenCorvynTile() }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.ScreenshotMonitor,
                        title = "Block screenshots",
                        subtitle = "Block screenshots and blur Corvyn in Recents.",
                        checked = state.blockScreenshots,
                        onCheckedChange = {
                            prefs.setBlockScreenshots(it)
                            onUpdateScreenshotBlock()
                        }
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.VisibilityOff,
                        title = "Hide from Recents",
                        subtitle = "Exclude Corvyn from the recent apps switcher.",
                        checked = state.hideFromRecents,
                        onCheckedChange = {
                            prefs.setHideFromRecents(it)
                            onUpdateScreenshotBlock()
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }

                // SECTION: Appearance
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 245f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                    SectionHeader("Appearance")
                }
                Column(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 275f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                        SettingsNavRow(
                            icon = Icons.Rounded.DarkMode,
                            title = "Theme",
                            subtitle = state.themeMode.displayName,
                            onClick = { showThemeDialog = true }
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            SettingsSwitchRow(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Dynamic color",
                                subtitle = "Adapt Corvyn's Material 3 palette to your wallpaper.",
                                checked = state.enableDynamicColor,
                                onCheckedChange = { prefs.setEnableDynamicColor(it) }
                            )
                        }
                        SettingsSwitchRow(
                            icon = Icons.Rounded.NotificationsOff,
                            title = "Disable toasts",
                            subtitle = "Silence toast popups during hide and unhide actions.",
                            checked = state.disableToasts,
                            onCheckedChange = { prefs.setDisableToasts(it) }
                        )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }

                // SECTION: Recovery & Diagnostics
                Box(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 320f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                    SectionHeader("Recovery & Diagnostics")
                }
                Column(modifier = Modifier.ladderItem({ ladderClock.value }, startMs = 350f, durMs = 340f, riseDp = 16.dp, shiftXDp = 12.dp, animate = shouldAnimateLadder)) {
                    SettingsNavRow(
                        icon = Icons.Rounded.Restore,
                        title = "Force unhide",
                        subtitle = "Attempt to restore all hidden folders if stuck hidden.",
                        tintError = true,
                        onClick = { showForceUnhideDialog = true }
                    )
                    SettingsNavRow(
                        icon = Icons.Rounded.BugReport,
                        title = "Debug info",
                        subtitle = "Corvyn ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Inspect diagnostics",
                        onClick = { showDebugDialog = true }
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CorvynMinimalLogo(
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CORVYN · v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    // --- Dialogs ---

    if (showFileHiderDialog) {
        var checkingMode by remember { mutableStateOf<FileHiderMode?>(null) }
        var checkMessage by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (checkingMode == null) showFileHiderDialog = false },
            title = { Text("File-hiding mode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (mode in FileHiderMode.entries) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = checkingMode == null) {
                                    if (mode == FileHiderMode.CHMOD) {
                                        showFileHiderDialog = false
                                        showChmodWarningDialog = true
                                    } else {
                                        checkingMode = mode
                                        checkMessage = null
                                        scope.launch {
                                            val res = FileHiderFactory.create(context, prefs, mode).checkAvailability()
                                            checkingMode = null
                                            if (res.available) {
                                                prefs.setFileHiderMode(mode)
                                                showFileHiderDialog = false
                                                snackbarHostState.showSnackbar("File hider: ${mode.displayName}")
                                            } else {
                                                checkMessage = res.message
                                            }
                                        }
                                    }
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (checkingMode == mode) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            } else {
                                RadioButton(selected = state.fileHiderMode == mode, onClick = null)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(mode.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    AnimatedVisibility(visible = checkMessage != null) {
                        Text(
                            text = checkMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFileHiderDialog = false }, enabled = checkingMode == null) {
                    Text("Close")
                }
            }
        )
    }

    if (showChmodWarningDialog) {
        AlertDialog(
            onDismissRequest = { showChmodWarningDialog = false },
            title = { Text("Chmod root warning") },
            text = {
                Text("Some devices reported boot issues with ChmodFileHider when applied to broad directories. Test on a non-critical folder first.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showChmodWarningDialog = false
                        scope.launch {
                            val res = FileHiderFactory.create(context, prefs, FileHiderMode.CHMOD).checkAvailability()
                            if (res.available) {
                                prefs.setFileHiderMode(FileHiderMode.CHMOD)
                                snackbarHostState.showSnackbar("Activated Chmod file hider")
                            } else {
                                snackbarHostState.showSnackbar(res.message)
                            }
                        }
                    }
                ) {
                    Text("Activate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChmodWarningDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showObfuscateDialog) {
        AlertDialog(
            onDismissRequest = { showObfuscateDialog = false },
            title = { Text("Obfuscation options") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Obfuscate file headers", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Invert first 8 bytes so files cannot be previewed or opened externally.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.enableObfuscateFileHeader,
                            onCheckedChange = { prefs.setEnableObfuscateFileHeader(it) }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fully obfuscate text files", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Obfuscate full contents of .txt, .md, .json, .xml, etc. (up to 30 MB).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.enableObfuscateTextFile,
                            onCheckedChange = { prefs.setEnableObfuscateTextFile(it) }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enhanced text detection", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Inspect file bytes regardless of extension (up to 10 MB, slower).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.enableObfuscateTextFileEnhanced,
                            onCheckedChange = { prefs.setEnableObfuscateTextFileEnhanced(it) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showObfuscateDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    if (showAutoHideDelayDialog) {
        var sliderVal by remember { mutableIntStateOf(state.autoHideDelayMinutes) }
        AlertDialog(
            onDismissRequest = { showAutoHideDelayDialog = false },
            title = { Text("Auto hide delay") },
            text = {
                Column {
                    Text(
                        text = if (sliderVal == 0) "Immediately when screen turns off" else "$sliderVal minute(s) after screen off",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Slider(
                        value = sliderVal.toFloat(),
                        onValueChange = { sliderVal = it.roundToInt() },
                        valueRange = 0f..60f,
                        steps = 11
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        prefs.setAutoHideDelayMinutes(sliderVal)
                        showAutoHideDelayDialog = false
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoHideDelayDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPasswordDialog) {
        var pw1 by remember { mutableStateOf("") }
        var pw2 by remember { mutableStateOf("") }
        var pwError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPasswordDialog = false },
            title = { Text(if (state.hasPassword) "Change app lock password" else "Set app lock password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pw1,
                        onValueChange = { pw1 = it; pwError = null },
                        label = { Text("Password (3–15 characters)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pw2,
                        onValueChange = { pw2 = it; pwError = null },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    AnimatedVisibility(visible = pwError != null) {
                        Text(pwError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                    TextButton(
                    onClick = {
                        when {
                            pw1.length !in 3..15 -> pwError = "Password must be between 3 and 15 characters."
                            pw1 != pw2 -> pwError = "Passwords do not match."
                            else -> {
                                val nextPw = pw1
                                showPasswordDialog = false
                                scope.launch {
                                    withContext(Dispatchers.Default) { prefs.setPassword(nextPw) }
                                    snackbarHostState.showSnackbar("App lock password saved.")
                                }
                            }
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                Row {
                    if (state.hasPassword) {
                        TextButton(
                            onClick = {
                                showPasswordDialog = false
                                scope.launch {
                                    withContext(Dispatchers.Default) { prefs.setPassword(null) }
                                    prefs.setEnableBiometricAuth(false)
                                    snackbarHostState.showSnackbar("App lock password removed.")
                                }
                            }
                        ) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showPasswordDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showHideIconDialog) {
        var countdown by remember { mutableIntStateOf(5) }
        LaunchedEffect(Unit) {
            while (countdown > 0) {
                delay(1000)
                countdown--
            }
        }
        AlertDialog(
            onDismissRequest = { showHideIconDialog = false },
            title = { Text("Hide Corvyn icon?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "This hides Corvyn from your launcher and disables Calendar disguise so they never conflict.\n\n" +
                            "To open Corvyn anytime:\n" +
                            "• Dial *#*#267896#*#* (267896 spells \"corvyn\" on T9 keypad)\n" +
                            "• Tap \"Open Corvyn\" or long-press \"Corvyn\" in Quick Settings\n" +
                            "• Or place the 1×1 \"Corvyn Quick Open\" widget"
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Corvyn Dial Code", "*#*#267896#*#*"))
                            scope.launch { snackbarHostState.showSnackbar("Copied *#*#267896#*#*") }
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy *#*#267896#*#*")
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = { requestAddOpenCorvynTile() }
                    ) {
                        Text("Add Quick Tile")
                    }
                    TextButton(
                        enabled = countdown == 0,
                        onClick = {
                            prefs.setHideLauncherIcon(true)
                            LauncherIconController.syncLauncherIcon(context, prefs.current)
                            onSyncSurfaces()
                            showHideIconDialog = false
                        }
                    ) {
                        Text(if (countdown > 0) "Hide (${countdown}s)" else "Hide icon")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showHideIconDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDisguiseInfoDialog) {
        AlertDialog(
            onDismissRequest = { showDisguiseInfoDialog = false },
            title = { Text("Enable Calendar disguise?") },
            text = {
                Text("Corvyn's launcher icon and entry screen will appear as a Calendar app (and Hide launcher icon stays off so they never conflict).\n\nTo enter Corvyn anytime: long-press the Year number (e.g. 2026) at the top-left of the Calendar, or tap it 5 times.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        prefs.setEnableDisguise(true)
                        CorvynApplication.instance.securityManager.lockAndDisguise()
                        LauncherIconController.syncLauncherIcon(context, prefs.current)
                        onSyncSurfaces()
                        showDisguiseInfoDialog = false
                    }
                ) {
                    Text("Enable")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisguiseInfoDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Select theme") },
            text = {
                Column {
                    for (mode in ThemeMode.entries) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    prefs.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = state.themeMode == mode, onClick = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(mode.displayName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    if (showForceUnhideDialog) {
        var countdown by remember { mutableIntStateOf(5) }
        LaunchedEffect(Unit) {
            while (countdown > 0) {
                delay(1000)
                countdown--
            }
        }
        AlertDialog(
            onDismissRequest = { showForceUnhideDialog = false },
            title = { Text("Force unhide?") },
            text = {
                Text("WARNING: Force unhide attempts to restore all configured hidden folders immediately. Only use this if normal unhide failed.")
            },
            confirmButton = {
                TextButton(
                    enabled = countdown == 0,
                    onClick = {
                        showForceUnhideDialog = false
                        onForceUnhide()
                    }
                ) {
                    Text(if (countdown > 0) "Confirm (${countdown}s)" else "Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForceUnhideDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDebugDialog) {
        val debugText = remember(state) {
            buildString {
                appendLine("Corvyn ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("Hidden state: ${state.isHidden}")
                appendLine("File Hider: ${state.fileHiderMode.displayName}")
                appendLine("Auto-hide new files: ${state.autoHideNewFiles}")
                appendLine("Hidden folders count: ${state.hideFilePaths.size}")
                appendLine("App lock: ${state.hasPassword} | Disguise: ${state.enableDisguise}")
                appendLine("Launcher icon hidden: ${state.hideLauncherIcon} | Recents hidden: ${state.hideFromRecents}")
                appendLine("Active key shortcuts: ${state.activeKeyMappingCount}")
            }
        }
        AlertDialog(
            onDismissRequest = { showDebugDialog = false },
            title = { Text("Debug info") },
            text = {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = debugText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Corvyn Debug Info", debugText))
                        showDebugDialog = false
                        scope.launch { snackbarHostState.showSnackbar("Copied debug info") }
                    }
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDebugDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp, start = 6.dp)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    tintError: Boolean = false,
    onClick: () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val alpha = if (enabled) 1f else 0.45f
    val iconColor = when {
        tintError -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .niagaraRowTouch(interactionSource, nudgeDp = 6.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    if (!reducedMotion) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor.copy(alpha = alpha),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = (if (tintError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    .copy(alpha = alpha)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onDisabledClick: (() -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val alpha = if (enabled) 1f else 0.45f
    val iconHop = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (!reducedMotion && enabled) {
            iconHop.snapTo(1.16f)
            iconHop.animateTo(1f, CorvynMotion.playfulSpring())
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .niagaraRowTouch(interactionSource, nudgeDp = if (enabled) 5.dp else 0.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = {
                    if (!enabled) {
                        onDisabledClick?.invoke()
                        return@clickable
                    }
                    if (!reducedMotion) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onCheckedChange(!checked)
                }
            )
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = iconHop.value
                    scaleY = iconHop.value
                }
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        CorvynBouncySwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = {
                if (enabled) onCheckedChange(it) else onDisabledClick?.invoke()
            }
        )
    }
}
