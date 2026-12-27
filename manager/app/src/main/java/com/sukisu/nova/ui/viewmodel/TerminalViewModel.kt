package com.sukisu.nova.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sukisu.nova.R
import com.sukisu.nova.ksuApp
import com.sukisu.nova.ui.screen.terminal.TerminalLine
import com.sukisu.nova.ui.screen.terminal.TerminalLineKind
import com.sukisu.nova.ui.screen.terminal.TerminalUiState
import com.sukisu.nova.ui.screen.terminal.stripAnsi
import com.sukisu.nova.ui.util.getKsuDaemonPath
import com.sukisu.nova.ui.util.getRootShell
import com.sukisu.nova.ui.util.rootAvailable
import com.sukisu.nova.ui.util.shellQuote
import com.topjohnwu.superuser.ShellUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class TerminalViewModel : ViewModel() {

    private class TerminalSession(
        val generation: Long,
        val process: Process,
        val writer: BufferedWriter,
        val isRoot: Boolean,
        val shellPid: Long,
        val stdoutJob: Job,
        val stderrJob: Job,
    )

    private data class HandshakeInfo(
        val uid: Int,
        val user: String,
        val pid: Long,
        val pwd: String,
    )

    private val _uiState = MutableStateFlow(TerminalUiState(isSwitchingShell = true))
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private val sessionMutex = Mutex()
    private val sessionGeneration = AtomicLong(0L)
    private val lineIdGenerator = AtomicLong(0L)
    private val writeLock = Any()

    @Volatile
    private var currentSession: TerminalSession? = null

    @Volatile
    private var activeToken: String? = null

    private val pendingLock = Any()
    private val pendingLines = ArrayDeque<TerminalLine>()
    private val retainedLines = ArrayDeque<TerminalLine>()
    private val flushSignal = Channel<Unit>(Channel.CONFLATED)

    private val historyLock = Any()
    private val commandHistory = mutableListOf<String>()
    private var historyCursor = -1
    private var draftInput = ""

    @Volatile
    private var hasStarted = false

    init {
        startFlushLoop()
    }

    fun ensureStarted(initialDir: String? = null) {
        if (hasStarted) return
        hasStarted = true
        val cleanedDir = initialDir?.trim()?.takeIf { it.startsWith("/") }
        viewModelScope.launch {
            val hasRoot = withContext(Dispatchers.IO) {
                runCatching { rootAvailable() }.getOrDefault(false)
            }
            val startDir = when {
                cleanedDir != null && (hasRoot || java.io.File(cleanedDir).canRead()) -> cleanedDir
                hasRoot -> "/"
                else -> ksuApp.filesDir.absolutePath
            }
            startSessionLocked(
                wantRoot = hasRoot,
                reason = StartReason.INITIAL,
                preferredDir = startDir,
            )
        }
    }

    private enum class StartReason {
        INITIAL,
        SWITCH,
        RESTART,
        SILENT_RECOVERY,
    }

    private fun startFlushLoop() {
        viewModelScope.launch(Dispatchers.Default) {
            for (ignored in flushSignal) {
                val batch = ArrayList<TerminalLine>()
                synchronized(pendingLock) {
                    while (pendingLines.isNotEmpty()) {
                        batch.add(pendingLines.removeFirst())
                    }
                }
                if (batch.isNotEmpty()) {
                    val snapshot = synchronized(pendingLock) {
                        for (line in batch) {
                            retainedLines.addLast(line)
                            while (retainedLines.size > MAX_LINES) {
                                retainedLines.removeFirst()
                            }
                        }
                        retainedLines.toList()
                    }
                    _uiState.update { it.copy(lines = snapshot) }
                }
                delay(FLUSH_INTERVAL_MS)
            }
        }
    }

    private fun enqueueLine(
        text: String,
        kind: TerminalLineKind,
        isRoot: Boolean = _uiState.value.isRootEnabled,
        promptDir: String? = null,
    ) {
        val line = TerminalLine(
            id = lineIdGenerator.incrementAndGet(),
            text = text,
            kind = kind,
            isRoot = isRoot,
            promptDir = promptDir,
        )
        synchronized(pendingLock) {
            pendingLines.addLast(line)
            while (pendingLines.size > MAX_LINES) {
                pendingLines.removeFirst()
            }
        }
        flushSignal.trySend(Unit)
    }

    fun setRootEnabled(enable: Boolean) {
        viewModelScope.launch {
            sessionMutex.withLock {
                if (enable == _uiState.value.isRootEnabled && currentSession != null) {
                    return@withLock
                }
                val currentDir = _uiState.value.currentDir
                startSessionInternal(
                    wantRoot = enable,
                    reason = StartReason.SWITCH,
                    preferredDir = if (enable) currentDir.ifBlank { "/" } else ksuApp.filesDir.absolutePath,
                )
            }
        }
    }

    fun restartSession() {
        viewModelScope.launch {
            sessionMutex.withLock {
                val wantRoot = _uiState.value.isRootEnabled
                val targetDir = if (wantRoot) _uiState.value.currentDir.ifBlank { "/" } else ksuApp.filesDir.absolutePath
                startSessionInternal(
                    wantRoot = wantRoot,
                    reason = StartReason.RESTART,
                    preferredDir = targetDir,
                )
            }
        }
    }

    fun interrupt() {
        viewModelScope.launch {
            val session = currentSession ?: return@launch
            enqueueLine(
                text = ksuApp.getString(R.string.terminal_interrupted),
                kind = TerminalLineKind.SYSTEM,
                isRoot = session.isRoot,
            )
            sessionMutex.withLock {
                val active = currentSession ?: return@withLock
                if (active.generation != session.generation) return@withLock
                val targetDir = _uiState.value.currentDir.ifBlank {
                    if (active.isRoot) "/" else ksuApp.filesDir.absolutePath
                }
                startSessionInternal(
                    wantRoot = active.isRoot,
                    reason = StartReason.SILENT_RECOVERY,
                    preferredDir = targetDir,
                )
            }
        }
    }

    private suspend fun startSessionLocked(
        wantRoot: Boolean,
        reason: StartReason,
        preferredDir: String,
    ) {
        sessionMutex.withLock {
            startSessionInternal(wantRoot, reason, preferredDir)
        }
    }

    private suspend fun startSessionInternal(
        wantRoot: Boolean,
        reason: StartReason,
        preferredDir: String,
    ) {
        _uiState.update { it.copy(isSwitchingShell = true, isRunningCommand = false) }
        activeToken = null

        val previous = currentSession
        currentSession = null
        val generation = sessionGeneration.incrementAndGet()
        closeSession(previous)

        val fallbackDir = ksuApp.filesDir.absolutePath
        val result = withContext(Dispatchers.IO) {
            if (wantRoot) {
                val rootCandidates = buildRootCandidates()
                var spawned: Triple<Process, BufferedWriter, Pair<BufferedReader, HandshakeInfo>>? = null
                for (cmd in rootCandidates) {
                    val attempt = trySpawnAndHandshake(
                        command = cmd,
                        targetDir = preferredDir.ifBlank { "/" },
                        wantRoot = true,
                        requireUidZero = true,
                    )
                    if (attempt != null) {
                        spawned = attempt
                        break
                    }
                }
                if (spawned != null) {
                    SpawnOutcome.Success(
                        process = spawned.first,
                        writer = spawned.second,
                        reader = spawned.third.first,
                        info = spawned.third.second,
                        isRoot = true,
                        rootFallback = false,
                    )
                } else {
                    val nonRoot = spawnNonRootWithFallback(fallbackDir)
                    if (nonRoot != null) {
                        SpawnOutcome.Success(
                            process = nonRoot.first,
                            writer = nonRoot.second,
                            reader = nonRoot.third.first,
                            info = nonRoot.third.second,
                            isRoot = false,
                            rootFallback = true,
                        )
                    } else {
                        SpawnOutcome.Failure
                    }
                }
            } else {
                val nonRoot = spawnNonRootWithFallback(preferredDir.ifBlank { fallbackDir })
                if (nonRoot != null) {
                    SpawnOutcome.Success(
                        process = nonRoot.first,
                        writer = nonRoot.second,
                        reader = nonRoot.third.first,
                        info = nonRoot.third.second,
                        isRoot = false,
                        rootFallback = false,
                    )
                } else {
                    SpawnOutcome.Failure
                }
            }
        }

        if (generation != sessionGeneration.get()) {
            if (result is SpawnOutcome.Success) {
                killProcessTree(result.info.pid, result.isRoot)
                runCatching { result.writer.close() }
                runCatching { result.reader.close() }
                runCatching { result.process.destroyForcibly() }
            }
            return
        }

        when (result) {
            SpawnOutcome.Failure -> {
                _uiState.update {
                    it.copy(
                        isRootEnabled = false,
                        isSwitchingShell = false,
                        isRunningCommand = false,
                        toastMessage = ksuApp.getString(R.string.terminal_root_unavailable),
                    )
                }
                enqueueLine(
                    text = ksuApp.getString(R.string.terminal_root_unavailable),
                    kind = TerminalLineKind.STDERR,
                    isRoot = false,
                )
            }

            is SpawnOutcome.Success -> {
                val stdoutJob = launchStdoutReader(generation, result.reader, result.process)
                val stderrJob = launchStderrReader(generation, result.process)
                val session = TerminalSession(
                    generation = generation,
                    process = result.process,
                    writer = result.writer,
                    isRoot = result.isRoot,
                    shellPid = result.info.pid,
                    stdoutJob = stdoutJob,
                    stderrJob = stderrJob,
                )
                currentSession = session

                val safeDir = result.info.pwd.ifBlank { if (result.isRoot) "/" else fallbackDir }
                _uiState.update {
                    it.copy(
                        isRootEnabled = result.isRoot,
                        isSwitchingShell = false,
                        isRunningCommand = false,
                        currentDir = safeDir,
                        shellUser = result.info.user,
                        shellUid = result.info.uid,
                        lastExitCode = null,
                        toastMessage = if (result.rootFallback) {
                            ksuApp.getString(R.string.terminal_root_unavailable)
                        } else {
                            it.toastMessage
                        },
                    )
                }

                when {
                    result.rootFallback -> {
                        enqueueLine(
                            text = ksuApp.getString(R.string.terminal_root_unavailable),
                            kind = TerminalLineKind.STDERR,
                            isRoot = false,
                        )
                    }
                    reason == StartReason.INITIAL -> {
                        val msg = if (result.isRoot) {
                            ksuApp.getString(R.string.terminal_session_ready_root, result.info.uid)
                        } else {
                            ksuApp.getString(R.string.terminal_session_ready_user, result.info.user, result.info.uid)
                        }
                        enqueueLine(msg, TerminalLineKind.SYSTEM, isRoot = result.isRoot)
                    }
                    reason == StartReason.SWITCH -> {
                        val msg = if (result.isRoot) {
                            ksuApp.getString(R.string.terminal_switched_root, result.info.uid)
                        } else {
                            ksuApp.getString(R.string.terminal_switched_user, result.info.user, result.info.uid)
                        }
                        enqueueLine(msg, TerminalLineKind.SYSTEM, isRoot = result.isRoot)
                    }
                    reason == StartReason.RESTART -> {
                        enqueueLine(
                            text = ksuApp.getString(R.string.terminal_session_restarted),
                            kind = TerminalLineKind.SYSTEM,
                            isRoot = result.isRoot,
                        )
                    }
                    reason == StartReason.SILENT_RECOVERY -> Unit
                }
            }
        }
    }

    private sealed class SpawnOutcome {
        data class Success(
            val process: Process,
            val writer: BufferedWriter,
            val reader: BufferedReader,
            val info: HandshakeInfo,
            val isRoot: Boolean,
            val rootFallback: Boolean,
        ) : SpawnOutcome()

        data object Failure : SpawnOutcome()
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

    private suspend fun spawnNonRootWithFallback(
        targetDir: String,
    ): Triple<Process, BufferedWriter, Pair<BufferedReader, HandshakeInfo>>? {
        val shellCandidates = listOf(listOf("/system/bin/sh"), listOf("sh"))
        for (cmd in shellCandidates) {
            val attempt = trySpawnAndHandshake(
                command = cmd,
                targetDir = targetDir,
                wantRoot = false,
                requireUidZero = false,
            )
            if (attempt != null) return attempt
        }
        return null
    }

    private suspend fun trySpawnAndHandshake(
        command: List<String>,
        targetDir: String,
        wantRoot: Boolean,
        requireUidZero: Boolean,
    ): Triple<Process, BufferedWriter, Pair<BufferedReader, HandshakeInfo>>? {
        val process = runCatching {
            val pb = ProcessBuilder(command)
            val appFilesDir = ksuApp.filesDir
            if (!wantRoot && appFilesDir.isDirectory) {
                pb.directory(appFilesDir)
            }
            val env = pb.environment()
            env["TERM"] = "xterm-256color"
            if (!wantRoot && appFilesDir.isDirectory) {
                env["HOME"] = appFilesDir.absolutePath
            }
            pb.start()
        }.getOrNull() ?: return null

        val writer = BufferedWriter(OutputStreamWriter(process.outputStream, Charsets.UTF_8))
        val reader = BufferedReader(InputStreamReader(process.inputStream, Charsets.UTF_8))

        val handshakeScript = buildString {
            append("[ -d /data/adb/ksu/bin ] && case \":${'$'}PATH:\" in *:/data/adb/ksu/bin:*) ;; *) PATH=\"/data/adb/ksu/bin:${'$'}PATH\"; export PATH ;; esac\n")
            append("cd ")
            append(targetDir.shellQuote())
            append(" 2>/dev/null || cd /\n")
            append("__w_uid=$(id -u 2>/dev/null || echo -1)\n")
            append("__w_user=$(id -un 2>/dev/null || whoami 2>/dev/null || echo ")
            append(if (wantRoot) "root" else "shell")
            append(")\n")
            append("printf '%s:%s:%s:%s:%s\\n' '")
            append(HANDSHAKE_PREFIX)
            append("' \"${'$'}__w_uid\" \"${'$'}__w_user\" \"${'$'}${'$'}\" \"${'$'}PWD\"\n")
        }

        val deferred = CompletableDeferred<HandshakeInfo?>()
        val handshakeReaderJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                while (isActive) {
                    val line = reader.readLine() ?: break
                    val markerIndex = line.indexOf(HANDSHAKE_PREFIX)
                    if (markerIndex >= 0) {
                        val payload = line.substring(markerIndex + HANDSHAKE_PREFIX.length).removePrefix(":")
                        val parts = payload.split(':', limit = 4)
                        val uid = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: -1
                        val user = parts.getOrNull(1)?.trim().orEmpty().ifBlank {
                            if (wantRoot) "root" else "shell"
                        }
                        val pid = parts.getOrNull(2)?.trim()?.toLongOrNull() ?: -1L
                        val pwd = parts.getOrNull(3)?.trim().orEmpty().ifBlank { targetDir }
                        deferred.complete(HandshakeInfo(uid = uid, user = user, pid = pid, pwd = pwd))
                        return@launch
                    }
                }
                deferred.complete(null)
            } catch (_: Throwable) {
                deferred.complete(null)
            }
        }

        val written = runCatching {
            writer.write(handshakeScript)
            writer.flush()
            true
        }.getOrDefault(false)

        if (!written) {
            runCatching { process.destroyForcibly() }
            handshakeReaderJob.cancel()
            runCatching { writer.close() }
            return null
        }

        val info = withTimeoutOrNull(HANDSHAKE_TIMEOUT_MS) { deferred.await() }
        if (info == null || (requireUidZero && info.uid != 0)) {
            runCatching { process.destroyForcibly() }
            handshakeReaderJob.cancel()
            runCatching { writer.close() }
            return null
        }

        handshakeReaderJob.join()
        return Triple(process, writer, reader to info)
    }

    private fun launchStdoutReader(
        generation: Long,
        reader: BufferedReader,
        process: Process,
    ): Job = viewModelScope.launch(Dispatchers.IO) {
        try {
            while (isActive && generation == sessionGeneration.get()) {
                val line = reader.readLine() ?: break
                if (generation != sessionGeneration.get()) break

                val token = activeToken
                if (token != null) {
                    val tokenIndex = line.indexOf(token)
                    if (tokenIndex >= 0) {
                        val before = line.substring(0, tokenIndex)
                        if (before.isNotEmpty()) {
                            enqueueLine(before, TerminalLineKind.STDOUT)
                        }
                        val after = line.substring(tokenIndex + token.length).removePrefix(":")
                        val parts = after.split(':', limit = 2)
                        val exitCode = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 0
                        val pwd = parts.getOrNull(1)?.trim().orEmpty()
                        activeToken = null
                        _uiState.update { state ->
                            state.copy(
                                isRunningCommand = false,
                                currentDir = pwd.ifBlank { state.currentDir },
                                lastExitCode = exitCode,
                            )
                        }
                        if (exitCode != 0) {
                            enqueueLine(
                                text = ksuApp.getString(R.string.terminal_exit_code, exitCode),
                                kind = TerminalLineKind.EXIT_ERROR,
                            )
                        }
                        continue
                    }
                }
                enqueueLine(line, TerminalLineKind.STDOUT)
            }
        } catch (_: CancellationException) {
            return@launch
        } catch (_: Throwable) {
            // Stream closed due to teardown or exit.
        }

        if (generation == sessionGeneration.get()) {
            val exitCode = runCatching {
                if (process.waitFor(300, TimeUnit.MILLISECONDS)) process.exitValue() else -1
            }.getOrDefault(-1)
            enqueueLine(
                text = ksuApp.getString(R.string.terminal_session_exited, exitCode),
                kind = TerminalLineKind.SYSTEM,
            )
            sessionMutex.withLock {
                if (generation == sessionGeneration.get()) {
                    val wantRoot = _uiState.value.isRootEnabled
                    val targetDir = if (wantRoot) _uiState.value.currentDir.ifBlank { "/" } else ksuApp.filesDir.absolutePath
                    startSessionInternal(
                        wantRoot = wantRoot,
                        reason = StartReason.SILENT_RECOVERY,
                        preferredDir = targetDir,
                    )
                }
            }
        }
    }

    private fun launchStderrReader(
        generation: Long,
        process: Process,
    ): Job = viewModelScope.launch(Dispatchers.IO) {
        try {
            BufferedReader(InputStreamReader(process.errorStream, Charsets.UTF_8)).use { reader ->
                while (isActive && generation == sessionGeneration.get()) {
                    val line = reader.readLine() ?: break
                    if (generation != sessionGeneration.get()) break
                    enqueueLine(line, TerminalLineKind.STDERR)
                }
            }
        } catch (_: CancellationException) {
            // Normal teardown.
        } catch (_: Throwable) {
            // Stream closed.
        }
    }

    fun runCommand(rawInput: String) {
        val cmd = rawInput.trim('\r', '\n')
        val state = _uiState.value
        if (state.isSwitchingShell) return

        if (state.isRunningCommand) {
            val session = currentSession ?: return
            enqueueLine(cmd, TerminalLineKind.STDOUT, isRoot = session.isRoot)
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    synchronized(writeLock) {
                        session.writer.write(cmd)
                        session.writer.write("\n")
                        session.writer.flush()
                    }
                }
            }
            return
        }

        if (cmd.isBlank()) return

        synchronized(historyLock) {
            if (commandHistory.lastOrNull() != cmd) {
                commandHistory.add(cmd)
                if (commandHistory.size > MAX_HISTORY) {
                    commandHistory.removeAt(0)
                }
            }
            historyCursor = -1
            draftInput = ""
            _uiState.update { it.copy(historyCount = commandHistory.size) }
        }

        if (cmd.trim() == "clear") {
            clearOutput()
            return
        }

        val session = currentSession ?: return
        enqueueLine(
            text = cmd,
            kind = TerminalLineKind.COMMAND,
            isRoot = session.isRoot,
            promptDir = state.currentDir,
        )

        val token = "__WAGURI_DONE_${UUID.randomUUID().toString().replace("-", "")}__"
        activeToken = token
        _uiState.update { it.copy(isRunningCommand = true) }

        val wrapped = buildString {
            append(cmd)
            append('\n')
            append("__w_rc=${'$'}?\n")
            append("printf '%s:%s:%s\\n' '")
            append(token)
            append("' \"${'$'}__w_rc\" \"${'$'}PWD\"\n")
        }

        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                synchronized(writeLock) {
                    session.writer.write(wrapped)
                    session.writer.flush()
                }
                true
            }.getOrDefault(false)
            if (!ok && activeToken == token) {
                activeToken = null
                _uiState.update { it.copy(isRunningCommand = false) }
            }
        }
    }

    fun clearOutput() {
        synchronized(pendingLock) {
            pendingLines.clear()
            retainedLines.clear()
        }
        _uiState.update { it.copy(lines = emptyList()) }
    }

    fun historyPrev(currentInput: String): String = synchronized(historyLock) {
        if (commandHistory.isEmpty()) return currentInput
        if (historyCursor == -1) {
            draftInput = currentInput
            historyCursor = commandHistory.lastIndex
        } else if (historyCursor > 0) {
            historyCursor--
        }
        commandHistory[historyCursor]
    }

    fun historyNext(): String = synchronized(historyLock) {
        if (commandHistory.isEmpty() || historyCursor == -1) return draftInput
        return if (historyCursor < commandHistory.lastIndex) {
            historyCursor++
            commandHistory[historyCursor]
        } else {
            historyCursor = -1
            draftInput
        }
    }

    fun buildCopyText(): String {
        val snapshot = synchronized(pendingLock) { retainedLines.toList() }
        return snapshot.joinToString("\n") { line ->
            when (line.kind) {
                TerminalLineKind.COMMAND -> {
                    val prompt = if (line.isRoot) "# " else "$ "
                    "$prompt${line.text}"
                }
                else -> stripAnsi(line.text)
            }
        }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private suspend fun closeSession(session: TerminalSession?) {
        session ?: return
        withContext(Dispatchers.IO) {
            killProcessTree(session.shellPid, session.isRoot)
            runCatching { session.writer.close() }
            runCatching { session.process.destroyForcibly() }
            session.stdoutJob.cancel()
            session.stderrJob.cancel()
        }
    }

    private fun killProcessTree(pid: Long, isRoot: Boolean) {
        if (pid <= 0L) return
        val cmd = "pkill -KILL -P $pid 2>/dev/null; kill -KILL $pid 2>/dev/null"
        runCatching {
            if (isRoot) {
                ShellUtils.fastCmdResult(getRootShell(), cmd)
            } else {
                val p = ProcessBuilder("/system/bin/sh", "-c", cmd).start()
                p.waitFor(400, TimeUnit.MILLISECONDS)
                p.destroyForcibly()
            }
        }
    }

    override fun onCleared() {
        val session = currentSession
        currentSession = null
        sessionGeneration.incrementAndGet()
        if (session != null) {
            Thread {
                killProcessTree(session.shellPid, session.isRoot)
                runCatching { session.writer.close() }
                runCatching { session.process.destroyForcibly() }
            }.start()
            session.stdoutJob.cancel()
            session.stderrJob.cancel()
        }
        flushSignal.close()
        super.onCleared()
    }

    private companion object {
        const val MAX_LINES = 2000
        const val MAX_HISTORY = 100
        const val FLUSH_INTERVAL_MS = 24L
        const val HANDSHAKE_TIMEOUT_MS = 3500L
        const val HANDSHAKE_PREFIX = "__WAGURI_INIT__"
    }
}
