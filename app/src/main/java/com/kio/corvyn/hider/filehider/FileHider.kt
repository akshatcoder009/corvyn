package com.kio.corvyn.hider.filehider

import android.content.Context
import android.os.Build
import android.os.Environment
import android.util.Base64
import android.util.Log
import com.kio.corvyn.data.CorvynPrefs
import com.kio.corvyn.data.FileHiderMode
import com.kio.corvyn.data.HiderCheckResult
import com.kio.corvyn.util.MediaStoreHelper
import com.kio.corvyn.util.RootShell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import kotlin.experimental.inv

interface FileHider {
    val mode: FileHiderMode
    suspend fun checkAvailability(): HiderCheckResult
    suspend fun hide(paths: Set<String>): Result<Unit>
    suspend fun unhide(paths: Set<String>): Result<Unit>
}

class NoneFileHider : FileHider {
    override val mode = FileHiderMode.NONE
    override suspend fun checkAvailability() = HiderCheckResult(true, "File hiding is disabled.")
    override suspend fun hide(paths: Set<String>) = Result.success(Unit)
    override suspend fun unhide(paths: Set<String>) = Result.success(Unit)
}

class NoMediaFileHider(private val context: Context) : FileHider {
    override val mode = FileHiderMode.NOMEDIA

    override suspend fun checkAvailability(): HiderCheckResult {
        return if (hasStorageAccess()) {
            HiderCheckResult(true, "All-files access granted.")
        } else {
            HiderCheckResult(false, "All-files storage permission required.")
        }
    }

    override suspend fun hide(paths: Set<String>): Result<Unit> = withContext(Dispatchers.IO) {
        if (paths.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            for (dirPath in paths) {
                val dir = File(dirPath)
                if (!dir.exists() || !dir.isDirectory) continue
                val nomedia = File(dir, ".nomedia")
                if (!nomedia.exists()) {
                    nomedia.createNewFile()
                }
            }
            MediaStoreHelper.scanDirectories(context, paths)
        }
    }

    override suspend fun unhide(paths: Set<String>): Result<Unit> = withContext(Dispatchers.IO) {
        if (paths.isEmpty()) return@withContext Result.success(Unit)
        runCatching {
            for (dirPath in paths) {
                val nomedia = File(dirPath, ".nomedia")
                if (nomedia.exists() && nomedia.isFile) {
                    nomedia.delete()
                }
            }
            MediaStoreHelper.scanDirectories(context, paths)
        }
    }
}

class ChmodFileHider(private val context: Context) : FileHider {
    override val mode = FileHiderMode.CHMOD

    override suspend fun checkAvailability(): HiderCheckResult = withContext(Dispatchers.IO) {
        if (RootShell.isRootAvailable()) {
            HiderCheckResult(true, "Root access granted for Chmod mode.")
        } else {
            HiderCheckResult(false, "Could not gain root access.")
        }
    }

    override suspend fun hide(paths: Set<String>): Result<Unit> = applyChmod(paths, "0")
    override suspend fun unhide(paths: Set<String>): Result<Unit> = applyChmod(paths, "2770")

    private suspend fun applyChmod(paths: Set<String>, modeValue: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (paths.isEmpty()) return@withContext Result.success(Unit)
            val cmds = mutableListOf<String>()
            for (p in paths) {
                val target = if (p.startsWith("/storage/emulated/")) {
                    p.replaceFirst("/storage/emulated/", "/data/media/")
                } else {
                    Log.w(TAG, "Unsupported chmod path: $p")
                    continue
                }
                cmds.add("chmod -R $modeValue ${RootShell.quoteArg(target)}")
            }
            if (cmds.isEmpty()) return@withContext Result.success(Unit)
            val res = RootShell.exec(*cmds.toTypedArray())
            MediaStoreHelper.scanDirectories(context, paths)
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(IllegalStateException(res.stderr.ifBlank { "chmod failed" }))
        }

    companion object {
        private const val TAG = "ChmodFileHider"
    }
}

