package com.kio.corvyn.util

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import java.io.File

object StoragePathResolver {

    sealed class AddPathValidation {
        data class Valid(val normalizedPath: String) : AddPathValidation()
        data class Invalid(val reason: String) : AddPathValidation()
    }

    fun resolveTreeUriToPath(context: Context, uri: Uri): String? {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        if (uri.authority != "com.android.externalstorage.documents") {
            return null
        }
        val split = docId.split(":", limit = 2)
        val volumeId = split.getOrNull(0) ?: return null
        val relative = split.getOrNull(1)?.trimStart('/') ?: ""

        val basePath = if (volumeId.equals("primary", ignoreCase = true)) {
            Environment.getExternalStorageDirectory().absolutePath
        } else {
            findStorageVolumePath(context, volumeId) ?: "/storage/$volumeId"
        }

        return if (relative.isEmpty()) {
            basePath
        } else {
            "$basePath/$relative".trimEnd('/')
        }
    }

    private fun findStorageVolumePath(context: Context, uuid: String): String? {
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager ?: return null
        return sm.storageVolumes.firstOrNull { vol ->
            vol.uuid.equals(uuid, ignoreCase = true)
        }?.let { vol ->
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                vol.directory?.absolutePath
            } else {
                "/storage/$uuid"
            }
        }
    }

    fun validateFolderPath(rawPath: String, existingPaths: Set<String>): AddPathValidation {
        val normalized = runCatching {
            File(rawPath.trim()).canonicalPath
        }.getOrElse {
            rawPath.trim().trimEnd('/')
        }

        val extRoot = runCatching { Environment.getExternalStorageDirectory().canonicalPath }.getOrNull()
        if (normalized.isEmpty() ||
            normalized == "/" ||
            normalized == "/storage" ||
            normalized == "/storage/emulated" ||
            (extRoot != null && normalized == extRoot)
        ) {
            return AddPathValidation.Invalid("Please select a specific subfolder rather than internal storage root.")
        }

        val file = File(normalized)
        if (!file.exists() || !file.isDirectory) {
            return AddPathValidation.Invalid("Folder does not exist or is not local storage: $normalized")
        }

        for (existing in existingPaths) {
            val normExisting = runCatching { File(existing).canonicalPath }.getOrElse { existing }
            if (normalized == normExisting) {
                return AddPathValidation.Invalid("This folder is already in your hidden list.")
            }
            if (normalized.startsWith("$normExisting/") || normExisting.startsWith("$normalized/")) {
                return AddPathValidation.Invalid("Nested loop folder detected with '$normExisting'. Remove the conflicting folder first.")
            }
        }

        return AddPathValidation.Valid(normalized)
    }
}
