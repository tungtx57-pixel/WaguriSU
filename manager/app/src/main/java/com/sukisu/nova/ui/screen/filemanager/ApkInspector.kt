package com.sukisu.nova.ui.screen.filemanager

import android.content.Context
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
import com.sukisu.nova.ui.util.getRootShell
import com.sukisu.nova.ui.util.shellQuote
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
    fun listInstalledApps(context: Context, includeSystem: Boolean = true): List<InstalledAppEntry> {
        val pm = context.packageManager
        val packages = runCatching { pm.getInstalledPackages(0) }.getOrDefault(emptyList())
        return packages.mapNotNull { pkgInfo ->
            val info = pkgInfo.applicationInfo ?: return@mapNotNull null
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSystem) return@mapNotNull null
            val apkPath = info.sourceDir ?: return@mapNotNull null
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
                dataDir1 = info.dataDir.orEmpty().ifBlank { "/data/user/0/$pkg" },
                dataDir2 = "/storage/emulated/0/Android/data/$pkg",
                obbDir = "/storage/emulated/0/Android/obb/$pkg",
                firstInstallTime = pkgInfo.firstInstallTime,
                lastUpdateTime = pkgInfo.lastUpdateTime,
                uid = info.uid,
            )
        }.sortedWith(compareBy<InstalledAppEntry> { it.isSystem }.thenBy { it.appName.lowercase(Locale.ROOT) })
    }

    private fun digestColonHex(bytes: ByteArray, algorithm: String): String {
        val d = MessageDigest.getInstance(algorithm).digest(bytes)
        return d.joinToString(":") { "%02X".format(it) }
    }
}
