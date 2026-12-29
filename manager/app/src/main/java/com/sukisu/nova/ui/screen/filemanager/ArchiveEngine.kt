package com.sukisu.nova.ui.screen.filemanager

import com.sukisu.nova.ksuApp
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

internal object ArchiveEngine {

    private val ZIP_EXTENSIONS = setOf("zip", "apk", "jar", "aar", "xapk", "apks")
    private val TAR_SUFFIXES = listOf(".tar.gz", ".tgz", ".tar.xz", ".txz", ".tar.bz2", ".tbz2", ".tar")

    fun isZipLike(name: String): Boolean =
        name.lowercase(Locale.ROOT).substringAfterLast('.', "") in ZIP_EXTENSIONS

    fun isTarLike(name: String): Boolean {
        val lower = name.lowercase(Locale.ROOT)
        return TAR_SUFFIXES.any { lower.endsWith(it) }
    }

    fun isSupportedArchive(name: String): Boolean = isZipLike(name) || isTarLike(name)

    fun isKsuModuleZip(file: File): Boolean = runCatching {
        if (!isZipLike(file.name)) return@runCatching false
        ZipFile(file).use { zip ->
            zip.getEntry("module.prop") != null
        }
    }.getOrDefault(false)

    private fun openTarStream(file: File): TarArchiveInputStream {
        val lower = file.name.lowercase(Locale.ROOT)
        val raw = BufferedInputStream(FileInputStream(file))
        val wrapped: InputStream = when {
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> GzipCompressorInputStream(raw)
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> XZCompressorInputStream(raw)
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") -> BZip2CompressorInputStream(raw)
            else -> raw
        }
        return TarArchiveInputStream(wrapped)
    }

