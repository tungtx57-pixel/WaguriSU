package com.sukisu.nova.ui.screen.filemanager

import com.sukisu.nova.ksuApp
import com.sukisu.nova.ui.util.getKsuDaemonPath
import com.sukisu.nova.ui.util.getRootShell
import com.sukisu.nova.ui.util.rootAvailable
import com.sukisu.nova.ui.util.shellQuote
import java.io.BufferedWriter
import java.io.File
import java.io.OutputStreamWriter
import java.util.Locale

internal object ScriptExecutionEngine {

    const val PID_MARKER = "__WAGURI_PID__:"

    data class LaunchedScript(
        val process: Process,
        val writer: BufferedWriter,
        val resolvedModeLabel: String,
        val tempFilesToClean: List<String> = emptyList(),
    )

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

    fun stripAnsi(text: String): String {
        if (text.indexOf('\u001B') < 0) return text
        return text.replace(ANSI_OSC_REGEX, "").replace(ANSI_CSI_REGEX, "")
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

            if (inServiceBlock && keyword in INIT_SERVICE_OPTIONS) {
                continue
            }
            if (inServiceBlock && (rawLine.startsWith(" ") || rawLine.startsWith("\t"))) {
                continue
            }
            inServiceBlock = false

            when (keyword) {
                "write" -> if (tokens.size >= 3) {
                    val path = tokens[1]
                    val value = trimmed.substringAfter(tokens[1]).trim()
                        .removeSurrounding("\"")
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

                else -> {
                    sb.append(trimmed).append('\n')
                }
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

    private fun buildRootCandidates(): List<List<String>> {
        val candidates = mutableListOf<List<String>>()
        val ksudPath = runCatching { getKsuDaemonPath() }.getOrDefault("")
        if (ksudPath.isNotBlank() && File(ksudPath).canExecute()) {
            candidates += listOf(ksudPath, "debug", "su", "-g")
            candidates += listOf(ksudPath, "debug", "su")
        }
        candidates += listOf("su", "-mm")
        candidates += listOf("su")
        return candidates
    }

    fun launchScript(
        scriptPath: String,
        workingDir: String,
        envMode: ScriptEnvMode,
        asRoot: Boolean,
        rcMode: RcRunMode,
    ): Result<LaunchedScript> = runCatching {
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
        var translatedRcTempFile: File? = null
        val modeLabel = when {
            isElf -> "ELF"
            runAsInitRc -> "INIT.RC"
            else -> "SH"
        }

        if (runAsInitRc) {
            val rawBytes = FileSystemEngine.readFileBytes(scriptPath, asRoot, 2 * 1024 * 1024L).getOrThrow()
            val translated = translateInitRcToShell(rawBytes.toString(Charsets.UTF_8))
            val tmp = File.createTempFile("wagurisu_rc_", ".sh", ksuApp.cacheDir)
            tmp.writeText(translated, Charsets.UTF_8)
            tmp.setReadable(true, false)
            translatedRcTempFile = tmp
            tempFiles += tmp.absolutePath
        }

        val shellCandidates = if (asRoot) {
            buildRootCandidates()
        } else {
            listOf(listOf("/system/bin/sh"), listOf("sh"))
        }

        var process: Process? = null
        var lastError: Throwable? = null
        for (cmd in shellCandidates) {
            val attempt = runCatching {
                val pb = ProcessBuilder(cmd)
                pb.redirectErrorStream(false)
                val appFiles = ksuApp.filesDir
                if (!asRoot && appFiles.isDirectory) {
                    pb.directory(appFiles)
                }
                val env = pb.environment()
                env["TERM"] = "xterm-256color"
                if (!asRoot && appFiles.isDirectory) {
                    env["HOME"] = appFiles.absolutePath
                }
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

        val nativeLibDir = runCatching { ksuApp.applicationInfo.nativeLibraryDir }.getOrDefault("")
        val isNoExecStorage = scriptPath.startsWith("/sdcard") || scriptPath.startsWith("/storage")
        val tmpBinPath = if (isElf && isNoExecStorage) {
            val baseDir = if (asRoot) "/data/local/tmp" else ksuApp.filesDir.absolutePath
            val p = "$baseDir/.wagurisu_exec_${System.currentTimeMillis()}"
            tempFiles += p
            p
        } else {
            null
        }

        val bootstrap = buildString {
            append("echo \"").append(PID_MARKER).append("${'$'}${'$'}\"\n")
            when (envMode) {
                ScriptEnvMode.SYSTEM -> {
                    append("PATH=\"/product/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system_ext/bin:/system/bin:/system/xbin:/odm/bin:/vendor/bin:/vendor/xbin\"\n")
                    append("export PATH\n")
                    append("SHELL_BIN=\"/system/bin/sh\"\n")
                    append("TMPDIR=\"/data/local/tmp\"\n")
                    append("[ -d \"${'$'}TMPDIR\" ] && [ -w \"${'$'}TMPDIR\" ] || TMPDIR=\"")
                        .append(ksuApp.cacheDir.absolutePath).append("\"\n")
                    append("export TMPDIR\n")
                }

                ScriptEnvMode.EXTENSION_PACK -> {
                    val extPath = buildString {
                        append("/data/adb/ksu/bin:/data/adb/ap/bin:/data/adb/magisk")
                        if (nativeLibDir.isNotBlank()) append(':').append(nativeLibDir)
                        append(":/data/local/tmp/bin:/system/xbin:${'$'}PATH")
                    }
                    append("PATH=\"").append(extPath).append("\"\n")
                    append("export PATH\n")
                    append("BUSYBOX=\"\"\n")
                    append("for __bb in /data/adb/ksu/bin/busybox /data/adb/ap/bin/busybox /data/adb/magisk/busybox /data/local/tmp/bin/busybox /system/xbin/busybox; do\n")
                    append("  if [ -x \"${'$'}__bb\" ]; then BUSYBOX=\"${'$'}__bb\"; break; fi\n")
                    append("done\n")
                    append("if [ -n \"${'$'}BUSYBOX\" ]; then\n")
                    append("  export BUSYBOX\n")
                    append("  export ASH_STANDALONE=1\n")
                    append("  SHELL_BIN=\"${'$'}BUSYBOX sh\"\n")
                    append("else\n")
                    append("  SHELL_BIN=\"/system/bin/sh\"\n")
                    append("fi\n")
                    append("export KSU=true\n")
                    append("TMPDIR=\"/data/local/tmp\"\n")
                    append("[ -d \"${'$'}TMPDIR\" ] && [ -w \"${'$'}TMPDIR\" ] || TMPDIR=\"")
                        .append(ksuApp.cacheDir.absolutePath).append("\"\n")
                    append("export TMPDIR\n")
                }
            }
            append("cd ").append(workingDir.shellQuote()).append(" 2>/dev/null || cd /\n")

            when {
                isElf && tmpBinPath != null -> {
                    append("cp -f ").append(scriptPath.shellQuote()).append(' ').append(tmpBinPath.shellQuote()).append('\n')
                    append("chmod 755 ").append(tmpBinPath.shellQuote()).append('\n')
                    append(tmpBinPath.shellQuote()).append('\n')
                    append("__w_rc=${'$'}?\n")
                    append("rm -f ").append(tmpBinPath.shellQuote()).append('\n')
                    append("exit ${'$'}__w_rc\n")
                }

                isElf -> {
                    append("chmod +x ").append(scriptPath.shellQuote()).append(" 2>/dev/null || true\n")
                    append(scriptPath.shellQuote()).append('\n')
                    append("exit ${'$'}?\n")
                }

                runAsInitRc && translatedRcTempFile != null -> {
                    if (envMode == ScriptEnvMode.EXTENSION_PACK) {
                        append("if [ -n \"${'$'}BUSYBOX\" ]; then \"${'$'}BUSYBOX\" sh ")
                            .append(translatedRcTempFile.absolutePath.shellQuote())
                            .append("; else /system/bin/sh ")
                            .append(translatedRcTempFile.absolutePath.shellQuote())
                            .append("; fi\n")
                    } else {
                        append("/system/bin/sh ").append(translatedRcTempFile.absolutePath.shellQuote()).append('\n')
                    }
                    append("exit ${'$'}?\n")
                }

                else -> {
                    if (envMode == ScriptEnvMode.EXTENSION_PACK) {
                        append("if [ -n \"${'$'}BUSYBOX\" ]; then \"${'$'}BUSYBOX\" sh ")
                            .append(scriptPath.shellQuote())
                            .append("; else /system/bin/sh ")
                            .append(scriptPath.shellQuote())
                            .append("; fi\n")
                    } else {
                        append("/system/bin/sh ").append(scriptPath.shellQuote()).append('\n')
                    }
                    append("exit ${'$'}?\n")
                }
            }
        }

        val writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
        writer.write(bootstrap)
        writer.flush()

        LaunchedScript(
            process = proc,
            writer = writer,
            resolvedModeLabel = modeLabel,
            tempFilesToClean = tempFiles,
        )
    }

    fun killScriptProcess(process: Process?, shellPid: Long, asRoot: Boolean) {
        if (shellPid > 0L) {
            val killCmd = "kill -TERM -$shellPid $shellPid 2>/dev/null; sleep 0.1; kill -KILL -$shellPid $shellPid 2>/dev/null"
            runCatching {
                if (asRoot) {
                    getRootShell(globalMnt = true).newJob().add(killCmd).exec()
                } else {
                    Runtime.getRuntime().exec(arrayOf("/system/bin/sh", "-c", killCmd)).waitFor()
                }
            }
        }
        runCatching { process?.destroy() }
        runCatching { process?.destroyForcibly() }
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
