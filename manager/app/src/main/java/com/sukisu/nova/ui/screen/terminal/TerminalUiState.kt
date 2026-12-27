package com.sukisu.nova.ui.screen.terminal

import androidx.compose.runtime.Immutable

enum class TerminalLineKind {
    COMMAND,
    STDOUT,
    STDERR,
    SYSTEM,
    EXIT_ERROR,
}

@Immutable
data class TerminalLine(
    val id: Long,
    val text: String,
    val kind: TerminalLineKind,
    val isRoot: Boolean = false,
    val promptDir: String? = null,
)

@Immutable
data class TerminalUiState(
    val lines: List<TerminalLine> = emptyList(),
    val isRootEnabled: Boolean = false,
    val isSwitchingShell: Boolean = false,
    val isRunningCommand: Boolean = false,
    val currentDir: String = "/",
    val shellUser: String = "shell",
    val shellUid: Int = -1,
    val lastExitCode: Int? = null,
    val historyCount: Int = 0,
    val toastMessage: String? = null,
)

@Immutable
data class TerminalActions(
    val onBack: () -> Unit,
    val onToggleRoot: (Boolean) -> Unit,
    val onRunCommand: (String) -> Unit,
    val onInterrupt: () -> Unit,
    val onClear: () -> Unit,
    val onRestartSession: () -> Unit,
    val onCopyOutput: () -> Unit,
    val onCopyLine: (String) -> Unit,
    val onHistoryPrev: (String) -> String,
    val onHistoryNext: () -> String,
)
