package com.kio.corvyn.util

import android.content.Context
import android.media.MediaScannerConnection
import android.util.Log
import java.io.File

object MediaStoreHelper {
    private const val TAG = "MediaStoreHelper"

    fun scanDirectories(context: Context, paths: Set<String>) {
        if (paths.isEmpty()) return
        runCatching {
            val filesToScan = mutableListOf<String>()
            for (rootPath in paths) {
                val root = File(rootPath)
                if (!root.exists()) continue
                filesToScan.add(root.absolutePath)
                root.walkTopDown()
                    .maxDepth(4)
                    .take(256)
                    .forEach { file ->
                        filesToScan.add(file.absolutePath)
                    }
            }
            if (filesToScan.isNotEmpty()) {
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    filesToScan.toTypedArray(),
                    null
                ) { path, _ ->
                    Log.d(TAG, "Scanned: $path")
                }
            }
        }.onFailure {
            Log.w(TAG, "MediaStore scan failed", it)
        }
    }
}
