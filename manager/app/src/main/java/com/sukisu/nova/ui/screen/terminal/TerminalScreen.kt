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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sukisu.nova.ui.navigation3.LocalNavigator
import com.sukisu.nova.ui.screen.filemanager.MtTerminal
import com.sukisu.nova.ui.viewmodel.FileManagerViewModel

private class ShellTab(val id: Int, val dir: String, val root: Boolean?) : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

// Each shell retains its own PTY, emulator and input queue until explicitly closed.
internal class TerminalSessions(dir: String, root: Boolean?) : ViewModel() {
    private var nextId = 1
    private val tabs = mutableStateListOf(ShellTab(nextId, dir, root))
    private var current by mutableStateOf(tabs.first())

    val owner: ViewModelStoreOwner get() = current
    val selectedId get() = current.id
    val ids get() = tabs.map { it.id }

    fun createSession() = FileManagerViewModel(current.dir, current.root)

    fun open(dir: String, root: Boolean) {
        current = ShellTab(++nextId, dir, root).also { tabs.add(it) }
    }

    fun select(id: Int) {
        current = tabs.first { it.id == id }
    }

    fun close(): Boolean {
        val old = current
        tabs.remove(old)
        if (tabs.isNotEmpty()) current = tabs.last()
        old.viewModelStore.clear()
        return tabs.isEmpty()
    }

    override fun onCleared() {
        tabs.forEach { it.viewModelStore.clear() }
        super.onCleared()
    }
}

@Composable
fun TerminalScreen(initialDir: String? = null, asRoot: Boolean? = null) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val sessions = viewModel<TerminalSessions> { TerminalSessions(initialDir.orEmpty(), asRoot) }
    if (sessions.ids.isEmpty()) return
    key(sessions.selectedId) {
        val session = viewModel<FileManagerViewModel>(viewModelStoreOwner = sessions.owner) {
            sessions.createSession()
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
            MtTerminal(state, session, WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding(), sessions) {
                if (sessions.close()) navigator.pop()
            }
        }
    }
}
