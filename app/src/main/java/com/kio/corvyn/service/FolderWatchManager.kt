package com.kio.corvyn.service

import android.os.Build
import android.os.FileObserver
import android.util.Log
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.data.FileHiderMode
import com.kio.corvyn.hider.HiderEngine
import com.kio.corvyn.hider.filehider.ObfuscateFileHider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Watches hidden folders recursively using FileObserver whenever the vault is hidden.
 * Any newly created, copied, or moved file/folder inside a hidden directory is debounced
 * and automatically hidden without requiring a manual unhide/rehide cycle.
 */
class FolderWatchManager(
    private val prefs: CorvynPrefs,
    private val hiderEngine: HiderEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observers = ConcurrentHashMap<String, FileObserver>()
    private var debounceJob: Job? = null

    private var syncJob: Job? = null

    fun syncWatching() {
        syncJob?.cancel()
        syncJob = scope.launch {
            syncWatchingInternal()
        }
    }

    @Synchronized
    private fun syncWatchingInternal() {
        val state = prefs.current
        val shouldWatch = state.isHidden &&
            state.autoHideNewFiles &&
            state.fileHiderMode != FileHiderMode.NONE &&
            state.hideFilePaths.isNotEmpty()

        if (!shouldWatch) {
            stopAll()
            return
        }

        val targetDirs = linkedSetOf<String>()
        for (rootPath in state.hideFilePaths) {
            val root = File(rootPath)
            if (!root.exists() || !root.isDirectory) continue
            root.walkTopDown()
                .maxDepth(8)
                .filter { it.isDirectory }
                .forEach { targetDirs.add(it.absolutePath) }
        }

        // Remove observers for directories no longer present/watched
        val toRemove = observers.keys.filter { it !in targetDirs }
        for (path in toRemove) {
            observers.remove(path)?.stopWatching()
        }

        // Start observers for newly discovered directories
        for (dirPath in targetDirs) {
            if (!observers.containsKey(dirPath)) {
                startObserverForDir(File(dirPath))
            }
        }
    }

    @Synchronized
    fun stopAll() {
        debounceJob?.cancel()
        debounceJob = null
        for ((_, observer) in observers) {
            runCatching { observer.stopWatching() }
        }
        observers.clear()
    }

    private fun startObserverForDir(dir: File) {
        val dirPath = dir.absolutePath
        val mask = FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO or FileObserver.CREATE

        val onFileEvent: (Int, String?) -> Unit = { event, relativePath ->
            if (!relativePath.isNullOrBlank()) {
                val name = File(relativePath).name
                val child = File(dir, relativePath)
                val shouldIgnore = name == ".nomedia" ||
                    ObfuscateFileHider.isMarkedName(name) ||
                    ObfuscateFileHider.isTemporaryName(name)

                if (!shouldIgnore) {
                    if ((event and FileObserver.CREATE) != 0 && child.isDirectory) {
                        // Watch newly created subfolder and hide its contents after settle
                        startObserverForDir(child)
                        scheduleAutoHideSweep()
                    } else if ((event and (FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO)) != 0) {
                        scheduleAutoHideSweep()
                    }
                }
            }
        }

        val observer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            object : FileObserver(dir, mask) {
                override fun onEvent(event: Int, path: String?) = onFileEvent(event, path)
            }
        } else {
            @Suppress("DEPRECATION")
            object : FileObserver(dirPath, mask) {
                override fun onEvent(event: Int, path: String?) = onFileEvent(event, path)
            }
        }

        runCatching {
            if (!observers.containsKey(dirPath)) {
                observer.startWatching()
                val prev = observers.putIfAbsent(dirPath, observer)
                if (prev != null) {
                    observer.stopWatching()
                } else {
                    Log.d(TAG, "Watching folder: $dirPath")
                }
            }
        }.onFailure {
            Log.w(TAG, "Failed watching $dirPath", it)
        }
    }

    private fun scheduleAutoHideSweep() {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(450L)
            val state = prefs.current
            if (state.isHidden && state.autoHideNewFiles && !state.isProcessing) {
                hiderEngine.hideNewAdditionsAsync {
                    syncWatching()
                }
            }
        }
    }

    companion object {
        private const val TAG = "FolderWatchManager"
    }
}
