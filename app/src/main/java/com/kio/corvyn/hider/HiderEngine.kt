package com.kio.corvyn.hider

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.data.FileHiderMode
import com.kio.corvyn.hider.filehider.FileHiderFactory
import com.kio.corvyn.service.AutoHideScheduler
import com.kio.corvyn.service.CorvynQSTileService
import com.kio.corvyn.service.OpenCorvynQSTileService
import com.kio.corvyn.service.QuickHideService
import com.kio.corvyn.util.LauncherIconController
import com.kio.corvyn.widget.ToggleWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class HideActionOutcome(
    val success: Boolean,
    val message: String,
    val needsHiderSetup: Boolean = false
)

class HiderEngine(
    context: Context,
    private val prefs: CorvynPrefs
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mutex = Mutex()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun toggleAsync(onResult: ((HideActionOutcome) -> Unit)? = null) {
        scope.launch {
            val outcome = if (prefs.current.isHidden) unhide() else hide()
            if (onResult != null) {
                mainHandler.post { onResult(outcome) }
            }
        }
    }

    fun hideAsync(onResult: ((HideActionOutcome) -> Unit)? = null) {
        scope.launch {
            val outcome = hide()
            if (onResult != null) {
                mainHandler.post { onResult(outcome) }
            }
        }
    }

    fun unhideAsync(onResult: ((HideActionOutcome) -> Unit)? = null) {
        scope.launch {
            val outcome = unhide()
            if (onResult != null) {
                mainHandler.post { onResult(outcome) }
            }
        }
    }

    fun forceUnhideAsync(onResult: ((HideActionOutcome) -> Unit)? = null) {
        scope.launch {
            val outcome = forceUnhide()
            if (onResult != null) {
                mainHandler.post { onResult(outcome) }
            }
        }
    }

    /**
     * Silently hides any newly added unmarked files inside watched hidden folders
     * while the vault is already in Hidden state.
     */
    fun hideNewAdditionsAsync(onComplete: (() -> Unit)? = null) {
        scope.launch {
            mutex.withLock {
                val settings = prefs.current
                if (settings.isHidden &&
                    settings.autoHideNewFiles &&
                    settings.fileHiderMode != FileHiderMode.NONE &&
                    settings.hideFilePaths.isNotEmpty()
                ) {
                    val fileHider = FileHiderFactory.create(appContext, prefs, settings.fileHiderMode)
                    if (fileHider.checkAvailability().available) {
                        fileHider.hide(settings.hideFilePaths)
                    }
                }
            }
            if (onComplete != null) {
                mainHandler.post { onComplete() }
            }
        }
    }

    suspend fun hide(): HideActionOutcome = mutex.withLock {
        val settings = prefs.current
        if (settings.fileHiderMode == FileHiderMode.NONE) {
            return HideActionOutcome(
                success = false,
                message = "File hiding is disabled. Choose a file-hiding mode in Settings.",
                needsHiderSetup = true
            )
        }

        prefs.setProcessing(true)
        return try {
            val errors = mutableListOf<String>()

            if (settings.hideFilePaths.isNotEmpty()) {
                val fileHider = FileHiderFactory.create(appContext, prefs, settings.fileHiderMode)
                val check = fileHider.checkAvailability()
                if (!check.available) {
                    errors.add(check.message)
                } else {
                    fileHider.hide(settings.hideFilePaths).onFailure {
                        errors.add(it.message ?: "File hide failed")
                    }
                }
            }

            prefs.setIsHidden(true)
            syncSystemSurfaces()

            if (!settings.disableToasts) {
                showToast(if (errors.isEmpty()) "Hidden" else "Hidden with warnings")
            }
            if (errors.isEmpty()) {
                HideActionOutcome(true, "Everything is now hidden.")
            } else {
                HideActionOutcome(false, errors.joinToString("\n"))
            }
        } finally {
            prefs.setProcessing(false)
        }
    }

    suspend fun unhide(): HideActionOutcome = mutex.withLock {
        val settings = prefs.current
        prefs.setProcessing(true)
        return try {
            val errors = mutableListOf<String>()

            if (settings.fileHiderMode != FileHiderMode.NONE && settings.hideFilePaths.isNotEmpty()) {
                val fileHider = FileHiderFactory.create(appContext, prefs, settings.fileHiderMode)
                val check = fileHider.checkAvailability()
                if (!check.available) {
                    errors.add(check.message)
                } else {
                    fileHider.unhide(settings.hideFilePaths).onFailure {
                        errors.add(it.message ?: "File unhide failed")
                    }
                }
            }

            prefs.setIsHidden(false)
            syncSystemSurfaces()

            if (!settings.disableToasts) {
                showToast(if (errors.isEmpty()) "Unhidden" else "Unhidden with warnings")
            }
            if (errors.isEmpty()) {
                HideActionOutcome(true, "Everything is now visible.")
            } else {
                HideActionOutcome(false, errors.joinToString("\n"))
            }
        } finally {
            prefs.setProcessing(false)
        }
    }

    suspend fun forceUnhide(): HideActionOutcome = mutex.withLock {
        val settings = prefs.current
        prefs.setProcessing(true)
        return try {
            if (settings.hideFilePaths.isNotEmpty() && settings.fileHiderMode != FileHiderMode.NONE) {
                FileHiderFactory.create(appContext, prefs, settings.fileHiderMode)
                    .unhide(settings.hideFilePaths)
            }
            prefs.setIsHidden(false)
            syncSystemSurfaces()
            showToast("Force unhide completed")
            HideActionOutcome(true, "Force unhide completed.")
        } finally {
            prefs.setProcessing(false)
        }
    }

    fun syncSystemSurfaces() {
        scope.launch {
            val state = prefs.current
            AutoHideScheduler.cancelPendingAutoHide(appContext)
            QuickHideService.syncWithState(appContext, state)
            com.kio.corvyn.CorvynApplication.instance.keyMappingCoordinator.syncConfig()
            LauncherIconController.syncLauncherIcon(appContext, state)
            CorvynQSTileService.requestRefresh(appContext)
            OpenCorvynQSTileService.requestRefresh(appContext)
            ToggleWidget.refreshAll(appContext)
        }
    }

    private fun showToast(text: String) {
        mainHandler.post {
            Toast.makeText(appContext, text, Toast.LENGTH_SHORT).show()
        }
    }
}
