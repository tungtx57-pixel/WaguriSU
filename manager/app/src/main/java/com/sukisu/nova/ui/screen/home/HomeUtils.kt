package com.sukisu.nova.ui.screen.home

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.core.content.pm.PackageInfoCompat
import com.sukisu.nova.Natives
import com.sukisu.nova.Natives.isManager
import com.sukisu.nova.ui.util.ZygiskImplementationInfo
import com.sukisu.nova.ui.util.getSuSFSStatus
import com.sukisu.nova.ui.util.getSuSFSVersion
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray

data class ManagerVersion(
    val versionName: String,
    val versionCode: Long
)

data class SystemInfo(
    val kernelVersion: String,
    val managerVersion: String,
    val deviceModel: String,
    val kernelFullVersion: String?,
    val fingerprint: String,
    val selinuxStatus: String,
    val seccompStatus: Int,
    val zygiskImplementation: String? = null,
)

@Immutable
data class HardwareBentoInfo(
    val storageUsedBytes: Long = 0L,
    val storageTotalBytes: Long = 0L,
    val ramUsedBytes: Long = 0L,
    val ramTotalBytes: Long = 0L,
    val socName: String = "",
    val cpuCores: Int = 0,
    val primaryAbi: String = "",
    val androidVersion: String = "",
)

fun readHardwareBentoInfo(context: Context): HardwareBentoInfo {
    val (storageUsed, storageTotal) = runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val avail = stat.availableBytes
        (total - avail).coerceAtLeast(0L) to total
    }.getOrDefault(0L to 0L)

    val (ramUsed, ramTotal) = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val total = info.totalMem
        (total - info.availMem).coerceAtLeast(0L) to total
    }.getOrDefault(0L to 0L)

    val soc = runCatching {
        val model = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
        } else null
        model
            ?: Build.HARDWARE.takeIf { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            ?: Build.BOARD.takeIf { it.isNotBlank() }
            ?: "Unknown"
    }.getOrDefault("Unknown")

    val cores = runCatching { Runtime.getRuntime().availableProcessors() }.getOrDefault(0)
    val abi = runCatching { Build.SUPPORTED_ABIS.firstOrNull().orEmpty() }.getOrDefault("")
    val androidVersion = runCatching { Build.VERSION.RELEASE.orEmpty() }.getOrDefault("")

    return HardwareBentoInfo(
        storageUsedBytes = storageUsed,
        storageTotalBytes = storageTotal,
        ramUsedBytes = ramUsed,
        ramTotalBytes = ramTotal,
        socName = soc,
        cpuCores = cores,
        primaryAbi = abi,
        androidVersion = androidVersion,
    )
}

fun formatZygiskImplementation(
    info: ZygiskImplementationInfo,
    notInstalledText: String,
    disabledText: String,
    rebootRequiredText: String,
): String {
    val label = listOf(info.name, info.version)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    return when {
        info.state == "running" -> label.ifBlank { notInstalledText }
        label.isBlank() -> notInstalledText
        info.state == "reboot" -> "$label ($rebootRequiredText)"
        info.state == "disabled" -> "$label ($disabledText)"
        else -> notInstalledText
    }
}

fun getHomeModuleCount(modulesJson: String): Int =
    runCatching { Json.parseToJsonElement(modulesJson).jsonArray.size }.getOrDefault(0)


fun getManagerVersion(context: Context): ManagerVersion {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)!!
    val versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
    return ManagerVersion(
        versionName = packageInfo.versionName!!,
        versionCode = versionCode
    )
}

enum class SusfsStatus {
    Idle, Supported, Unsupported, Error
}

data class SusfsInfoState(
    val status: SusfsStatus = SusfsStatus.Idle,
    val detail: String = "",
)

@Composable
fun rememberSusfsInfo(
    manualHookLabel: String,
    inlineHookLabel: String,
): SusfsInfoState {
    return remember(manualHookLabel, inlineHookLabel) {
        runCatching {
            val supported = getSuSFSStatus().equals("true", ignoreCase = true)
            if (supported) {
                val version = getSuSFSVersion().trim()
                val hookLabel = when (val type = Natives.getHookType()) {
                    "Manual" -> manualHookLabel
                    "Inline" -> inlineHookLabel
                    else -> type
                }.takeIf { it.isNotBlank() }?.let { "($it)" }.orEmpty()
                SusfsInfoState(
                    status = SusfsStatus.Supported,
                    detail = listOf(version, hookLabel)
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                )
            } else {
                SusfsInfoState(
                    status = SusfsStatus.Unsupported,
                    detail = ""
                )
            }
        }.getOrElse {
            SusfsInfoState(status = SusfsStatus.Error)
        }
    }
}

@Composable
fun rememberHookTypeLabel(
    manualHookText: String,
    inlineHookText: String,
    tracepointHookText: String,
    unknownHookText: String,
): String? {
    return remember(manualHookText, inlineHookText, tracepointHookText, unknownHookText) {
        if (!isManager) return@remember null
        val rawType = runCatching { Natives.getHookType() }.getOrNull() ?: return@remember null
        when (rawType) {
            "Manual" -> manualHookText
            "Tracepoint" -> tracepointHookText
            else -> rawType.ifBlank { unknownHookText }
        }
    }
}
