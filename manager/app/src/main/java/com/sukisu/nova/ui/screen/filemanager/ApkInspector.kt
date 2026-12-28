package com.sukisu.nova.ui.screen.filemanager

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.sukisu.nova.data.model.InstalledPackage
import com.sukisu.nova.data.repository.SuperUserRepositoryImpl
import com.sukisu.nova.ui.util.getRootShell
import com.sukisu.nova.ui.util.rootAvailable
import com.sukisu.nova.ui.util.shellQuote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Locale
import java.util.zip.ZipFile

internal object ApkIconCache {
    private val cache = LruCache<String, ImageBitmap>(96)

    fun getAppIcon(context: Context, packageName: String): ImageBitmap? {
        val key = "pkg:$packageName"
        cache.get(key)?.let { return it }
        val drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
        return drawableToImageBitmap(drawable, 128)?.also { cache.put(key, it) }
    }

    fun getApkFileIcon(context: Context, apkPath: String): ImageBitmap? {
        val key = "apk:$apkPath"
        cache.get(key)?.let { return it }
        val pm = context.packageManager
        val pkgInfo = runCatching {
            pm.getPackageArchiveInfo(apkPath, 0)
        }.getOrNull() ?: return null
        val appInfo = pkgInfo.applicationInfo ?: return null
        appInfo.sourceDir = apkPath
        appInfo.publicSourceDir = apkPath
        val drawable = runCatching { appInfo.loadIcon(pm) }.getOrNull() ?: return null
        return drawableToImageBitmap(drawable, 112)?.also { cache.put(key, it) }
    }

    private fun drawableToImageBitmap(drawable: Drawable, maxPx: Int): ImageBitmap? = runCatching {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val bmp = drawable.bitmap
            if (bmp.width <= maxPx && bmp.height <= maxPx) {
                return@runCatching bmp.asImageBitmap()
            }
            return@runCatching Bitmap.createScaledBitmap(bmp, maxPx, maxPx, true).asImageBitmap()
        }
        val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxPx) ?: maxPx
        val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxPx) ?: maxPx
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    }.getOrNull()
}

internal object ApkInspector {

    @Suppress("DEPRECATION")
    fun inspectApk(context: Context, originalPath: String, stagedApk: File): Result<ApkInspectInfo> = runCatching {
        val pm = context.packageManager
        val flags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
        val pkgInfo = pm.getPackageArchiveInfo(stagedApk.absolutePath, flags)
            ?: error("Unable to parse APK package info")
        pkgInfo.applicationInfo?.apply {
            sourceDir = stagedApk.absolutePath
            publicSourceDir = stagedApk.absolutePath
        }
        val appName = pkgInfo.applicationInfo?.let {
            runCatching { pm.getApplicationLabel(it).toString() }.getOrNull()
        }.orEmpty().ifBlank { stagedApk.nameWithoutExtension }

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            pkgInfo.versionCode.toLong()
        }