    fun listArchiveEntries(archiveFile: File, innerDir: String): Result<List<FileEntry>> = runCatching {
        val normalizedDir = innerDir.trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val dirs = linkedMapOf<String, FileEntry>()
        val files = mutableListOf<FileEntry>()

        fun processEntry(rawName: String, isDir: Boolean, size: Long, compressed: Long, mtime: Long) {
            val clean = rawName.trimStart('/').replace('\\', '/')
            if (clean.isEmpty() || !clean.startsWith(normalizedDir)) return
            val remainder = clean.removePrefix(normalizedDir)
            if (remainder.isEmpty()) return
            val slash = remainder.indexOf('/')
            if (slash >= 0) {
                val folderName = remainder.substring(0, slash)
                val folderPath = "$normalizedDir$folderName"
                if (folderPath !in dirs) {
                    dirs[folderPath] = FileEntry(
                        name = folderName,
                        path = "${archiveFile.absolutePath}::$folderPath",
                        isDirectory = true,
                        lastModified = mtime,
                        permissions = "drwxr-xr-x",
                        octalMode = "0755",
                        isArchiveEntry = true,
                        archiveEntryPath = folderPath,
                    )
                }
            } else if (isDir) {
                val folderPath = "$normalizedDir$remainder"
                if (folderPath !in dirs) {
                    dirs[folderPath] = FileEntry(
                        name = remainder,
                        path = "${archiveFile.absolutePath}::$folderPath",
                        isDirectory = true,
                        lastModified = mtime,
                        permissions = "drwxr-xr-x",
                        octalMode = "0755",
                        isArchiveEntry = true,
                        archiveEntryPath = folderPath,
                    )
                }
            } else {
                val fullEntry = "$normalizedDir$remainder"
                files += FileEntry(
                    name = remainder,
                    path = "${archiveFile.absolutePath}::$fullEntry",
                    isDirectory = false,
                    size = size.coerceAtLeast(0L),
                    compressedSize = compressed.coerceAtLeast(0L),
                    lastModified = mtime,
                    permissions = "-rw-r--r--",
                    octalMode = "0644",
                    isArchiveEntry = true,
                    archiveEntryPath = fullEntry,
                )
            }
        }

        if (isZipLike(archiveFile.name)) {
            ZipFile(archiveFile).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    processEntry(e.name, e.isDirectory, e.size, e.compressedSize, e.time.coerceAtLeast(0L))
                }
            }
        } else {
            openTarStream(archiveFile).use { tar ->
                while (true) {
                    val e = tar.nextEntry ?: break
                    processEntry(e.name, e.isDirectory, e.size, e.size, e.modTime?.time ?: 0L)
                }
            }
        }

        dirs.values.toList() + files
    }

    fun readArchiveEntryBytes(archiveFile: File, entryPath: String, maxBytes: Int = 2 * 1024 * 1024): Result<ByteArray> = runCatching {
        val target = entryPath.trimStart('/')
        if (isZipLike(archiveFile.name)) {
            ZipFile(archiveFile).use { zip ->
                val entry = zip.getEntry(target) ?: error("Entry not found: $target")
                zip.getInputStream(entry).use { readLimited(it, maxBytes) }
            }
        } else {
            openTarStream(archiveFile).use { tar ->
                while (true) {
                    val e = tar.nextEntry ?: break
                    if (e.name.trimStart('/') == target && !e.isDirectory) {
                        return@runCatching readLimited(tar, maxBytes)
                    }
                }
                error("Entry not found: $target")
            }
        }
    }

    private fun readLimited(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (total < maxBytes) {
            val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    fun extractEntryToFile(archiveFile: File, entryPath: String, destFile: File): Result<File> = runCatching {
        val target = entryPath.trimStart('/')
        destFile.parentFile?.mkdirs()
        if (isZipLike(archiveFile.name)) {
            ZipFile(archiveFile).use { zip ->
                val entry = zip.getEntry(target) ?: error("Entry not found: $target")
                zip.getInputStream(entry).use { input ->
                    FileOutputStream(destFile).use { out -> input.copyTo(out, bufferSize = 64 * 1024) }
                }
            }
        } else {
            openTarStream(archiveFile).use { tar ->
                var found = false
                while (true) {
                    val e = tar.nextEntry ?: break
                    if (e.name.trimStart('/') == target && !e.isDirectory) {
                        FileOutputStream(destFile).use { out -> tar.copyTo(out, bufferSize = 64 * 1024) }
                        found = true
                        break
                    }
                }
                check(found) { "Entry not found: $target" }
            }
        }
        destFile
    }

    fun extractArchive(
        archiveFile: File,
        selectedEntryPaths: List<String>?,
        destDir: String,
        useRoot: Boolean,
    ): Result<Unit> = runCatching {
        val stagingRoot = if (useRoot) {
            File(ksuApp.cacheDir, "fm_extract_${System.currentTimeMillis()}").apply { mkdirs() }
        } else {
            File(destDir).apply { mkdirs() }
        }
        val rootCanonical = stagingRoot.canonicalPath
        val prefixes = selectedEntryPaths?.map { it.trim('/') }?.filter { it.isNotEmpty() }

        fun shouldExtract(entryName: String): Boolean {
            if (prefixes.isNullOrEmpty()) return true
            val clean = entryName.trim('/')
            return prefixes.any { p -> clean == p || clean.startsWith("$p/") }
        }

        fun safeTarget(rawName: String): File {
            val out = File(stagingRoot, rawName.trimStart('/'))
            val canon = out.canonicalPath
            check(canon == rootCanonical || canon.startsWith("$rootCanonical${File.separator}")) {
                "Blocked unsafe archive path: $rawName"
            }
            return out
        }

        try {
            if (isZipLike(archiveFile.name)) {
                ZipFile(archiveFile).use { zip ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val e = entries.nextElement()
                        if (!shouldExtract(e.name)) continue
                        val target = safeTarget(e.name)
                        if (e.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            zip.getInputStream(e).use { input ->
                                FileOutputStream(target).use { out -> input.copyTo(out) }
                            }
                        }
                    }
                }
            } else {
                openTarStream(archiveFile).use { tar ->
                    while (true) {
                        val e = tar.nextEntry ?: break
                        if (!shouldExtract(e.name)) continue
                        val target = safeTarget(e.name)
                        if (e.isDirectory) {
                            target.mkdirs()
                        } else {
                            target.parentFile?.mkdirs()
                            FileOutputStream(target).use { out -> tar.copyTo(out) }
                        }
                    }
                }
            }

            if (useRoot) {
                val items = stagingRoot.listFiles()?.map { it.absolutePath }.orEmpty()
                if (items.isNotEmpty()) {
                    FileSystemEngine.copyItems(items, destDir, true).getOrThrow()
                }
            }
        } finally {
            if (useRoot) stagingRoot.deleteRecursively()
        }
    }

    fun compressItems(
        sourcePaths: List<String>,
        outputArchivePath: String,
        format: CompressFormat,
        useRoot: Boolean,
    ): Result<Unit> = runCatching {
        val tempSources = mutableListOf<File>()
        val resolvedSources = mutableListOf<Pair<String, File>>()
        try {
            for (srcPath in sourcePaths) {
                if (useRoot) {
                    val staged = FileSystemEngine.stageToCache(srcPath, true, "fm_zip_src").getOrThrow()
                    tempSources += staged
                    val originalName = srcPath.substringAfterLast('/')
                    resolvedSources += originalName to staged
                } else {
                    val f = File(srcPath)
                    resolvedSources += f.name to f
                }
            }

            FileSystemEngine.writeStream(outputArchivePath, useRoot) { outStream ->
                when (format) {
                    CompressFormat.ZIP -> ZipOutputStream(outStream).use { zos ->
                        for ((baseName, file) in resolvedSources) {
                            writeToZip(zos, baseName, file)
                        }
                    }
                    CompressFormat.TAR -> TarArchiveOutputStream(outStream).use { tos ->
                        tos.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                        for ((baseName, file) in resolvedSources) {
                            writeToTar(tos, baseName, file)
                        }
                    }
                    CompressFormat.TAR_GZ -> GzipCompressorOutputStream(outStream).use { gz ->
                        TarArchiveOutputStream(gz).use { tos ->
                            tos.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                            for ((baseName, file) in resolvedSources) {
                                writeToTar(tos, baseName, file)
                            }
                        }
                    }
                }
            }
        } finally {
            tempSources.forEach { it.delete() }
        }
    }

    private fun writeToZip(zos: ZipOutputStream, entryName: String, file: File) {
        if (file.isDirectory) {
            val dirEntry = entryName.trimEnd('/') + "/"
            zos.putNextEntry(ZipEntry(dirEntry))
            zos.closeEntry()
            file.listFiles()?.forEach { child ->
                writeToZip(zos, "$dirEntry${child.name}", child)
            }
        } else if (file.isFile) {
            zos.putNextEntry(ZipEntry(entryName))
            FileInputStream(file).use { it.copyTo(zos) }
            zos.closeEntry()
        }
    }

    private fun writeToTar(tos: TarArchiveOutputStream, entryName: String, file: File) {
        if (file.isDirectory) {
            val dirEntry = entryName.trimEnd('/') + "/"
            val e = TarArchiveEntry(dirEntry)
            tos.putArchiveEntry(e)
            tos.closeArchiveEntry()
            file.listFiles()?.forEach { child ->
                writeToTar(tos, "$dirEntry${child.name}", child)
            }
        } else if (file.isFile) {
            val e = TarArchiveEntry(file, entryName)
            tos.putArchiveEntry(e)
            FileInputStream(file).use { it.copyTo(tos) }
            tos.closeArchiveEntry()
        }
    }

    fun updateEntryInZip(archiveFile: File, entryPath: String, newBytes: ByteArray): Result<Unit> = runCatching {
        val targetName = entryPath.trimStart('/')
        val temp = File.createTempFile("fm_zip_upd_", ".zip", ksuApp.cacheDir)
        try {
            var replaced = false
            ZipFile(archiveFile).use { zip ->
                ZipOutputStream(FileOutputStream(temp)).use { zos ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val e = entries.nextElement()
                        if (e.name.trimStart('/') == targetName) {
                            val newEntry = ZipEntry(targetName)
                            zos.putNextEntry(newEntry)
                            zos.write(newBytes)
                            zos.closeEntry()
                            replaced = true
                        } else {
                            zos.putNextEntry(ZipEntry(e.name))
                            if (!e.isDirectory) {
                                zip.getInputStream(e).use { it.copyTo(zos) }
                            }
                            zos.closeEntry()
                        }
                    }
                    if (!replaced) {
                        zos.putNextEntry(ZipEntry(targetName))
                        zos.write(newBytes)
                        zos.closeEntry()
                    }
                }
            }
            temp.copyTo(archiveFile, overwrite = true)
        } finally {
            temp.delete()
        }
    }

    fun deleteEntriesFromZip(archiveFile: File, entryPaths: Set<String>): Result<Unit> = runCatching {
        val cleanTargets = entryPaths.map { it.trim('/') }.toSet()
        val temp = File.createTempFile("fm_zip_del_", ".zip", ksuApp.cacheDir)
        try {
            ZipFile(archiveFile).use { zip ->
                ZipOutputStream(FileOutputStream(temp)).use { zos ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val e = entries.nextElement()
                        val clean = e.name.trim('/')
                        val skip = cleanTargets.any { t -> clean == t || clean.startsWith("$t/") }
                        if (skip) continue
                        zos.putNextEntry(ZipEntry(e.name))
                        if (!e.isDirectory) {
                            zip.getInputStream(e).use { it.copyTo(zos) }
                        }
                        zos.closeEntry()
                    }
                }
            }
            temp.copyTo(archiveFile, overwrite = true)
        } finally {
            temp.delete()
        }
    }

    fun addFilesToZip(archiveFile: File, sourcePaths: List<String>, targetInnerDir: String, useRoot: Boolean): Result<Unit> = runCatching {
        val prefix = targetInnerDir.trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val stagedPairs = mutableListOf<Pair<String, File>>()
        val tempCleanup = mutableListOf<File>()
        val tempZip = File.createTempFile("fm_zip_add_", ".zip", ksuApp.cacheDir)
        try {
            for (src in sourcePaths) {
                val f = if (useRoot) {
                    FileSystemEngine.stageToCache(src, true, "fm_zip_add").getOrThrow().also { tempCleanup += it }
                } else {
                    File(src)
                }
                val name = src.substringAfterLast('/')
                stagedPairs += "$prefix$name" to f
            }
            val overwriteNames = stagedPairs.map { it.first.trim('/') }.toSet()

            ZipFile(archiveFile).use { zip ->
                ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val e = entries.nextElement()
                        val clean = e.name.trim('/')
                        if (overwriteNames.any { clean == it || clean.startsWith("$it/") }) continue
                        zos.putNextEntry(ZipEntry(e.name))
                        if (!e.isDirectory) {
                            zip.getInputStream(e).use { it.copyTo(zos) }
                        }
                        zos.closeEntry()
                    }
                    for ((entryName, file) in stagedPairs) {
                        writeToZip(zos, entryName, file)
                    }
                }
            }
            tempZip.copyTo(archiveFile, overwrite = true)
        } finally {
            tempZip.delete()
            tempCleanup.forEach { it.delete() }
        }
    }
}