class ObfuscateFileHider(
    private val context: Context,
    private val prefs: CorvynPrefs
) : FileHider {
    override val mode = FileHiderMode.OBFUSCATE

    override suspend fun checkAvailability(): HiderCheckResult {
        return if (hasStorageAccess()) {
            HiderCheckResult(true, "All-files access granted.")
        } else {
            HiderCheckResult(false, "All-files storage permission required.")
        }
    }

    override suspend fun hide(paths: Set<String>): Result<Unit> = processAll(paths, hiding = true)
    override suspend fun unhide(paths: Set<String>): Result<Unit> = processAll(paths, hiding = false)

    private suspend fun processAll(paths: Set<String>, hiding: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (paths.isEmpty()) return@withContext Result.success(Unit)
            val settings = prefs.current
            runCatching {
                for (dirStr in paths) {
                    val root = Paths.get(dirStr)
                    if (!Files.exists(root) || !Files.isDirectory(root)) continue
                    processTree(
                        root = root,
                        hiding = hiding,
                        obfuscateHeader = settings.enableObfuscateFileHeader,
                        obfuscateText = settings.enableObfuscateTextFile,
                        obfuscateTextEnhanced = settings.enableObfuscateTextFileEnhanced
                    )
                }
                MediaStoreHelper.scanDirectories(context, paths)
            }
        }

    private fun processTree(
        root: Path,
        hiding: Boolean,
        obfuscateHeader: Boolean,
        obfuscateText: Boolean,
        obfuscateTextEnhanced: Boolean
    ) {
        Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                runCatching {
                    val fileName = file.fileName.toString()
                    if (hiding) {
                        if (isMarkedFilename(fileName) || isTemporaryName(fileName)) {
                            return FileVisitResult.CONTINUE
                        }
                        val shouldWhole = shouldProcessWholeOnHide(file, fileName, obfuscateText, obfuscateTextEnhanced)
                        val shouldHeader = !shouldWhole && obfuscateHeader
                        val mark = when {
                            shouldWhole -> MARK_WHOLE_CRV
                            shouldHeader -> MARK_HEADER_CRV
                            else -> MARK_NAME_CRV
                        }
                        // Atomic order: rename FIRST so failed renames (e.g. >255B NAME_MAX) NEVER invert content!
                        val renamed = renameFilename(file, hiding = true, mark = mark)
                            ?: return FileVisitResult.CONTINUE
                        if (shouldWhole || shouldHeader) {
                            runCatching {
                                if (shouldWhole) invertWholeFile(renamed) else invertFileHeader(renamed)
                            }.onFailure { err ->
                                // Revert filename cleanly if content inversion failed
                                renamed.toFile().renameTo(file.toFile())
                                throw err
                            }
                        }
                    } else {
                        if (!isMarkedFilename(fileName)) return FileVisitResult.CONTINUE
                        val wasWhole = isWholeMarked(fileName)
                        val wasHeader = !wasWhole && isHeaderMarked(fileName)
                        if (wasWhole) invertWholeFile(file)
                        else if (wasHeader) invertFileHeader(file)
                        val restored = renameFilename(file, hiding = false, mark = "")
                        if (restored == null && (wasWhole || wasHeader)) {
                            // Revert inversion so file stays consistent with its tag on rename failure
                            if (wasWhole) invertWholeFile(file) else invertFileHeader(file)
                        }
                    }
                }.onFailure {
                    Log.w(TAG, "Failed processing file $file", it)
                }
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, exc: java.io.IOException?): FileVisitResult {
                if (dir != root) {
                    runCatching {
                        val name = dir.fileName.toString()
                        if (hiding && !isMarkedFilename(name)) {
                            renameFilename(dir, hiding = true, mark = MARK_NAME_CRV)
                        } else if (!hiding && isMarkedFilename(name)) {
                            renameFilename(dir, hiding = false, mark = "")
                        }
                    }.onFailure {
                        Log.w(TAG, "Failed processing directory $dir", it)
                    }
                }
                return FileVisitResult.CONTINUE
            }
        })
    }

    private fun renameFilename(path: Path, hiding: Boolean, mark: String): Path? {
        val name = path.fileName.toString()
        val newName = if (hiding) {
            val encoded = Base64.encodeToString(
                name.toByteArray(StandardCharsets.UTF_8),
                BASE64_FLAGS
            )
            val candidate = ".$encoded$mark"
            // Respect Android POSIX NAME_MAX (255 bytes) cleanly to avoid silent rename failures
            if (candidate.toByteArray(StandardCharsets.UTF_8).size > 250) {
                Log.w(TAG, "Filename too long to obfuscate safely (>250B encoded): $name")
                return null
            }
            candidate
        } else {
            val stripped = stripFilenameExtras(name)
            val decodedBytes = runCatching { Base64.decode(stripped, BASE64_FLAGS) }.getOrNull() ?: return null
            String(decodedBytes, StandardCharsets.UTF_8)
        }
        val target = path.parent.resolve(newName)
        val srcFile = path.toFile()
        val dstFile = target.toFile()
        if (dstFile.exists()) return null
        return if (srcFile.renameTo(dstFile)) target else null
    }

    private fun invertFileHeader(path: Path) {
        val file = path.toFile()
        val mtime = file.lastModified()
        RandomAccessFile(file, "rw").use { raf ->
            val buf = ByteArray(8)
            val count = raf.read(buf).coerceIn(0, 8)
            if (count > 0) {
                for (i in 0 until count) {
                    buf[i] = buf[i].inv()
                }
                raf.seek(0L)
                raf.write(buf, 0, count)
            }
        }
        file.setLastModified(mtime)
    }

    private fun invertWholeFile(path: Path) {
        val file = path.toFile()
        val mtime = file.lastModified()
        RandomAccessFile(file, "rw").use { raf ->
            val buf = ByteArray(65_536)
            var offset = 0L
            while (true) {
                raf.seek(offset)
                val read = raf.read(buf)
                if (read <= 0) break
                for (i in 0 until read) {
                    buf[i] = buf[i].inv()
                }
                raf.seek(offset)
                raf.write(buf, 0, read)
                offset += read
            }
        }
        file.setLastModified(mtime)
    }

    private fun shouldProcessWholeOnHide(
        path: Path,
        filename: String,
        obfuscateText: Boolean,
        obfuscateTextEnhanced: Boolean
    ): Boolean {
        val sizeKb = (runCatching { Files.size(path) }.getOrDefault(0L) / 1024L).toInt()
        if (obfuscateTextEnhanced && sizeKb <= MAX_ENHANCED_SIZE_KB && isTextFileByContent(path)) {
            return true
        }
        if (obfuscateText && sizeKb <= MAX_TEXT_SIZE_KB && isTextExtension(filename)) {
            return true
        }
        return false
    }

    private fun isTextExtension(filename: String): Boolean {
        val lower = filename.lowercase()
        return TEXT_EXTENSIONS.any { lower.endsWith(".$it") }
    }

    private fun isTextFileByContent(path: Path): Boolean {
        return runCatching {
            val bytes = ByteArray(512)
            val read = Files.newInputStream(path).use { it.read(bytes) }
            if (read <= 0) return false
            for (i in 0 until read) {
                val b = bytes[i].toInt() and 0xFF
                if (b == 0) return false
            }
            true
        }.getOrDefault(false)
    }

    private fun isMarkedFilename(name: String): Boolean {
        return ALL_MARKS.any { name.endsWith(it) }
    }

    private fun isWholeMarked(name: String): Boolean {
        return name.endsWith(MARK_WHOLE_CRV) || name.endsWith(MARK_WHOLE_AMK)
    }

    private fun isHeaderMarked(name: String): Boolean {
        return name.endsWith(MARK_HEADER_CRV) || name.endsWith(MARK_HEADER_AMK)
    }

    private fun stripFilenameExtras(name: String): String {
        var s = if (name.startsWith(".")) name.substring(1) else name
        for (mark in ALL_MARKS) {
            if (s.endsWith(mark)) {
                s = s.removeSuffix(mark)
                break
            }
        }
        return s
    }

    companion object {
        fun isMarkedName(name: String): Boolean = ALL_MARKS.any { name.endsWith(it) }

        fun isTemporaryName(name: String): Boolean {
            val lower = name.lowercase()
            return lower.startsWith(".pending-") ||
                lower.endsWith(".tmp") ||
                lower.endsWith(".part") ||
                lower.endsWith(".crdownload") ||
                lower.endsWith(".download")
        }

        private const val TAG = "ObfuscateFileHider"
        private const val BASE64_FLAGS = Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        private const val MAX_TEXT_SIZE_KB = 30720
        private const val MAX_ENHANCED_SIZE_KB = 10240

        private const val MARK_NAME_CRV = "!crv"
        private const val MARK_WHOLE_CRV = "!crv1"
        private const val MARK_HEADER_CRV = "!crv2"
        private const val MARK_NAME_AMK = "!amk"
        private const val MARK_WHOLE_AMK = "!amk1"
        private const val MARK_HEADER_AMK = "!amk2"

        private val ALL_MARKS = listOf(
            MARK_WHOLE_CRV, MARK_HEADER_CRV, MARK_NAME_CRV,
            MARK_WHOLE_AMK, MARK_HEADER_AMK, MARK_NAME_AMK
        )

        private val TEXT_EXTENSIONS = setOf(
            "txt", "md", "json", "xml", "csv", "log", "html", "htm",
            "yaml", "yml", "ini", "conf", "cfg", "properties", "kt", "java", "py", "js", "ts"
        )
    }
}

fun hasStorageAccess(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        true
    }
}

object FileHiderFactory {
    fun create(context: Context, prefs: CorvynPrefs, mode: FileHiderMode): FileHider {
        return when (mode) {
            FileHiderMode.NONE -> NoneFileHider()
            FileHiderMode.NOMEDIA -> NoMediaFileHider(context)
            FileHiderMode.OBFUSCATE -> ObfuscateFileHider(context, prefs)
            FileHiderMode.CHMOD -> ChmodFileHider(context)
        }
    }
}