        val abis = mutableSetOf<String>()
        var dexCount = 0
        runCatching {
            ZipFile(stagedApk).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val name = entries.nextElement().name
                    if (name.startsWith("classes") && name.endsWith(".dex") && !name.contains('/')) {
                        dexCount++
                    } else if (name.startsWith("lib/") && name.endsWith(".so")) {
                        val parts = name.split('/')
                        if (parts.size >= 3) abis += parts[1]
                    }
                }
            }
        }

        val sigBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo?.signingCertificateHistory
            }
            sigs?.firstOrNull()?.toByteArray()
        } else {
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }

        var certSubject = "Unsigned"
        var certSha256 = "—"
        var certSha1 = "—"
        var certMd5 = "—"
        if (sigBytes != null) {
            runCatching {
                val cf = CertificateFactory.getInstance("X.509")
                val cert = cf.generateCertificate(ByteArrayInputStream(sigBytes)) as? X509Certificate
                certSubject = cert?.subjectX500Principal?.name ?: "Unknown"
                certSha256 = digestColonHex(sigBytes, "SHA-256")
                certSha1 = digestColonHex(sigBytes, "SHA-1")
                certMd5 = digestColonHex(sigBytes, "MD5")
            }
        }

        ApkInspectInfo(
            filePath = originalPath,
            stagedPath = stagedApk.absolutePath,
            appName = appName,
            packageName = pkgInfo.packageName.orEmpty(),
            versionName = pkgInfo.versionName.orEmpty().ifBlank { "—" },
            versionCode = versionCode,
            minSdk = pkgInfo.applicationInfo?.minSdkVersion ?: 0,
            targetSdk = pkgInfo.applicationInfo?.targetSdkVersion ?: 0,
            fileSize = stagedApk.length(),
            abis = abis.sorted(),
            dexCount = dexCount,
            permissions = pkgInfo.requestedPermissions?.toList().orEmpty().sorted(),
            activityCount = pkgInfo.activities?.size ?: 0,
            serviceCount = pkgInfo.services?.size ?: 0,
            receiverCount = pkgInfo.receivers?.size ?: 0,
            providerCount = pkgInfo.providers?.size ?: 0,
            certSubject = certSubject,
            certSha256 = certSha256,
            certSha1 = certSha1,
            certMd5 = certMd5,
        )
    }

    fun installApkRoot(stagedApk: File): Pair<Boolean, String> {
        val shell = getRootShell(globalMnt = true)
        val tmpTarget = "/data/local/tmp/waguri_fm_install_${System.currentTimeMillis()}.apk"
        val cmd = """
            cp -f ${stagedApk.absolutePath.shellQuote()} ${tmpTarget.shellQuote()} &&
            chmod 644 ${tmpTarget.shellQuote()} &&
            pm install -r ${tmpTarget.shellQuote()}
            __rc=${'$'}?
            rm -f ${tmpTarget.shellQuote()}
            exit ${'$'}__rc
        """.trimIndent()
        val res = shell.newJob().add(cmd).to(ArrayList<String>(), ArrayList<String>()).exec()
        val msg = (res.out + res.err).joinToString(" ").trim()
        return res.isSuccess to msg.ifBlank { if (res.isSuccess) "Success" else "Failed (code ${res.code})" }
    }

    @Suppress("DEPRECATION")
    suspend fun listInstalledApps(
        context: Context,
        includeSystem: Boolean = true,
        forceRefresh: Boolean = false,
    ): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager

        // Tier 1: Root KsuService binder (bypasses Android 11+ package visibility without QUERY_ALL_PACKAGES)
        val rootPackages = runCatching {
            SuperUserRepositoryImpl().getAppList(force = forceRefresh).getOrNull()?.webUIPackages
        }.getOrNull()

        val entries = when {
            !rootPackages.isNullOrEmpty() -> {
                rootPackages
                    .groupBy { it.packageName }
                    .values
                    .mapNotNull { group -> group.firstOrNull { it.uid / 100000 == 0 } ?: group.firstOrNull() }
                    .mapNotNull { installed -> mapInstalledPackage(pm, installed) }
            }
            runCatching { rootAvailable() }.getOrDefault(false) -> {
                listInstalledAppsViaRootPm(pm).ifEmpty { listInstalledAppsViaPm(pm) }
            }
            else -> listInstalledAppsViaPm(pm)
        }

        entries
            .filter { includeSystem || !it.isSystem }
            .sortedWith(compareBy<InstalledAppEntry> { it.isSystem }.thenBy { it.appName.lowercase(Locale.ROOT) })
    }

    @Suppress("DEPRECATION")
    private fun mapInstalledPackage(pm: PackageManager, installed: InstalledPackage): InstalledAppEntry? {
        val pkgInfo = installed.packageInfo
        val app = installed.applicationInfo
        val apkPath = app.sourceDir ?: return null
        val pkg = installed.packageName
        val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val label = runCatching { installed.label }.getOrDefault(pkg).ifBlank { pkg }
        val baseSize = runCatching { File(apkPath).length() }.getOrDefault(0L)
        val splitSize = app.splitSourceDirs?.sumOf { path ->
            runCatching { File(path).length() }.getOrDefault(0L)
        } ?: 0L
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            pkgInfo.versionCode.toLong()
        }
        val userId = (app.uid / 100000).coerceAtLeast(0)
        return InstalledAppEntry(
            appName = label,
            packageName = pkg,
            apkPath = apkPath,
            apkSize = baseSize,
            isSystem = isSystem,
            versionName = pkgInfo.versionName.orEmpty(),
            versionCode = versionCode,
            splitSize = splitSize,
            targetSdk = app.targetSdkVersion,
            minSdk = app.minSdkVersion,
            dataDir1 = app.dataDir.orEmpty().ifBlank { "/data/user/$userId/$pkg" },
            dataDir2 = "/storage/emulated/$userId/Android/data/$pkg",
            obbDir = "/storage/emulated/$userId/Android/obb/$pkg",
            firstInstallTime = pkgInfo.firstInstallTime,
            lastUpdateTime = pkgInfo.lastUpdateTime,
            uid = app.uid,
            applicationInfo = app,
        )
    }

    @Suppress("DEPRECATION")
    private fun listInstalledAppsViaRootPm(pm: PackageManager): List<InstalledAppEntry> {
        val out = ArrayList<String>()
        val err = ArrayList<String>()
        val res = runCatching {
            getRootShell(globalMnt = true).newJob().add("pm list packages -f").to(out, err).exec()
        }.getOrNull() ?: return emptyList()
        if (!res.isSuccess || out.isEmpty()) return emptyList()

        val seen = HashSet<String>()
        val systemPrefixes = listOf("/system/", "/system_ext/", "/product/", "/vendor/", "/odm/", "/apex/")
        return out.mapNotNull { rawLine ->
            val line = rawLine.trim()
            if (!line.startsWith("package:")) return@mapNotNull null
            val body = line.removePrefix("package:")
            val sep = body.lastIndexOf('=')
            if (sep <= 0 || sep >= body.lastIndex) return@mapNotNull null
            val apkPath = body.substring(0, sep).trim()
            val pkg = body.substring(sep + 1).trim()
            if (apkPath.isEmpty() || pkg.isEmpty() || !seen.add(pkg)) return@mapNotNull null

            val isSysByPath = systemPrefixes.any { apkPath.startsWith(it) }
            val pkgInfo = runCatching { pm.getPackageArchiveInfo(apkPath, 0) }.getOrNull()
            val appInfo = pkgInfo?.applicationInfo?.apply {
                sourceDir = apkPath
                publicSourceDir = apkPath
            }
            val isSystem = isSysByPath || (appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
            val label = appInfo?.let {
                runCatching { pm.getApplicationLabel(it).toString() }.getOrNull()
            }.orEmpty().ifBlank { pkg }
            val baseSize = runCatching { File(apkPath).length() }.getOrDefault(0L)
            val splitSize = appInfo?.splitSourceDirs?.sumOf { path ->
                runCatching { File(path).length() }.getOrDefault(0L)
            } ?: 0L
            val versionCode = if (pkgInfo != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode else pkgInfo.versionCode.toLong()
            } else {
                0L
            }
            InstalledAppEntry(
                appName = label,
                packageName = pkg,
                apkPath = apkPath,
                apkSize = baseSize,
                isSystem = isSystem,
                versionName = pkgInfo?.versionName.orEmpty(),
                versionCode = versionCode,
                splitSize = splitSize,
                targetSdk = appInfo?.targetSdkVersion ?: 0,
                minSdk = appInfo?.minSdkVersion ?: 0,
                dataDir1 = appInfo?.dataDir.orEmpty().ifBlank { "/data/user/0/$pkg" },
                dataDir2 = "/storage/emulated/0/Android/data/$pkg",
                obbDir = "/storage/emulated/0/Android/obb/$pkg",
                firstInstallTime = pkgInfo?.firstInstallTime ?: 0L,
                lastUpdateTime = pkgInfo?.lastUpdateTime ?: 0L,
                uid = appInfo?.uid ?: 0,
                applicationInfo = appInfo,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun listInstalledAppsViaPm(pm: PackageManager): List<InstalledAppEntry> {
        val packages = runCatching { pm.getInstalledPackages(0) }.getOrDefault(emptyList())
        return packages.mapNotNull { pkgInfo ->
            val info = pkgInfo.applicationInfo ?: return@mapNotNull null
            val apkPath = info.sourceDir ?: return@mapNotNull null
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
            val baseSize = runCatching { File(apkPath).length() }.getOrDefault(0L)
            val splitSize = info.splitSourceDirs?.sumOf { path ->
                runCatching { File(path).length() }.getOrDefault(0L)
            } ?: 0L
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                pkgInfo.versionCode.toLong()
            }
            val pkg = info.packageName
            val userId = (info.uid / 100000).coerceAtLeast(0)
            InstalledAppEntry(
                appName = label,
                packageName = pkg,
                apkPath = apkPath,
                apkSize = baseSize,
                isSystem = isSystem,
                versionName = pkgInfo.versionName.orEmpty(),
                versionCode = versionCode,
                splitSize = splitSize,
                targetSdk = info.targetSdkVersion,
                minSdk = info.minSdkVersion,
                dataDir1 = info.dataDir.orEmpty().ifBlank { "/data/user/$userId/$pkg" },
                dataDir2 = "/storage/emulated/$userId/Android/data/$pkg",
                obbDir = "/storage/emulated/$userId/Android/obb/$pkg",
                firstInstallTime = pkgInfo.firstInstallTime,
                lastUpdateTime = pkgInfo.lastUpdateTime,
                uid = info.uid,
                applicationInfo = info,
            )
        }
    }

    fun launchApp(context: Context, packageName: String) {
        val launched = runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (!launched && runCatching { rootAvailable() }.getOrDefault(false)) {
            runCatching {
                getRootShell(globalMnt = true).newJob()
                    .add("monkey -p ${packageName.shellQuote()} -c android.intent.category.LAUNCHER 1")
                    .exec()
            }
        }
    }

    private fun digestColonHex(bytes: ByteArray, algorithm: String): String {
        val d = MessageDigest.getInstance(algorithm).digest(bytes)
        return d.joinToString(":") { "%02X".format(it) }
    }
}
