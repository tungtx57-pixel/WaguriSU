package com.sukisu.nova.ui.screen.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sukisu.nova.R
import com.sukisu.nova.ui.LocalUiMode
import com.sukisu.nova.ui.UiMode
import com.sukisu.nova.ui.navigation3.LocalNavigator
import com.sukisu.nova.ui.viewmodel.TerminalViewModel

@Composable
fun TerminalScreen(
    initialDir: String? = null,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = viewModel<TerminalViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialDir) {
        viewModel.ensureStarted(initialDir)
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        viewModel.consumeToast()
    }

    val copyToClipboard: (String, Int) -> Unit = { text, toastRes ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("WaguriSU Terminal", text))
        Toast.makeText(context, toastRes, Toast.LENGTH_SHORT).show()
    }

    val actions = TerminalActions(
        onBack = { navigator.pop() },
        onToggleRoot = viewModel::setRootEnabled,
        onRunCommand = viewModel::runCommand,
        onInterrupt = viewModel::interrupt,
        onClear = viewModel::clearOutput,
        onRestartSession = viewModel::restartSession,
        onCopyOutput = {
            val content = viewModel.buildCopyText()
            if (content.isBlank()) {
                Toast.makeText(context, R.string.terminal_nothing_to_copy, Toast.LENGTH_SHORT).show()
            } else {
                copyToClipboard(content, R.string.terminal_copied)
            }
        },
        onCopyLine = { line ->
            if (line.isNotBlank()) {
                copyToClipboard(line, R.string.terminal_line_copied)
            }
        },
        onHistoryPrev = viewModel::historyPrev,
        onHistoryNext = viewModel::historyNext,
    )

    when (LocalUiMode.current) {
        UiMode.KaoriosMiuix -> TerminalScreenKaoriosMiuix(state = state, actions = actions)
        UiMode.Miuix -> TerminalScreenMiuix(state = state, actions = actions)
        UiMode.Material -> TerminalScreenMaterial(state = state, actions = actions)
    }
}
