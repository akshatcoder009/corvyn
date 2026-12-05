package com.kio.corvyn.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kio.corvyn.data.CorvynSettingsState
import com.kio.corvyn.data.FolderEntry
import com.kio.corvyn.hider.filehider.hasStorageAccess
import com.kio.corvyn.ui.components.CorvynBouncyIconButton
import com.kio.corvyn.ui.theme.CorvynMotion
import com.kio.corvyn.ui.theme.LocalReducedMotion
import com.kio.corvyn.ui.theme.bouncyTap
import com.kio.corvyn.ui.theme.cascadeItem
import com.kio.corvyn.ui.theme.ladderItem
import com.kio.corvyn.util.StoragePathResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SetHideFilesScreen(
    state: CorvynSettingsState,
    onAddFolder: (String) -> Unit,
    onRemoveFolder: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var hasPlayedLadder by rememberSaveable { mutableStateOf(false) }
    val shouldAnimateLadder = remember { !hasPlayedLadder && !reducedMotion }
    val ladderClock = remember { Animatable(if (shouldAnimateLadder) 0f else 900f) }
    LaunchedEffect(Unit) {
        if (shouldAnimateLadder) {
            ladderClock.animateTo(900f, tween(560, easing = LinearEasing))
            hasPlayedLadder = true
        }
    }

    var storageGranted by remember { mutableStateOf(hasStorageAccess()) }
    var showManualDialog by remember { mutableStateOf(false) }
    var manualPathInput by remember { mutableStateOf(Environment.getExternalStorageDirectory().absolutePath + "/") }
    var manualPathError by remember { mutableStateOf<String?>(null) }
    var folderToRemove by remember { mutableStateOf<FolderEntry?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                storageGranted = hasStorageAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Load folder child counts asynchronously on Dispatchers.IO so UI composition never stalls on large folders
    var folderEntries by remember {
        mutableStateOf(
            state.hideFilePaths.sorted().map { path ->
                val f = File(path)
                FolderEntry(path = path, name = f.name.ifEmpty { path }, exists = true, childCount = 0)
            }
        )
    }

    LaunchedEffect(state.hideFilePaths) {
        val loaded = withContext(Dispatchers.IO) {
            state.hideFilePaths.sorted().map { path ->
                val file = File(path)
                val exists = file.exists() && file.isDirectory
                val count = if (exists) (file.list()?.size ?: 0) else 0
                FolderEntry(
                    path = path,
                    name = file.name.ifEmpty { path },
                    exists = exists,
                    childCount = count
                )
            }
        }
        folderEntries = loaded
    }

    fun tryAddPath(rawPath: String) {
        when (val validation = StoragePathResolver.validateFolderPath(rawPath, state.hideFilePaths)) {
            is StoragePathResolver.AddPathValidation.Valid -> {
                onAddFolder(validation.normalizedPath)
                scope.launch {
                    snackbarHostState.showSnackbar("Added ${File(validation.normalizedPath).name}")
                }
            }
            is StoragePathResolver.AddPathValidation.Invalid -> {
                scope.launch {
                    snackbarHostState.showSnackbar(validation.reason)
                }
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val resolved = StoragePathResolver.resolveTreeUriToPath(context, uri)
            if (resolved == null) {
                scope.launch {
                    snackbarHostState.showSnackbar("Unsupported directory. Please pick local storage or enter path manually.")
                }
            } else {
                tryAddPath(resolved)
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text("Set Hide Files")
                        Text(
                            text = "Mode: ${state.fileHiderMode.displayName}",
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
                actions = {
                    CorvynBouncyIconButton(onClick = { showManualDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Add path manually")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            val fabInteraction = remember { MutableInteractionSource() }
            ExtendedFloatingActionButton(
                onClick = {
                    if (!reducedMotion) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    com.kio.corvyn.CorvynApplication.instance.securityManager.suppressNextBackgroundLock()
                    runCatching { folderPickerLauncher.launch(null) }
                        .onFailure { showManualDialog = true }
                },
                interactionSource = fabInteraction,
                modifier = Modifier.bouncyTap(fabInteraction, pressedScale = 0.94f),
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add folder") }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!storageGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    item(key = "storage_perm") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "All-files access required",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Grant Corvyn access to local storage so it can hide and restore your selected folders.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = {
                                        com.kio.corvyn.CorvynApplication.instance.securityManager.suppressNextBackgroundLock()
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        runCatching { context.startActivity(intent) }
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text("Grant access")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                if (folderEntries.isEmpty()) {
                    item(key = "empty_folders") {
                        val floatTransition = rememberInfiniteTransition(label = "emptyFolderFloat")
                        val bobDp by floatTransition.animateFloat(
                            initialValue = -5f,
                            targetValue = 5f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(2600, easing = FastOutSlowInEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "emptyFolderBob"
                        )
                        val manualInteraction = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 56.dp, start = 16.dp, end = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .size(52.dp)
                                    .graphicsLayer {
                                        if (!reducedMotion) {
                                            translationY = bobDp * density
                                        }
                                    }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "No hidden folders yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap \"Add folder\" to choose a local folder, or long-press to type a custom path.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            FilledTonalButton(
                                onClick = { showManualDialog = true },
                                interactionSource = manualInteraction,
                                modifier = Modifier.bouncyTap(manualInteraction, pressedScale = 0.92f)
                            ) {
                                Text("Enter path manually")
                            }
                        }
                    }
                } else {
                    items(folderEntries, key = { it.path }) { entry ->
                        val rungIdx = folderEntries.indexOf(entry).coerceAtMost(8)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .ladderItem(
                                    clockMsProvider = { ladderClock.value },
                                    startMs = 20f + rungIdx * 36f,
                                    durMs = 340f,
                                    riseDp = 16.dp,
                                    shiftXDp = 10.dp,
                                    animate = shouldAnimateLadder
                                )
                                .animateItem(
                                    fadeInSpec = CorvynMotion.silkyEffects(),
                                    fadeOutSpec = CorvynMotion.silkyEffects(),
                                    placementSpec = CorvynMotion.intOffsetFluid
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (entry.exists) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (entry.exists) {
                                            "${entry.path} · ${entry.childCount} items"
                                        } else {
                                            "${entry.path} · Missing on storage"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                CorvynBouncyIconButton(onClick = { folderToRemove = entry }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove ${entry.name}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                    item { Spacer(modifier = Modifier.height(80.dp)) }
                }
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = {
                showManualDialog = false
                manualPathError = null
            },
            title = { Text("Pick manually") },
            text = {
                Column {
                    Text(
                        text = "Enter an existing local directory path.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = manualPathInput,
                        onValueChange = {
                            manualPathInput = it
                            manualPathError = null
                        },
                        label = { Text("Folder path") },
                        singleLine = true,
                        isError = manualPathError != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AnimatedVisibility(visible = manualPathError != null) {
                        Text(
                            text = manualPathError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (val v = StoragePathResolver.validateFolderPath(manualPathInput, state.hideFilePaths)) {
                            is StoragePathResolver.AddPathValidation.Valid -> {
                                onAddFolder(v.normalizedPath)
                                showManualDialog = false
                                manualPathError = null
                            }
                            is StoragePathResolver.AddPathValidation.Invalid -> {
                                manualPathError = v.reason
                            }
                        }
                    }
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showManualDialog = false
                        manualPathError = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    folderToRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { folderToRemove = null },
            title = { Text("Remove hidden folder?") },
            text = { Text("Remove '${target.path}' from Corvyn's hidden list?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveFolder(target.path)
                        folderToRemove = null
                    }
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { folderToRemove = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
