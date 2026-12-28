package com.sukisu.nova.ui.screen.terminal

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sukisu.nova.ui.navigation3.LocalNavigator
import com.sukisu.nova.ui.screen.filemanager.MtTerminal
import com.sukisu.nova.ui.viewmodel.FileManagerViewModel

@Composable
fun TerminalScreen(initialDir: String? = null) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val session = viewModel<FileManagerViewModel>(key = "standalone-terminal") {
        FileManagerViewModel(terminalDir = initialDir.orEmpty())
    }
    val state by session.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.toastMessage) {
        val message = state.toastMessage ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        session.consumeToast()
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        MtTerminal(state, session, WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()) {
            session.closeScriptRunner()
            navigator.pop()
        }
    }
}
