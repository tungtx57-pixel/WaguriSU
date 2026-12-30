package com.sukisu.nova.data.dirtywrap

import android.content.Context
import android.os.Build
import android.system.Os
import android.system.OsConstants
import com.sukisu.nova.R
import com.sukisu.nova.data.shizuku.ShizukuExploitRunner
import com.sukisu.nova.data.shizuku.ShizukuStatus
import com.sukisu.nova.parseKernelVersion
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DirtyWrapUiState(
    val kernelRelease: String = "",
    val deviceModel: String = "",
    val chain: String? = null,
    val supportNote: String? = null,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.NOT_RUNNING,
    val running: Boolean = false,
    val logs: List<String> = emptyList(),
    val exitCode: Int? = null,
    val finished: Boolean = false,
    val success: Boolean = false,
)

/**
 * Drives the DirtyWrap (CVE-2026-145930) temporary-root chain built from
 * HoneyWhiteCloud/DirtyWrap-Android (GPL-2.0). The binary runs as the shell
 * user through Shizuku's user service and accepts `--package-name` (manager
 * applicationId) and `--ksud` (manager's libksud.so) so ksud late-load targets
 * this manager package.
 */
class DirtyWrapRepository(
    private val context: Context,
    private val shizukuRunner: ShizukuExploitRunner,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(DirtyWrapUiState())
    val state: StateFlow<DirtyWrapUiState> = _state.asStateFlow()

    init {
        shizukuRunner.init()
        scope.launch {
            shizukuRunner.status.collect { status ->
                _state.update { it.copy(shizukuStatus = status) }
            }
        }
    }

    fun refresh() {
        shizukuRunner.refreshStatus()
        val release = kernelRelease()
        val model = deviceModel()
        val kmi = resolveKmi(release)
        val nativeDir = context.applicationInfo.nativeLibraryDir
        val runnerPresent = File(nativeDir, "libdirtywrap.so").isFile &&
            File(nativeDir, "libksud.so").isFile
        val pageSize = runCatching { Os.sysconf(OsConstants._SC_PAGESIZE) }.getOrDefault(-1L)
        val supportNote = when {
            !isArm64() -> context.getString(R.string.dirtywrap_unsupported_kernel)
            kmi == null || kmi !in SUPPORTED_KMI || isFixedKernel(release) ->
                context.getString(R.string.dirtywrap_unsupported_kernel)
            pageSize != 4096L -> context.getString(R.string.dirtywrap_unsupported_kernel)
            !runnerPresent -> context.getString(R.string.dirtywrap_runner_missing)
            else -> null
        }
        _state.update { current ->
            current.copy(
                kernelRelease = release,
                deviceModel = model,
                chain = if (supportNote == null) "DirtyWrap · $kmi" else null,
                supportNote = supportNote,
            )
        }
    }

    fun requestShizukuPermission() {
        shizukuRunner.init()
        shizukuRunner.requestPermission(300)
        shizukuRunner.refreshStatus()
    }

    fun clearLog() {
        _state.update { it.copy(logs = emptyList(), exitCode = null, finished = false, success = false) }
    }

    fun run() {
        shizukuRunner.refreshStatus()
        val snapshot = _state.value
        if (snapshot.chain == null) return
        if (snapshot.running || shizukuRunner.status.value != ShizukuStatus.READY) return
        _state.update {
            it.copy(running = true, logs = emptyList(), exitCode = null, finished = false, success = false)
        }
        scope.launch {
            val nativeDir = context.applicationInfo.nativeLibraryDir
            val cmd = arrayOf(
                File(nativeDir, "libdirtywrap.so").absolutePath,
                "auto",
                "--package-name", context.packageName,
                "--ksud", File(nativeDir, "libksud.so").absolutePath,
            )
            val env = arrayOf(
                "PATH=/system/bin:/system/xbin:/data/adb/ksu/bin",
                "HOME=/",
                "TMPDIR=/data/local/tmp/dwroot",
            )

            val delivered = java.util.concurrent.atomic.AtomicInteger(0)
            val result = runCatching {
                shizukuRunner.runProcess(cmd, env, nativeDir) { line ->
                    delivered.incrementAndGet()
                    appendLog(line)
                }
            }.getOrElse { throwable ->
                appendLog("<error> " + (throwable.message ?: throwable.javaClass.simpleName))
                ShizukuExploitRunner.ExploitResult(exitCode = -1, logs = emptyList())
            }
            // Lines produced before the callback existed (bind failure, early binder
            // exception) never reached appendLog; replay whatever the callback did not see.
            result.logs.drop(delivered.get()).forEach { appendLog(it) }
            val success = result.exitCode == 0 && result.logs.any { it.contains("DONE") }
            val tail = if (success) {
                context.getString(R.string.dirtywrap_success)
            } else {
                context.getString(R.string.dirtywrap_failed, result.exitCode)
            }
            appendLog(tail)
            _state.update {
                it.copy(
                    running = false,
                    finished = true,
                    exitCode = result.exitCode,
                    success = success,
                )
            }
        }
    }

    private fun appendLog(line: String) {
        _state.update { current -> current.copy(logs = (current.logs + line).takeLast(600)) }
    }

    private fun kernelRelease(): String = runCatching { Os.uname().release }.getOrDefault("")

    private fun deviceModel(): String =
        listOf(Build.MANUFACTURER, Build.MODEL)
            .filter { it.isNotBlank() }
            .joinToString(" ")

    private fun isArm64(): Boolean = Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a"

    private fun resolveKmi(release: String): String? {
        val andr = Regex("android(\\d+)").find(release)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        val v = parseKernelVersion(release)
        if (v.major < 0) return null
        return "android$andr-${v.major}.${v.patchLevel}"
    }

    private fun isFixedKernel(release: String): Boolean {
        val v = parseKernelVersion(release)
        if (v.major < 0) return false
        return (v.major == 6 && v.patchLevel == 1 && v.subLevel >= 195) ||
            (v.major == 6 && v.patchLevel == 6 && v.subLevel >= 165) ||
            (v.major == 6 && v.patchLevel == 12 && v.subLevel >= 122) ||
            (v.major == 6 && v.patchLevel == 18 && v.subLevel >= 68) ||
            v.major > 6
    }

    private companion object {
        val SUPPORTED_KMI = setOf(
            "android12-5.10",
            "android13-5.10",
            "android13-5.15",
            "android13-6.1",
            "android14-5.15",
            "android14-6.1",
            "android15-6.6",
            "android16-6.12",
            "android17-6.18",
        )
    }
}
