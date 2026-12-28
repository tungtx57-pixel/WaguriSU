package com.sukisu.nova.ui.screen.filemanager

import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import com.sukisu.nova.Natives
import com.sukisu.nova.ksuApp
import com.sukisu.nova.ui.util.getKsuDaemonPath
import com.sukisu.nova.ui.util.getRootShell
import com.sukisu.nova.ui.util.rootAvailable
import com.sukisu.nova.ui.util.shellQuote
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

internal object ScriptExecutionEngine {

    const val PID_MARKER = "__WAGURI_PID__:"
    const val READY_MARKER = "\u001B]1337;WaguriReady\u0007"
    val READY_MARKER_BYTES: ByteArray = READY_MARKER.toByteArray(Charsets.US_ASCII)

    class TerminalSessionHandle(
        val inputStream: InputStream,
        val outputStream: OutputStream,
        val isPty: Boolean,
        val resolvedModeLabel: String,
        val tempFilesToClean: List<String> = emptyList(),
        val awaitReadyMarker: Boolean = false,
        private val resizeFn: (rows: Int, cols: Int) -> Unit,
        private val waitForFn: () -> Int,
        private val killFn: () -> Unit,
        private val closeFn: () -> Unit,
    ) {
        private val pollFds = if (isPty && inputStream is FileInputStream) {
            arrayOf(StructPollfd().apply {
                fd = inputStream.fd
                events = OsConstants.POLLIN.toShort()
            })
        } else null

        // Bound the drain even if a background child continues writing indefinitely.
        private var drainRemaining = 64 * 1024

        fun readOutput(buffer: ByteArray, exited: () -> Boolean): Int {
            val fds = pollFds ?: return inputStream.read(buffer)
            while (true) {
                val done = exited()
                if (done && drainRemaining <= 0) return -1
                // Drain already queued bytes, but never wait for an inherited descriptor after exit.
                if (Os.poll(fds, if (done) 0 else 150) > 0) {
                    if (fds[0].revents.toInt() and OsConstants.POLLIN == 0) return -1
                    val count = inputStream.read(buffer)
                    if (done && count > 0) drainRemaining -= count
                    return count
                }
                if (done) return -1
            }
        }

        fun resize(rows: Int, cols: Int) = resizeFn(rows, cols)
        fun waitFor(): Int = waitForFn()
        fun kill() = killFn()
        fun close() = closeFn()
    }

    private val ANSI_CSI_REGEX = Regex("\\u001B\\[[0-9;?]*[ -/]*[@-~]")
    private val ANSI_OSC_REGEX = Regex("\\u001B\\][^\\u0007]*(\\u0007|\\u001B\\\\)")

    private val INIT_TRIGGER_REGEX = Regex(
        """^\s*on\s+(early-init|init|late-init|fs|post-fs|post-fs-data|boot|zygote-start|charger|nonencrypted|load_persist_props_action|property:\S+)""",
        RegexOption.IGNORE_CASE,
    )
    private val INIT_SERVICE_REGEX = Regex("""^\s*service\s+\S+\s+/""")
    private val INIT_SERVICE_OPTIONS = setOf(
        "class", "user", "group", "oneshot", "disabled", "seclabel", "capabilities",
        "setenv", "socket", "writepid", "ioprio", "priority", "console", "critical",
        "keycodes", "override", "task_profiles", "rlimit", "shutdown", "timeout_period",
        "interface", "namespace", "memcg", "enter_namespace", "sigstop", "updatable",
        "file", "onrestart", "animation",
    )

    private val SYSTEM_PATH =
        "/product/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system_ext/bin:/system/bin:/system/xbin:/odm/bin:/vendor/bin:/vendor/xbin"

    fun stripAnsi(text: String): String {
        if (text.indexOf('\u001B') < 0) return text
        return text.replace(ANSI_OSC_REGEX, "").replace(ANSI_CSI_REGEX, "")
    }

