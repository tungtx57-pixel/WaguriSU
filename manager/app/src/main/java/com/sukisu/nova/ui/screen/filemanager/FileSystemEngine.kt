package com.sukisu.nova.ui.screen.filemanager

import android.system.Os
import android.system.OsConstants
import android.util.Base64
import com.sukisu.nova.ksuApp
import com.sukisu.nova.ui.util.getRootShell
import com.sukisu.nova.ui.util.shellQuote
import com.topjohnwu.superuser.ShellUtils
import com.topjohnwu.superuser.io.SuFile
import com.topjohnwu.superuser.io.SuFileInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32

internal object FileSystemEngine {

    private val SCRIPT_EXTENSIONS = setOf("sh", "bash", "zsh", "ash", "rc")

    private val CODE_EXTENSIONS = setOf(
        "kt", "kts", "java", "rs", "c", "h", "cpp", "hpp", "cc", "py", "js", "mjs",
        "ts", "tsx", "jsx", "sh", "bash", "zsh", "rc", "xml", "json", "yml", "yaml",
        "toml", "gradle", "cmake", "mk", "css", "scss", "html", "htm", "sql", "go",
        "php", "rb", "lua", "smali", "pro", "sepolicy",
    )

    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "log", "prop", "conf", "cfg", "ini", "csv", "tsv", "env",
        "list", "map", "rule", "rules", "te", "cil", "service", "fstab", "hosts",
        "license", "gitignore", "properties",
    )

    private val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "heic", "heif")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "3gpp", "m4v", "ts", "mts", "flv", "wmv", "ogv")
    private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "flac", "m4a", "aac", "opus", "amr", "wma")

    fun isScriptFile(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.substringAfterLast('.', "") in SCRIPT_EXTENSIONS
    }

    fun isRcFile(name: String): Boolean = name.endsWith(".rc", ignoreCase = true)

    fun isVideoFile(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return lower.substringAfterLast('.', "") in VIDEO_EXTENSIONS
    }

    fun normalizePath(raw: String): String {
        val trimmed = raw.trim().ifEmpty { "/" }
        val normalized = if (trimmed.startsWith("/")) trimmed else "/$trimmed"
        val parts = ArrayDeque<String>()
        for (segment in normalized.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeLast()
                else -> parts.addLast(segment)
            }
        }
        return if (parts.isEmpty()) "/" else "/" + parts.joinToString("/")
    }

    fun parentOf(path: String): String {
        val norm = normalizePath(path)
        if (norm == "/") return "/"
        val idx = norm.lastIndexOf('/')
        return if (idx <= 0) "/" else norm.substring(0, idx)
    }

    fun joinPath(dir: String, name: String): String {
        val cleanDir = normalizePath(dir)
        val cleanName = name.trimStart('/')
        return if (cleanDir == "/") "/$cleanName" else "$cleanDir/$cleanName"
    }

    fun classifyFile(entry: FileEntry): FileCategory {
        if (entry.isDirectory) return FileCategory.DIRECTORY
        if (entry.isSymlink) return FileCategory.SYMLINK
        val lower = entry.name.lowercase(Locale.ROOT)
        val ext = lower.substringAfterLast('.', "")
        return when {
            lower.endsWith(".apk") || lower.endsWith(".apks") || lower.endsWith(".xapk") -> FileCategory.APK
            ArchiveEngine.isSupportedArchive(lower) -> FileCategory.ARCHIVE
            ext in IMAGE_EXTENSIONS -> FileCategory.IMAGE
            ext in SCRIPT_EXTENSIONS -> FileCategory.SCRIPT
            ext in CODE_EXTENSIONS -> FileCategory.CODE
            ext in TEXT_EXTENSIONS ||
                lower in setOf("makefile", "build.prop", "module.prop", "hosts", "fstab", "passwd", "group", "readme") -> FileCategory.TEXT
            ext in VIDEO_EXTENSIONS -> FileCategory.VIDEO
            ext in AUDIO_EXTENSIONS -> FileCategory.AUDIO_VIDEO
            else -> FileCategory.BINARY
        }
    }

    fun isLikelyText(entry: FileEntry): Boolean {
        val cat = classifyFile(entry)
        return cat == FileCategory.SCRIPT || cat == FileCategory.CODE || cat == FileCategory.TEXT
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 0L) return "—"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.ROOT, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.ROOT, "%.2f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.ROOT, "%.2f GB", gb)
    }

    fun formatShortSize(bytes: Long): String {
        if (bytes < 0L) return "—"
        if (bytes < 1024L) return "${bytes}B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.ROOT, "%.2fK", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.ROOT, "%.2fM", mb)
        val gb = mb / 1024.0
        return String.format(Locale.ROOT, "%.2fG", gb)
    }

    fun formatShortTimestamp(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("yy-MM-dd HH:mm", Locale.ROOT)
        return sdf.format(Date(millis))
    }

    fun getStorageSpace(path: String): StorageSpaceInfo? = runCatching {
        var target = normalizePath(path)
        var probe = File(target)
        while (!probe.exists() && target != "/") {
            target = parentOf(target)
            probe = File(target)
        }
        val stat = android.os.StatFs(probe.absolutePath)
        StorageSpaceInfo(
            path = path,
            totalBytes = stat.totalBytes,
            availableBytes = stat.availableBytes,
        )
    }.getOrNull()

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "—"
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT)
        return sdf.format(Date(millis))
    }

    fun listDirectory(path: String, useRoot: Boolean): Result<List<FileEntry>> = runCatching {
        val cleanPath = normalizePath(path)
        if (useRoot) {
            listDirectoryRoot(cleanPath)
        } else {
            listDirectoryLocal(cleanPath)
        }
    }

    private fun listDirectoryLocal(path: String): List<FileEntry> {
        val dir = File(path)
        if (!dir.exists()) error("Directory not found: $path")
        val children = dir.listFiles() ?: error("Permission denied: $path")
        return children.map { child ->
            val stat = runCatching { Os.lstat(child.absolutePath) }.getOrNull()
            val mode = stat?.st_mode ?: 0
            val isSymlink = stat != null && OsConstants.S_ISLNK(mode)
            val symlinkTarget = if (isSymlink) runCatching { Os.readlink(child.absolutePath) }.getOrNull() else null
            val isDir = if (isSymlink) child.isDirectory else (stat?.let { OsConstants.S_ISDIR(mode) } ?: child.isDirectory)
            val permBits = mode and 0x0FFF
            val perms = if (stat != null) modeToSymbolic(isDir, isSymlink, mode) else if (isDir) "drwxr-xr-x" else "-rw-r--r--"
            val octal = if (stat != null) String.format(Locale.ROOT, "%04o", permBits) else if (isDir) "0755" else "0644"
            FileEntry(
                name = child.name,
                path = child.absolutePath,
                isDirectory = isDir,
                isSymlink = isSymlink,
                symlinkTarget = symlinkTarget,
                size = if (isDir) 0L else (stat?.st_size ?: child.length()),
                lastModified = stat?.let { it.st_mtime * 1000L } ?: child.lastModified(),
                permissions = perms,
                octalMode = octal,
                uid = stat?.st_uid ?: 0,
                gid = stat?.st_gid ?: 0,
            )
        }
    }

    private fun listDirectoryRoot(path: String): List<FileEntry> {
        val shell = getRootShell(globalMnt = true)
        val quoted = path.shellQuote()
        val statCmd = "cd $quoted && find . -mindepth 1 -maxdepth 1 -exec stat -c '%F\t%A\t%a\t%u\t%g\t%s\t%Y\t%U\t%G\t%n' {} + 2>/dev/null"
        val res = shell.newJob().add(statCmd).to(ArrayList<String>(), ArrayList<String>()).exec()
        val entries = mutableListOf<FileEntry>()
        val symlinkPaths = mutableListOf<String>()

        if (res.isSuccess && res.out.isNotEmpty()) {
            for (line in res.out) {
                val parts = line.split('\t', limit = 10)
                if (parts.size < 10) continue
                val fileType = parts[0].lowercase(Locale.ROOT)
                val symbolic = parts[1]
                val octalRaw = parts[2].padStart(4, '0').takeLast(4)
                val uid = parts[3].toIntOrNull() ?: 0
                val gid = parts[4].toIntOrNull() ?: 0
                val size = parts[5].toLongOrNull() ?: 0L
                val mtimeSec = parts[6].toLongOrNull() ?: 0L
                val relName = parts[9].removePrefix("./")
                if (relName.isEmpty() || relName == "." || relName == "..") continue
                val fullPath = joinPath(path, relName)
                val isSymlink = fileType.contains("link") || symbolic.startsWith('l')
                val isDir = fileType.contains("directory") || symbolic.startsWith('d')
                if (isSymlink) symlinkPaths += fullPath
                entries += FileEntry(
                    name = relName,
                    path = fullPath,
                    isDirectory = isDir,
                    isSymlink = isSymlink,
                    size = if (isDir) 0L else size,
                    lastModified = mtimeSec * 1000L,
                    permissions = symbolic,
                    octalMode = octalRaw,
                    uid = uid,
                    gid = gid,
                    ownerName = parts[7],
                    groupName = parts[8],
                )
            }
        } else {
            val suDir = SuFile(path)
            if (!suDir.exists()) error("Directory not found: $path")
            val children = suDir.listFiles() ?: return emptyList()
            for (child in children) {
                entries += FileEntry(
                    name = child.name,
                    path = child.absolutePath,
                    isDirectory = child.isDirectory,
                    size = if (child.isDirectory) 0L else child.length(),
                    lastModified = child.lastModified(),
                    permissions = if (child.isDirectory) "drwxr-xr-x" else "-rw-r--r--",
                    octalMode = if (child.isDirectory) "0755" else "0644",
                )
            }
        }

        if (symlinkPaths.isNotEmpty()) {
            val resolveCmd = buildString {
                for (sp in symlinkPaths) {
                    append("t=$(readlink ")
                    append(sp.shellQuote())
                    append(" 2>/dev/null); d=0; [ -d ")
                    append(sp.shellQuote())
                    append(" ] && d=1; printf '%s\\t%s\\t%s\\n' ")
                    append(sp.shellQuote())
                    append(" \"${'$'}d\" \"${'$'}t\"\n")
                }
            }
            val linkRes = shell.newJob().add(resolveCmd).to(ArrayList<String>(), null).exec()
            val targetMap = mutableMapOf<String, Pair<Boolean, String?>>()
            for (line in linkRes.out) {
                val p = line.split('\t', limit = 3)
                if (p.size >= 3) {
                    targetMap[p[0]] = (p[1] == "1") to p[2].ifEmpty { null }
                }
            }
            return entries.map { e ->
                val info = targetMap[e.path]
                if (info != null) {
                    e.copy(isDirectory = info.first || e.isDirectory, symlinkTarget = info.second)
                } else {
                    e
                }
            }
        }

        return entries
    }

    private fun modeToSymbolic(isDir: Boolean, isSymlink: Boolean, mode: Int): String = buildString(10) {
        append(
            when {
                isSymlink -> 'l'
                isDir -> 'd'
                else -> '-'
            },
        )
        append(permissionText(mode))
    }

    fun copyItems(sources: List<String>, destDir: String, useRoot: Boolean): Result<Unit> = runCatching {
        val cleanDest = normalizePath(destDir)
        if (useRoot) {
            val shell = getRootShell(globalMnt = true)
            for (src in sources) {
                val cmd = "cp -af ${src.shellQuote()} ${cleanDest.shellQuote()}"
                val res = shell.newJob().add(cmd).to(ArrayList<String>(), ArrayList<String>()).exec()
                check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "cp failed for $src" } }
            }
        } else {
            val destFolder = File(cleanDest)
            check(destFolder.isDirectory || destFolder.mkdirs()) { "Cannot create $cleanDest" }
            for (srcPath in sources) {
                val src = File(srcPath)
                val target = File(destFolder, src.name)
                if (src.isDirectory) {
                    check(src.copyRecursively(target, overwrite = true)) { "Failed to copy ${src.name}" }
                } else {
                    src.copyTo(target, overwrite = true)
                }
            }
        }
    }

    fun moveItems(sources: List<String>, destDir: String, useRoot: Boolean): Result<Unit> = runCatching {
        val cleanDest = normalizePath(destDir)
        if (useRoot) {
            val shell = getRootShell(globalMnt = true)
            for (src in sources) {
                val cmd = "mv -f ${src.shellQuote()} ${cleanDest.shellQuote()}"
                val res = shell.newJob().add(cmd).to(ArrayList<String>(), ArrayList<String>()).exec()
                check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "mv failed for $src" } }
            }
        } else {
            val destFolder = File(cleanDest)
            check(destFolder.isDirectory || destFolder.mkdirs()) { "Cannot create $cleanDest" }
            for (srcPath in sources) {
                val src = File(srcPath)
                val target = File(destFolder, src.name)
                if (!src.renameTo(target)) {
                    if (src.isDirectory) {
                        check(src.copyRecursively(target, overwrite = true)) { "Move failed for ${src.name}" }
                        src.deleteRecursively()
                    } else {
                        src.copyTo(target, overwrite = true)
                        src.delete()
                    }
                }
            }
        }
    }

    fun deleteItems(paths: List<String>, useRoot: Boolean): Result<Unit> = runCatching {
        if (useRoot) {
            val shell = getRootShell(globalMnt = true)
            for (p in paths) {
                val res = shell.newJob().add("rm -rf ${p.shellQuote()}").to(ArrayList<String>(), ArrayList<String>()).exec()
                check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "rm failed for $p" } }
            }
        } else {
            for (p in paths) {
                val f = File(p)
                val deleted = if (f.isDirectory) f.deleteRecursively() else f.delete()
                check(deleted || !f.exists()) { "Delete failed for $p" }
            }
        }
    }

    fun renameItem(oldPath: String, newName: String, useRoot: Boolean): Result<Unit> = runCatching {
        val cleanName = newName.trim()
        check(cleanName.isNotEmpty() && !cleanName.contains('/')) { "Invalid name" }
        val newPath = joinPath(parentOf(oldPath), cleanName)
        if (useRoot) {
            val shell = getRootShell(globalMnt = true)
            val res = shell.newJob().add("mv -f ${oldPath.shellQuote()} ${newPath.shellQuote()}")
                .to(ArrayList<String>(), ArrayList<String>()).exec()
            check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "rename failed" } }
        } else {
            val ok = File(oldPath).renameTo(File(newPath))
            check(ok) { "Rename failed" }
        }
    }

    fun createDirectory(parentDir: String, name: String, useRoot: Boolean): Result<Unit> = runCatching {
        val target = joinPath(parentDir, name.trim())
        if (useRoot) {
            val res = getRootShell(globalMnt = true).newJob().add("mkdir -p ${target.shellQuote()}")
                .to(ArrayList<String>(), ArrayList<String>()).exec()
            check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "mkdir failed" } }
        } else {
            check(File(target).mkdirs()) { "Cannot create directory $target" }
        }
    }

    fun createFile(parentDir: String, name: String, useRoot: Boolean): Result<Unit> = runCatching {
        val target = joinPath(parentDir, name.trim())
        if (useRoot) {
            val res = getRootShell(globalMnt = true).newJob().add("touch ${target.shellQuote()}")
                .to(ArrayList<String>(), ArrayList<String>()).exec()
            check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "touch failed" } }
        } else {
            val f = File(target)
            f.parentFile?.mkdirs()
            check(f.createNewFile() || f.exists()) { "Cannot create file $target" }
        }
    }

    fun createSymlink(parentDir: String, linkName: String, targetPath: String, useRoot: Boolean): Result<Unit> = runCatching {
        val linkFull = joinPath(parentDir, linkName.trim())
        val target = targetPath.trim()
        check(target.isNotEmpty()) { "Empty target" }
        if (useRoot) {
            val res = getRootShell(globalMnt = true).newJob()
                .add("ln -sf ${target.shellQuote()} ${linkFull.shellQuote()}")
                .to(ArrayList<String>(), ArrayList<String>()).exec()
            check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "ln -s failed" } }
        } else {
            Os.symlink(target, linkFull)
        }
    }

    fun applyPermissions(
        paths: List<String>,
        octalMode: String,
        owner: String,
        group: String,
        selinuxContext: String,
        recursive: Boolean,
        useRoot: Boolean,
    ): Result<Unit> = runCatching {
        val cleanOctal = octalMode.trim()
        require(cleanOctal.isEmpty() || parseMode(cleanOctal) != null)
        require(listOf(owner, group).all { it.isEmpty() || (it.toIntOrNull() ?: -1) >= 0 })
        require(!selinuxContext.trim().startsWith("-"))
        val recFlag = if (recursive) "-R " else ""
        if (useRoot) {
            val shell = getRootShell(globalMnt = true)
            for (p in paths) {
                val q = p.shellQuote()
                if (cleanOctal.isNotEmpty()) {
                    val r = shell.newJob().add("chmod $recFlag$cleanOctal $q")
                        .to(ArrayList<String>(), ArrayList<String>()).exec()
                    check(r.isSuccess) { r.err.joinToString("\n").ifBlank { "chmod failed" } }
                }
                if (owner.isNotBlank() || group.isNotBlank()) {
                    val spec = if (group.isNotBlank()) "${owner.trim()}:${group.trim()}" else owner.trim()
                    val r = shell.newJob().add("chown $recFlag${spec.shellQuote()} $q")
                        .to(ArrayList<String>(), ArrayList<String>()).exec()
                    check(r.isSuccess) { r.err.joinToString("\n").ifBlank { "chown failed" } }
                }
                if (selinuxContext.isNotBlank()) {
                    val r = shell.newJob().add("chcon $recFlag${selinuxContext.trim().shellQuote()} $q")
                        .to(ArrayList<String>(), ArrayList<String>()).exec()
                    check(r.isSuccess) { r.err.joinToString("\n").ifBlank { "chcon failed" } }
                }
            }
        } else {
            require(!recursive && owner.isEmpty() && group.isEmpty() && selinuxContext.isEmpty())
            val modeInt = cleanOctal.toInt(8)
            for (p in paths) {
                Os.chmod(p, modeInt)
            }
        }
    }

    fun remountMountPoint(path: String, writable: Boolean): Result<String> = runCatching {
        val shell = getRootShell(globalMnt = true)
        val dfOut = shell.newJob().add("df -P ${path.shellQuote()} 2>/dev/null | tail -n 1")
            .to(ArrayList<String>(), null).exec().out.firstOrNull().orEmpty().trim()
        val mountPoint = dfOut.split(Regex("\\s+")).lastOrNull()?.takeIf { it.startsWith("/") } ?: "/"
        val mode = if (writable) "rw" else "ro"
        val res = shell.newJob().add("mount -o $mode,remount ${mountPoint.shellQuote()}")
            .to(ArrayList<String>(), ArrayList<String>()).exec()
        if (!res.isSuccess) {
            val fallback = shell.newJob().add("mount -o remount,$mode ${mountPoint.shellQuote()}")
                .to(ArrayList<String>(), ArrayList<String>()).exec()
            check(fallback.isSuccess) { fallback.err.joinToString("\n").ifBlank { "remount failed" } }
        }
        mountPoint
    }

    fun getSelinuxContext(path: String, useRoot: Boolean): String {
        if (!useRoot) return ""
        val out = ShellUtils.fastCmd(getRootShell(globalMnt = true), "ls -Zd ${path.shellQuote()} 2>/dev/null")
        return out.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    }

    fun getDirectorySummary(path: String, useRoot: Boolean): String {
        return if (useRoot) {
            val out = ShellUtils.fastCmd(getRootShell(globalMnt = true), "du -sh ${path.shellQuote()} 2>/dev/null")
            out.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        } else {
            var total = 0L
            var count = 0
            File(path).walkTopDown().maxDepth(6).forEach {
                if (it.isFile) {
                    total += it.length()
                    count++
                }
            }
            "${formatFileSize(total)} ($count files)"
        }
    }

    data class StreamedTextResult(
        val text: String,
        val totalFileBytes: Long,
        val truncatedByCap: Boolean,
        val lastModified: Long,
    )

    fun getFileLastModified(path: String, useRoot: Boolean): Long = runCatching {
        if (useRoot) {
            val out = ShellUtils.fastCmd(getRootShell(globalMnt = true), "stat -c '%Y' ${path.shellQuote()} 2>/dev/null")
            (out.trim().toLongOrNull() ?: 0L) * 1000L
        } else {
            File(path).lastModified()
        }
    }.getOrDefault(0L)

    fun readFileStreamedText(
        path: String,
        useRoot: Boolean,
        charset: java.nio.charset.Charset,
        maxBytes: Long = 32L * 1024L * 1024L,
    ): Result<StreamedTextResult> = runCatching {
        val totalSize = getFileSize(path, useRoot)
        val mtime = getFileLastModified(path, useRoot)
        val cap = maxBytes.coerceIn(64L * 1024L, 64L * 1024L * 1024L)
        val truncated = totalSize > cap
        val initialBuf = minOf(totalSize.coerceAtLeast(1024L), cap, 512L * 1024L).toInt()
        val rawBytes = openInputStream(path, useRoot).buffered(64 * 1024).use { input ->
            val out = java.io.ByteArrayOutputStream(initialBuf)
            val buffer = ByteArray(64 * 1024)
            var readTotal = 0L
            while (readTotal < cap) {
                val allowed = minOf(buffer.size.toLong(), cap - readTotal).toInt()
                val read = input.read(buffer, 0, allowed)
                if (read <= 0) break
                out.write(buffer, 0, read)
                readTotal += read
            }
            out.toByteArray()
        }
        StreamedTextResult(
            text = String(rawBytes, charset),
            totalFileBytes = if (totalSize > 0L) totalSize else rawBytes.size.toLong(),
            truncatedByCap = truncated,
            lastModified = mtime,
        )
    }

    fun writeTextStream(
        path: String,
        useRoot: Boolean,
        charset: java.nio.charset.Charset,
        writerBlock: (java.io.Writer) -> Unit,
    ): Result<Unit> = runCatching {
        if (useRoot) {
            val temp = File.createTempFile("fm_save_", ".tmp", ksuApp.cacheDir)
            try {
                temp.outputStream().buffered(64 * 1024).use { out ->
                    java.io.BufferedWriter(java.io.OutputStreamWriter(out, charset), 64 * 1024).use { writer ->
                        writerBlock(writer)
                        writer.flush()
                    }
                }
                val shell = getRootShell(globalMnt = true)
                val qSrc = temp.absolutePath.shellQuote()
                val qDst = path.shellQuote()
                val cmd = """
                    if [ -e $qDst ]; then
                        __m=$(stat -c '%a' $qDst 2>/dev/null)
                        __o=$(stat -c '%u:%g' $qDst 2>/dev/null)
                        cat $qSrc > $qDst || cp -f $qSrc $qDst
                        [ -n "${'$'}__m" ] && chmod "${'$'}__m" $qDst 2>/dev/null
                        [ -n "${'$'}__o" ] && chown "${'$'}__o" $qDst 2>/dev/null
                    else
                        cp -f $qSrc $qDst
                    fi
                """.trimIndent()
                val res = shell.newJob().add(cmd).to(ArrayList<String>(), ArrayList<String>()).exec()
                check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "write failed" } }
            } finally {
                temp.delete()
            }
        } else {
            val target = File(path)
            target.parentFile?.mkdirs()
            FileOutputStream(target, false).buffered(64 * 1024).use { out ->
                java.io.BufferedWriter(java.io.OutputStreamWriter(out, charset), 64 * 1024).use { writer ->
                    writerBlock(writer)
                    writer.flush()
                }
            }
        }
    }

    fun readFileBytes(path: String, useRoot: Boolean, maxBytes: Int = 2 * 1024 * 1024): Result<ByteArray> = runCatching {
        openInputStream(path, useRoot).use { input ->
            val buffer = ByteArray(16 * 1024)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                val allowed = minOf(read, maxBytes - total)
                if (allowed > 0) {
                    out.write(buffer, 0, allowed)
                    total += allowed
                }
                if (total >= maxBytes) break
            }
            out.toByteArray()
        }
    }

    fun writeFileBytes(path: String, bytes: ByteArray, useRoot: Boolean): Result<Unit> = runCatching {
        if (useRoot) {
            val temp = File.createTempFile("fm_save_", ".tmp", ksuApp.cacheDir)
            try {
                temp.writeBytes(bytes)
                val shell = getRootShell(globalMnt = true)
                val qSrc = temp.absolutePath.shellQuote()
                val qDst = path.shellQuote()
                // Preserve existing file mode/owner/SELinux label when overwriting.
                val cmd = """
                    if [ -e $qDst ]; then
                        __m=$(stat -c '%a' $qDst 2>/dev/null)
                        __o=$(stat -c '%u:%g' $qDst 2>/dev/null)
                        cat $qSrc > $qDst || cp -f $qSrc $qDst
                        [ -n "${'$'}__m" ] && chmod "${'$'}__m" $qDst 2>/dev/null
                        [ -n "${'$'}__o" ] && chown "${'$'}__o" $qDst 2>/dev/null
                    else
                        cp -f $qSrc $qDst
                    fi
                """.trimIndent()
                val res = shell.newJob().add(cmd).to(ArrayList<String>(), ArrayList<String>()).exec()
                check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "write failed" } }
            } finally {
                temp.delete()
            }
        } else {
            val target = File(path)
            target.parentFile?.mkdirs()
            FileOutputStream(target, false).use { it.write(bytes) }
        }
    }

    fun getFileSize(path: String, useRoot: Boolean): Long = if (useRoot) {
        val out = ShellUtils.fastCmd(getRootShell(globalMnt = true), "stat -c '%s' ${path.shellQuote()} 2>/dev/null")
        out.trim().toLongOrNull() ?: SuFile(path).length()
    } else {
        File(path).length()
    }

    fun readHexChunk(path: String, offset: Long, length: Int, useRoot: Boolean): Result<ByteArray> = runCatching {
        if (!useRoot) {
            RandomAccessFile(path, "r").use { raf ->
                val remaining = (raf.length() - offset).coerceAtLeast(0L)
                val toRead = minOf(remaining, length.toLong()).toInt()
                if (toRead <= 0) return@runCatching ByteArray(0)
                val buf = ByteArray(toRead)
                raf.seek(offset)
                raf.readFully(buf)
                buf
            }
        } else {
            val shell = getRootShell(globalMnt = true)
            val cmd = "dd if=${path.shellQuote()} bs=1 skip=$offset count=$length 2>/dev/null | base64 -w 0"
            val out = shell.newJob().add(cmd).to(ArrayList<String>(), null).exec().out.joinToString("")
            if (out.isEmpty()) {
                // Fallback without -w 0 for older toybox/busybox.
                val alt = shell.newJob().add("dd if=${path.shellQuote()} bs=1 skip=$offset count=$length 2>/dev/null | base64")
                    .to(ArrayList<String>(), null).exec().out.joinToString("")
                Base64.decode(alt.replace("\\s".toRegex(), ""), Base64.DEFAULT)
            } else {
                Base64.decode(out.trim(), Base64.DEFAULT)
            }
        }
    }

    fun patchHexByte(path: String, offset: Long, value: Int, useRoot: Boolean): Result<Unit> = runCatching {
        val byteVal = value and 0xFF
        if (!useRoot) {
            RandomAccessFile(path, "rw").use { raf ->
                raf.seek(offset)
                raf.write(byteVal)
            }
        } else {
            val hex = String.format(Locale.ROOT, "%02x", byteVal)
            val cmd = "printf '\\x$hex' | dd of=${path.shellQuote()} bs=1 seek=$offset count=1 conv=notrunc 2>/dev/null"
            val res = getRootShell(globalMnt = true).newJob().add(cmd).to(ArrayList<String>(), ArrayList<String>()).exec()
            check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "patch failed" } }
        }
    }

    fun searchHexPattern(path: String, needle: ByteArray, startOffset: Long, useRoot: Boolean): Long? {
        if (needle.isEmpty()) return null
        val total = getFileSize(path, useRoot)
        if (startOffset >= total) return null
        val chunkSize = 64 * 1024
        val overlap = needle.size - 1
        var cursor = startOffset.coerceAtLeast(0L)
        while (cursor < total) {
            val buf = readHexChunk(path, cursor, chunkSize, useRoot).getOrNull() ?: return null
            if (buf.isEmpty()) break
            for (i in 0..(buf.size - needle.size)) {
                var match = true
                for (j in needle.indices) {
                    if (buf[i + j] != needle[j]) {
                        match = false
                        break
                    }
                }
                if (match) return cursor + i
            }
            if (buf.size < chunkSize) break
            cursor += (chunkSize - overlap).coerceAtLeast(1)
        }
        return null
    }

    data class FileHashes(val md5: String, val sha1: String, val sha256: String, val crc32: String)

    fun computeFileHashes(path: String, useRoot: Boolean): Result<FileHashes> = runCatching {
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        val sha256 = MessageDigest.getInstance("SHA-256")
        val crc = CRC32()
        val buf = ByteArray(64 * 1024)
        openInputStream(path, useRoot).use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md5.update(buf, 0, read)
                sha1.update(buf, 0, read)
                sha256.update(buf, 0, read)
                crc.update(buf, 0, read)
            }
        }
        FileHashes(
            md5 = md5.digest().toHex(),
            sha1 = sha1.digest().toHex(),
            sha256 = sha256.digest().toHex(),
            crc32 = String.format(Locale.ROOT, "%08x", crc.value),
        )
    }

    fun stageToCache(path: String, useRoot: Boolean, subDir: String = "fm_stage"): Result<File> = runCatching {
        val dir = File(ksuApp.cacheDir, subDir).apply { mkdirs() }
        val name = path.substringAfterLast('/').ifBlank { "file.bin" }
        val safeName = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val dest = File(dir, "${System.currentTimeMillis()}_$safeName")
        if (useRoot) {
            openInputStream(path, true).use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out) }
            }
        } else {
            File(path).copyTo(dest, overwrite = true)
        }
        dest
    }

    fun syncFileToDestination(localSource: File, destPath: String, useRoot: Boolean): Result<Unit> = runCatching {
        if (useRoot) {
            writeFileBytes(destPath, localSource.readBytes(), true).getOrThrow()
        } else {
            localSource.copyTo(File(destPath), overwrite = true)
        }
    }

    fun openInputStream(path: String, useRoot: Boolean): InputStream =
        if (useRoot) SuFileInputStream.open(SuFile(path)) else FileInputStream(File(path))

    fun searchFiles(
        rootDir: String,
        nameQuery: String,
        contentQuery: String,
        isRegex: Boolean,
        useRoot: Boolean,
        maxResults: Int = 300,
    ): List<SearchResultEntry> {
        val cleanRoot = normalizePath(rootDir)
        val trimmedName = nameQuery.trim()
        val trimmedContent = contentQuery.trim()
        if (trimmedName.isEmpty() && trimmedContent.isEmpty()) return emptyList()

        return if (useRoot) {
            val shell = getRootShell(globalMnt = true)
            val findFlag = if (isRegex) "-regextype posix-extended -iregex" else "-iname"
            val findPattern = if (trimmedName.isEmpty()) "*" else if (isRegex) ".*$trimmedName.*" else "*$trimmedName*"
            val cmd = if (trimmedContent.isNotEmpty()) {
                val grepFlags = if (isRegex) "-rniE" else "-rniF"
                "grep $grepFlags --max-count=1 ${trimmedContent.shellQuote()} ${cleanRoot.shellQuote()} 2>/dev/null | head -n $maxResults"
            } else {
                "find ${cleanRoot.shellQuote()} -maxdepth 6 $findFlag ${findPattern.shellQuote()} 2>/dev/null | head -n $maxResults"
            }
            val out = shell.newJob().add(cmd).to(ArrayList<String>(), null).exec().out
            out.mapNotNull { line ->
                if (trimmedContent.isNotEmpty()) {
                    val colon = line.indexOf(':')
                    if (colon <= 0) return@mapNotNull null
                    val fPath = line.substring(0, colon)
                    val name = fPath.substringAfterLast('/')
                    if (trimmedName.isNotEmpty()) {
                        val match = if (isRegex) {
                            runCatching { Regex(trimmedName, RegexOption.IGNORE_CASE).containsMatchIn(name) }.getOrDefault(false)
                        } else {
                            name.contains(trimmedName, ignoreCase = true)
                        }
                        if (!match) return@mapNotNull null
                    }
                    SearchResultEntry(
                        name = name,
                        path = fPath,
                        parentDir = parentOf(fPath),
                        isDirectory = false,
                        matchSnippet = line.substring(colon + 1).take(120).trim(),
                    )
                } else {
                    val fPath = line.trim()
                    if (fPath.isEmpty() || fPath == cleanRoot) return@mapNotNull null
                    SearchResultEntry(
                        name = fPath.substringAfterLast('/'),
                        path = fPath,
                        parentDir = parentOf(fPath),
                        isDirectory = SuFile(fPath).isDirectory,
                    )
                }
            }
        } else {
            val regex = if (isRegex && trimmedName.isNotEmpty()) {
                runCatching { Regex(trimmedName, RegexOption.IGNORE_CASE) }.getOrNull()
            } else {
                null
            }
            val results = mutableListOf<SearchResultEntry>()
            val start = File(cleanRoot)
            for (file in start.walkTopDown().maxDepth(6)) {
                if (results.size >= maxResults) break
                if (file.absolutePath == cleanRoot) continue
                val nameMatch = when {
                    trimmedName.isEmpty() -> true
                    regex != null -> regex.containsMatchIn(file.name)
                    else -> file.name.contains(trimmedName, ignoreCase = true)
                }
                if (!nameMatch) continue
                if (trimmedContent.isNotEmpty()) {
                    if (!file.isFile || file.length() > 4 * 1024 * 1024L) continue
                    val snippet = runCatching {
                        file.useLines { seq ->
                            seq.firstOrNull { line ->
                                if (isRegex) {
                                    runCatching { Regex(trimmedContent, RegexOption.IGNORE_CASE).containsMatchIn(line) }.getOrDefault(false)
                                } else {
                                    line.contains(trimmedContent, ignoreCase = true)
                                }
                            }
                        }
                    }.getOrNull() ?: continue
                    results += SearchResultEntry(
                        name = file.name,
                        path = file.absolutePath,
                        parentDir = file.parent ?: "/",
                        isDirectory = false,
                        matchSnippet = snippet.trim().take(120),
                    )
                } else {
                    results += SearchResultEntry(
                        name = file.name,
                        path = file.absolutePath,
                        parentDir = file.parent ?: "/",
                        isDirectory = file.isDirectory,
                    )
                }
            }
            results
        }
    }

    fun writeStream(destPath: String, useRoot: Boolean, block: (java.io.OutputStream) -> Unit) {
        if (useRoot) {
            val temp = File.createTempFile("fm_out_", ".tmp", ksuApp.cacheDir)
            try {
                FileOutputStream(temp).use(block)
                val shell = getRootShell(globalMnt = true)
                val res = shell.newJob().add("cp -f ${temp.absolutePath.shellQuote()} ${destPath.shellQuote()}")
                    .to(ArrayList<String>(), ArrayList<String>()).exec()
                check(res.isSuccess) { res.err.joinToString("\n").ifBlank { "copy failed" } }
            } finally {
                temp.delete()
            }
        } else {
            val target = File(destPath)
            target.parentFile?.mkdirs()
            FileOutputStream(target).use(block)
        }
    }

    fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