    fun detectExpansionPack(): String? {
        val candidates = listOf(
            "/data/adb/ksu/bin/busybox" to "KSU BusyBox",
            "/data/adb/ap/bin/busybox" to "APatch BusyBox",
            "/data/adb/magisk/busybox" to "Magisk BusyBox",
            "/data/data/com.termux/files/usr/bin/bash" to "Termux Bash",
            "/data/local/tmp/bin/busybox" to "Local BusyBox",
            "/system/xbin/busybox" to "System BusyBox",
        )
        for ((path, label) in candidates) {
            if (runCatching { File(path).exists() }.getOrDefault(false)) {
                return label
            }
        }
        return null
    }

    fun isElfHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x7F.toByte() &&
            bytes[1] == 'E'.code.toByte() &&
            bytes[2] == 'L'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
    }

    fun looksLikeAndroidInitRc(headerText: String): Boolean {
        val cleaned = headerText.removePrefix("\uFEFF")
        val lines = cleaned.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .take(60)
            .toList()
        if (lines.isEmpty()) return false
        val firstRaw = cleaned.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        if (firstRaw.startsWith("#!")) return false

        val hasShellSignals = lines.any { line ->
            line.startsWith("if [") ||
                line.startsWith("if test") ||
                line.startsWith("for ") ||
                line.startsWith("while ") ||
                line.startsWith("function ") ||
                line.startsWith("case ") ||
                line.contains("=\"$") ||
                line.startsWith("echo ")
        }
        if (hasShellSignals) return false

        return lines.any { line ->
            INIT_TRIGGER_REGEX.containsMatchIn(line) || INIT_SERVICE_REGEX.containsMatchIn(line)
        }
    }

    fun translateInitRcToShell(rcContent: String): String {
        val logicalLines = joinContinuedLines(rcContent.removePrefix("\uFEFF"))
        val sb = StringBuilder()
        sb.append("#!/system/bin/sh\n")
        sb.append("# Translated from Android init .rc by WaguriSU\n")

        var inServiceBlock = false
        for (rawLine in logicalLines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

            val tokens = tokenizeInitLine(trimmed)
            if (tokens.isEmpty()) continue
            val keyword = tokens[0].lowercase(Locale.ROOT)

            if (keyword == "on") {
                inServiceBlock = false
                val trigger = trimmed.removePrefix(tokens[0]).trim()
                sb.append("printf '[init.rc] >>> on %s\\n' ").append(trigger.shellQuote()).append('\n')
                continue
            }

            if (keyword == "service") {
                inServiceBlock = true
                val name = tokens.getOrNull(1).orEmpty()
                val path = tokens.drop(2).joinToString(" ")
                sb.append("printf '[init.rc] (service skipped) %s -> %s\\n' ")
                    .append(name.shellQuote()).append(' ')
                    .append(path.shellQuote()).append('\n')
                continue
            }

            if (inServiceBlock && keyword in INIT_SERVICE_OPTIONS) continue
            if (inServiceBlock && (rawLine.startsWith(" ") || rawLine.startsWith("\t"))) continue
            inServiceBlock = false

            when (keyword) {
                "write" -> if (tokens.size >= 3) {
                    val path = tokens[1]
                    val value = trimmed.substringAfter(tokens[1]).trim().removeSurrounding("\"")
                    sb.append("printf '%b' ").append(value.shellQuote())
                        .append(" > ").append(path.shellQuote()).append('\n')
                }

                "setprop" -> if (tokens.size >= 3) {
                    sb.append("setprop ").append(tokens[1].shellQuote())
                        .append(' ').append(tokens.drop(2).joinToString(" ").shellQuote()).append('\n')
                }

                "chmod" -> if (tokens.size >= 3) {
                    sb.append("chmod ").append(tokens[1].shellQuote())
                        .append(' ').append(tokens[2].shellQuote()).append('\n')
                }

                "chown" -> when {
                    tokens.size >= 4 -> sb.append("chown ")
                        .append("${tokens[1]}:${tokens[2]}".shellQuote())
                        .append(' ').append(tokens[3].shellQuote()).append('\n')
                    tokens.size == 3 -> sb.append("chown ")
                        .append(tokens[1].shellQuote())
                        .append(' ').append(tokens[2].shellQuote()).append('\n')
                }

                "mkdir" -> if (tokens.size >= 2) {
                    val dirPath = tokens[1]
                    sb.append("mkdir -p ").append(dirPath.shellQuote()).append('\n')
                    if (tokens.size >= 3) {
                        sb.append("chmod ").append(tokens[2].shellQuote())
                            .append(' ').append(dirPath.shellQuote()).append('\n')
                    }
                    if (tokens.size >= 5) {
                        sb.append("chown ").append("${tokens[3]}:${tokens[4]}".shellQuote())
                            .append(' ').append(dirPath.shellQuote()).append('\n')
                    } else if (tokens.size == 4) {
                        sb.append("chown ").append(tokens[3].shellQuote())
                            .append(' ').append(dirPath.shellQuote()).append('\n')
                    }
                }

                "rm" -> if (tokens.size >= 2) {
                    sb.append("rm -f ").append(tokens.drop(1).joinToString(" ") { it.shellQuote() }).append('\n')
                }

                "rmdir" -> if (tokens.size >= 2) {
                    sb.append("rmdir ").append(tokens.drop(1).joinToString(" ") { it.shellQuote() }).append('\n')
                }

                "copy" -> if (tokens.size >= 3) {
                    sb.append("cp -f ").append(tokens[1].shellQuote())
                        .append(' ').append(tokens[2].shellQuote()).append('\n')
                }

                "symlink" -> if (tokens.size >= 3) {
                    sb.append("ln -sf ").append(tokens[1].shellQuote())
                        .append(' ').append(tokens[2].shellQuote()).append('\n')
                }

                "export" -> if (tokens.size >= 3) {
                    sb.append("export ").append(tokens[1]).append('=')
                        .append(tokens.drop(2).joinToString(" ").shellQuote()).append('\n')
                }

                "start", "stop", "restart" -> if (tokens.size >= 2) {
                    sb.append(keyword).append(' ').append(tokens[1].shellQuote()).append('\n')
                }

                "restorecon" -> if (tokens.size >= 2) {
                    sb.append("restorecon ").append(tokens.drop(1).joinToString(" ") { it.shellQuote() }).append('\n')
                }

                "restorecon_recursive" -> if (tokens.size >= 2) {
                    sb.append("restorecon -R ").append(tokens.drop(1).joinToString(" ") { it.shellQuote() }).append('\n')
                }

                "exec", "exec_background" -> {
                    val dashIdx = tokens.indexOf("--")
                    val cmdTokens = if (dashIdx >= 0) tokens.drop(dashIdx + 1) else tokens.drop(1)
                    if (cmdTokens.isNotEmpty()) {
                        val suffix = if (keyword == "exec_background") " &" else ""
                        sb.append(cmdTokens.joinToString(" ") { it.shellQuote() }).append(suffix).append('\n')
                    }
                }

                "wait" -> if (tokens.size >= 2) {
                    val target = tokens[1]
                    val maxSec = tokens.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 30) ?: 5
                    sb.append("__w_i=0; while [ ! -e ").append(target.shellQuote())
                        .append(" ] && [ \"${'$'}__w_i\" -lt ").append(maxSec)
                        .append(" ]; do sleep 1; __w_i=$((__w_i + 1)); done\n")
                }

                "trigger", "class_start", "class_stop", "class_reset", "import" -> {
                    sb.append("printf '[init.rc] (skipped directive) %s\\n' ").append(trimmed.shellQuote()).append('\n')
                }

                else -> sb.append(trimmed).append('\n')
            }
        }
        return sb.toString()
    }

    private fun joinContinuedLines(content: String): List<String> {
        val out = mutableListOf<String>()
        val buf = StringBuilder()
        for (raw in content.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            val endsWithBackslash = raw.trimEnd().endsWith("\\") && !raw.trimEnd().endsWith("\\\\")
            if (endsWithBackslash) {
                buf.append(raw.trimEnd().dropLast(1)).append(' ')
            } else {
                buf.append(raw)
                out += buf.toString()
                buf.clear()
            }
        }
        if (buf.isNotEmpty()) out += buf.toString()
        return out
    }

    private fun tokenizeInitLine(line: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var escape = false
        for (ch in line) {
            when {
                escape -> {
                    current.append(ch)
                    escape = false
                }
                ch == '\\' && inQuotes -> escape = true
                ch == '"' -> inQuotes = !inQuotes
                ch.isWhitespace() && !inQuotes -> {
                    if (current.isNotEmpty()) {
                        tokens += current.toString()
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) tokens += current.toString()
        return tokens
    }

    private fun buildEnvArray(envMode: ScriptEnvMode, asRoot: Boolean): Array<String> {
        val env = linkedMapOf<String, String>()
        env.putAll(System.getenv())
        env["TERM"] = "xterm-256color"
        env["COLORTERM"] = "truecolor"
        env["LANG"] = "en_US.UTF-8"
        val appFiles = ksuApp.filesDir.absolutePath
        if (!asRoot) env["HOME"] = appFiles else env["HOME"] = "/data/local/tmp"
        val nativeLibDir = runCatching { ksuApp.applicationInfo.nativeLibraryDir }.getOrDefault("")
        env["PATH"] = when (envMode) {
            ScriptEnvMode.SYSTEM -> SYSTEM_PATH
            ScriptEnvMode.EXTENSION_PACK -> buildString {
                append("/data/adb/ksu/bin:/data/adb/ap/bin:/data/adb/magisk")
                if (nativeLibDir.isNotBlank()) append(':').append(nativeLibDir)
                append(":/data/data/com.termux/files/usr/bin:/data/local/tmp/bin:")
                append(SYSTEM_PATH)
            }
        }
        val tmpDir = if (asRoot && File("/data/local/tmp").isDirectory) {
            "/data/local/tmp"
        } else {
            ksuApp.cacheDir.absolutePath
        }
        env["TMPDIR"] = tmpDir
        if (envMode == ScriptEnvMode.EXTENSION_PACK) {
            env["KSU"] = "true"
        }
        return env.entries.map { "${it.key}=${it.value}" }.toTypedArray()
    }

    private fun buildRootCandidates(): List<Pair<String, List<String>>> {
        val candidates = mutableListOf<Pair<String, List<String>>>()
        val ksudPath = runCatching { getKsuDaemonPath() }.getOrDefault("")
        if (ksudPath.isNotBlank() && File(ksudPath).canExecute()) {
            candidates += ksudPath to listOf("debug", "su", "-g")
            candidates += ksudPath to listOf("debug", "su")
        }
        candidates += "su" to listOf("-mm")
        candidates += "su" to emptyList()
        return candidates
    }

    private fun buildLauncherBody(
        scriptPath: String,
        workingDir: String,
        envMode: ScriptEnvMode,
        asRoot: Boolean,
        isElf: Boolean,
        runAsInitRc: Boolean,
        translatedRcFile: File?,
        tmpBinPath: String?,
        includeClearSequence: Boolean,
    ): String = buildString {
        val nativeLibDir = runCatching { ksuApp.applicationInfo.nativeLibraryDir }.getOrDefault("")
        append("#!/system/bin/sh\n")
        append("export TERM=xterm-256color\n")
        append("export COLORTERM=truecolor\n")
        when (envMode) {
            ScriptEnvMode.SYSTEM -> {
                append("export PATH=\"").append(SYSTEM_PATH).append("\"\n")
            }
            ScriptEnvMode.EXTENSION_PACK -> {
                val extPath = buildString {
                    append("/data/adb/ksu/bin:/data/adb/ap/bin:/data/adb/magisk")
                    if (nativeLibDir.isNotBlank()) append(':').append(nativeLibDir)
                    append(":/data/data/com.termux/files/usr/bin:/data/local/tmp/bin:")
                    append(SYSTEM_PATH)
                }
                append("export PATH=\"").append(extPath).append("\"\n")
                append("export KSU=true\n")
                append("BUSYBOX=\"\"\n")
                append("for __bb in /data/adb/ksu/bin/busybox /data/adb/ap/bin/busybox /data/adb/magisk/busybox /data/local/tmp/bin/busybox /system/xbin/busybox; do\n")
                append("  if [ -x \"${'$'}__bb\" ]; then BUSYBOX=\"${'$'}__bb\"; break; fi\n")
                append("done\n")
                append("if [ -n \"${'$'}BUSYBOX\" ]; then\n")
                append("  export BUSYBOX\n")
                append("  export ASH_STANDALONE=1\n")
                append("fi\n")
            }
        }
        append("TMPDIR=\"/data/local/tmp\"\n")
        append("[ -d \"${'$'}TMPDIR\" ] && [ -w \"${'$'}TMPDIR\" ] || TMPDIR=")
            .append(ksuApp.cacheDir.absolutePath.shellQuote()).append('\n')
        append("export TMPDIR\n")
        append("cd ").append(workingDir.shellQuote()).append(" 2>/dev/null || cd /\n")
        if (includeClearSequence) {
            append("printf '\\033]1337;WaguriReady\\007\\033[3J\\033[2J\\033[H'\n")
        }
        when {
            isElf && tmpBinPath != null -> {
                append("cp -f ").append(scriptPath.shellQuote()).append(' ').append(tmpBinPath.shellQuote())
                    .append(" && chmod 755 ").append(tmpBinPath.shellQuote())
                    .append(" && exec ").append(tmpBinPath.shellQuote()).append('\n')
            }
            isElf -> {
                append("chmod +x ").append(scriptPath.shellQuote()).append(" 2>/dev/null; exec ")
                    .append(scriptPath.shellQuote()).append('\n')
            }
            runAsInitRc && translatedRcFile != null -> {
                if (envMode == ScriptEnvMode.EXTENSION_PACK) {
                    append("if [ -n \"${'$'}BUSYBOX\" ]; then exec \"${'$'}BUSYBOX\" sh ")
                        .append(translatedRcFile.absolutePath.shellQuote())
                        .append("; else exec /system/bin/sh ")
                        .append(translatedRcFile.absolutePath.shellQuote()).append("; fi\n")
                } else {
                    append("exec /system/bin/sh ").append(translatedRcFile.absolutePath.shellQuote()).append('\n')
                }
            }
            else -> {
                if (envMode == ScriptEnvMode.EXTENSION_PACK) {
                    append("if [ -n \"${'$'}BUSYBOX\" ]; then exec \"${'$'}BUSYBOX\" sh ")
                        .append(scriptPath.shellQuote())
                        .append("; else exec /system/bin/sh ")
                        .append(scriptPath.shellQuote()).append("; fi\n")
                } else {
                    append("exec /system/bin/sh ").append(scriptPath.shellQuote()).append('\n')
                }
            }
        }
    }

    private fun trySpawnPty(
        cmd: String,
        cwd: String,
        args: Array<String>,
        envVars: Array<String>,
        rows: Int,
        cols: Int,
        asRoot: Boolean,
        resolvedModeLabel: String,
        tempFiles: List<String>,
        awaitReadyMarker: Boolean = false,
    ): TerminalSessionHandle? {
        val pidOut = IntArray(1)
        val ptmFd = runCatching {
            Natives.createPtySubprocess(cmd, cwd, args, envVars, rows, cols, pidOut)
        }.getOrDefault(-1)
        val pid = pidOut[0]
        if (ptmFd < 0 || pid <= 0) return null

        val pfd = ParcelFileDescriptor.adoptFd(ptmFd)
        val fdObj = pfd.fileDescriptor
        val inputStream = FileInputStream(fdObj)
        val outputStream = FileOutputStream(fdObj)
        val closed = AtomicBoolean(false)
        val reaped = AtomicBoolean(false)
        val closePty: () -> Unit = {
            if (closed.compareAndSet(false, true)) {
                runCatching { inputStream.close() }
                runCatching { outputStream.close() }
                runCatching { pfd.close() }
            }
        }

        return TerminalSessionHandle(
            inputStream = inputStream,
            outputStream = outputStream,
            isPty = true,
            resolvedModeLabel = resolvedModeLabel,
            tempFilesToClean = tempFiles,
            awaitReadyMarker = awaitReadyMarker,
            resizeFn = { r, c ->
                if (!closed.get()) {
                    runCatching { Natives.setPtyWindowSize(ptmFd, r, c) }
                }
            },
            waitForFn = {
                val status = runCatching { Natives.waitForPtyProcess(pid) }.getOrDefault(-1)
                reaped.set(true)
                status
            },
            killFn = kill@{
                if (reaped.get()) return@kill
                if (!closed.get()) {
                    runCatching {
                        outputStream.write(byteArrayOf(0x03))
                        outputStream.flush()
                    }
                }
                closePty()
                runCatching {
                    Natives.killPtyProcess(pid, 15)
                    Thread.sleep(80)
                    if (!reaped.get()) Natives.killPtyProcess(pid, 9)
                }
                if (asRoot && !reaped.get()) {
                    runCatching {
                        getRootShell(globalMnt = true).newJob()
                            .add("kill -TERM -$pid $pid 2>/dev/null; sleep 0.08; kill -KILL -$pid $pid 2>/dev/null")
                            .exec()
                    }
                }
            },
            closeFn = closePty,
        )
    }

    private fun spawnFallbackProcess(
        candidates: List<Pair<String, List<String>>>,
        workingDir: String,
        envMode: ScriptEnvMode,
        asRoot: Boolean,
        bootstrapCmd: String,
        resolvedModeLabel: String,
        tempFiles: List<String>,
        awaitReadyMarker: Boolean = false,
    ): TerminalSessionHandle {
        var process: Process? = null
        var lastError: Throwable? = null
        for ((cmd, args) in candidates) {
            val attempt = runCatching {
                val pb = ProcessBuilder(listOf(cmd) + args)
                pb.redirectErrorStream(true)
                val appFiles = ksuApp.filesDir
                if (!asRoot && File(workingDir).isDirectory) {
                    pb.directory(File(workingDir))
                } else if (!asRoot && appFiles.isDirectory) {
                    pb.directory(appFiles)
                }
                val env = pb.environment()
                env["TERM"] = "xterm-256color"
                env["COLORTERM"] = "truecolor"
                if (envMode == ScriptEnvMode.SYSTEM) env["PATH"] = SYSTEM_PATH
                pb.start()
            }
            if (attempt.isSuccess) {
                process = attempt.getOrThrow()
                break
            } else {
                lastError = attempt.exceptionOrNull()
            }
        }
        val proc = process ?: throw (lastError ?: IllegalStateException("Failed to start shell process"))
        if (bootstrapCmd.isNotEmpty()) {
            runCatching {
                proc.outputStream.write(bootstrapCmd.toByteArray(Charsets.UTF_8))
                proc.outputStream.flush()
            }
        }
        val closed = AtomicBoolean(false)
        return TerminalSessionHandle(
            inputStream = proc.inputStream,
            outputStream = proc.outputStream,
            isPty = false,
            resolvedModeLabel = resolvedModeLabel,
            tempFilesToClean = tempFiles,
            awaitReadyMarker = awaitReadyMarker,
            resizeFn = { _, _ -> },
            waitForFn = { runCatching { proc.waitFor() }.getOrDefault(-1) },
            killFn = {
                runCatching { proc.destroy() }
                runCatching { proc.destroyForcibly() }
            },
            closeFn = {
                if (closed.compareAndSet(false, true)) {
                    runCatching { proc.inputStream.close() }
                    runCatching { proc.outputStream.close() }
                    runCatching { proc.errorStream.close() }
                    runCatching { proc.destroy() }
                }
            },
        )
    }

    fun launchScript(
        scriptPath: String,
        workingDir: String,
        envMode: ScriptEnvMode,
        asRoot: Boolean,
        rcMode: RcRunMode,
        rows: Int = 32,
        cols: Int = 56,
    ): Result<TerminalSessionHandle> = runCatching {
        if (asRoot && !rootAvailable()) {
            error("Root privileges unavailable on this device")
        }

        val headerBytes = FileSystemEngine.readHexChunk(scriptPath, 0L, 4096, asRoot).getOrDefault(ByteArray(0))
        val isElf = isElfHeader(headerBytes)
        val isRc = FileSystemEngine.isRcFile(scriptPath)
        val runAsInitRc = !isElf && isRc && (
            rcMode == RcRunMode.INIT_RC ||
                (rcMode == RcRunMode.AUTO && looksLikeAndroidInitRc(headerBytes.toString(Charsets.UTF_8)))
            )

        val tempFiles = mutableListOf<String>()
        var translatedRcFile: File? = null
        val modeLabel = when {
            isElf -> "ELF"
            runAsInitRc -> "INIT.RC"
            else -> "SH"
        }

        if (runAsInitRc) {
            val rawBytes = FileSystemEngine.readFileBytes(scriptPath, asRoot, 2 * 1024 * 1024).getOrThrow()
            val translated = translateInitRcToShell(rawBytes.toString(Charsets.UTF_8))
            val tmp = File.createTempFile("wagurisu_rc_", ".sh", ksuApp.cacheDir)
            tmp.writeText(translated, Charsets.UTF_8)
            tmp.setReadable(true, false)
            translatedRcFile = tmp
            tempFiles += tmp.absolutePath
        }

        val isNoExecStorage = scriptPath.startsWith("/sdcard") || scriptPath.startsWith("/storage")
        val tmpBinPath = if (isElf && isNoExecStorage) {
            val baseDir = if (asRoot) "/data/local/tmp" else ksuApp.filesDir.absolutePath
            val p = "$baseDir/.wagurisu_exec_${System.currentTimeMillis()}"
            tempFiles += p
            p
        } else {
            null
        }

        val launcherFile = File.createTempFile("wagurisu_run_", ".sh", ksuApp.cacheDir)
        launcherFile.writeText(
            buildLauncherBody(
                scriptPath = scriptPath,
                workingDir = workingDir,
                envMode = envMode,
                asRoot = asRoot,
                isElf = isElf,
                runAsInitRc = runAsInitRc,
                translatedRcFile = translatedRcFile,
                tmpBinPath = tmpBinPath,
                includeClearSequence = true,
            ),
            Charsets.UTF_8,
        )
        launcherFile.setReadable(true, false)
        launcherFile.setExecutable(true, false)
        tempFiles += launcherFile.absolutePath

        val envVars = buildEnvArray(envMode, asRoot)
        val execLine = " exec /system/bin/sh ${launcherFile.absolutePath.shellQuote()}\n"

        if (!asRoot) {
            trySpawnPty(
                cmd = "/system/bin/sh",
                cwd = workingDir,
                args = arrayOf(launcherFile.absolutePath),
                envVars = envVars,
                rows = rows,
                cols = cols,
                asRoot = false,
                resolvedModeLabel = modeLabel,
                tempFiles = tempFiles,
                awaitReadyMarker = false,
            )?.let { return@runCatching it }
        } else {
            for ((cmd, args) in buildRootCandidates()) {
                val handle = trySpawnPty(
                    cmd = cmd,
                    cwd = workingDir,
                    args = args.toTypedArray(),
                    envVars = envVars,
                    rows = rows,
                    cols = cols,
                    asRoot = true,
                    resolvedModeLabel = modeLabel,
                    tempFiles = tempFiles,
                    awaitReadyMarker = true,
                )
                if (handle != null) {
                    runCatching {
                        handle.outputStream.write(execLine.toByteArray(Charsets.UTF_8))
                        handle.outputStream.flush()
                    }
                    return@runCatching handle
                }
            }
        }

        // Fallback to standard ProcessBuilder pipe when PTY is unavailable.
        val fallbackCandidates = if (asRoot) {
            buildRootCandidates()
        } else {
            listOf("/system/bin/sh" to emptyList(), "sh" to emptyList())
        }
        spawnFallbackProcess(
            candidates = fallbackCandidates,
            workingDir = workingDir,
            envMode = envMode,
            asRoot = asRoot,
            bootstrapCmd = execLine,
            resolvedModeLabel = modeLabel,
            tempFiles = tempFiles,
            awaitReadyMarker = true,
        )
    }

    fun launchInteractiveShell(
        workingDir: String,
        asRoot: Boolean,
        envMode: ScriptEnvMode,
        rows: Int = 32,
        cols: Int = 56,
    ): Result<TerminalSessionHandle> = runCatching {
        if (asRoot && !rootAvailable()) {
            error("Root privileges unavailable on this device")
        }
        val envVars = buildEnvArray(envMode, asRoot)
        val safeDir = workingDir.ifBlank { if (asRoot) "/" else "/sdcard" }
        val initCmd = buildString {
            append(" cd ").append(safeDir.shellQuote()).append(" 2>/dev/null; ")
            if (envMode == ScriptEnvMode.EXTENSION_PACK) {
                append("export KSU=true; ")
            }
            append("printf '\\033]1337;WaguriReady\\007\\033[3J\\033[2J\\033[H'\n")
        }

        if (!asRoot) {
            trySpawnPty(
                cmd = "/system/bin/sh",
                cwd = safeDir,
                args = arrayOf("-i"),
                envVars = envVars,
                rows = rows,
                cols = cols,
                asRoot = false,
                resolvedModeLabel = "TERM",
                tempFiles = emptyList(),
                awaitReadyMarker = false,
            )?.let { return@runCatching it }
        } else {
            for ((cmd, args) in buildRootCandidates()) {
                val handle = trySpawnPty(
                    cmd = cmd,
                    cwd = safeDir,
                    args = args.toTypedArray(),
                    envVars = envVars,
                    rows = rows,
                    cols = cols,
                    asRoot = true,
                    resolvedModeLabel = "ROOT",
                    tempFiles = emptyList(),
                    awaitReadyMarker = true,
                )
                if (handle != null) {
                    runCatching {
                        handle.outputStream.write(initCmd.toByteArray(Charsets.UTF_8))
                        handle.outputStream.flush()
                    }
                    return@runCatching handle
                }
            }
        }

        val fallbackCandidates = if (asRoot) {
            buildRootCandidates()
        } else {
            listOf("/system/bin/sh" to emptyList(), "sh" to emptyList())
        }
        spawnFallbackProcess(
            candidates = fallbackCandidates,
            workingDir = safeDir,
            envMode = envMode,
            asRoot = asRoot,
            bootstrapCmd = initCmd,
            resolvedModeLabel = if (asRoot) "ROOT" else "TERM",
            tempFiles = emptyList(),
            awaitReadyMarker = true,
        )
    }

    fun cleanupTempFiles(paths: List<String>, asRoot: Boolean) {
        if (paths.isEmpty()) return
        for (p in paths) {
            runCatching {
                val f = File(p)
                if (f.exists()) f.delete()
            }
            if (asRoot) {
                runCatching {
                    getRootShell(globalMnt = true).newJob().add("rm -f ${p.shellQuote()}").exec()
                }
            }
        }
    }
}
