package com.sukisu.nova.ui.screen.umountmanager

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.system.OsConstants
import com.sukisu.nova.Natives
import com.sukisu.nova.R
import com.sukisu.nova.data.repository.SuperUserRepositoryImpl
import com.sukisu.nova.ui.LocalUiMode
import com.sukisu.nova.ui.UiMode
import com.sukisu.nova.ui.component.dialog.ConfirmResult
import com.sukisu.nova.ui.component.dialog.rememberConfirmDialog
import com.sukisu.nova.ui.navigation3.LocalNavigator
import com.sukisu.nova.ui.util.addUmountPath
import com.sukisu.nova.ui.util.applyUmountConfigToKernel
import com.sukisu.nova.ui.util.clearCustomUmountPaths
import com.sukisu.nova.ui.util.execKsud
import com.sukisu.nova.ui.util.getFeatureStatus
import com.sukisu.nova.ui.util.listUmountPaths
import com.sukisu.nova.ui.util.removeUmountPath
import com.sukisu.nova.ui.util.saveUmountConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun UmountManagerScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val confirmDialog = rememberConfirmDialog()

    var pathList by remember { mutableStateOf<List<UmountPathEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pkgDataHideSupported by remember { mutableStateOf(false) }
    var pkgDataHideEnabled by remember { mutableStateOf(false) }
    var rootApps by remember { mutableStateOf<List<RootAppEntry>>(emptyList()) }
    var isLoadingRootApps by remember { mutableStateOf(false) }

    val confirmActionText = stringResource(R.string.confirm_action)
    val umountPathRemovedText = stringResource(R.string.umount_path_removed)
    val confirmClearCustomPathsText = stringResource(R.string.confirm_clear_custom_paths)
    val customPathsClearedText = stringResource(R.string.custom_paths_cleared)
    val operationFailedText = stringResource(R.string.operation_failed)
    val configAppliedText = stringResource(R.string.config_applied)
    val umountPathAddedText = stringResource(R.string.umount_path_added)
    val confirmDelete = stringResource(R.string.confirm_delete)
    val pkgDataHideRebootText = stringResource(R.string.settings_mount_hide_reboot_required)
    val pkgDataHideFailedFmt = stringResource(R.string.settings_mount_hide_failed)

    fun loadPaths() {
        scope.launch(Dispatchers.IO) {
            isLoading = true
            val result = listUmountPaths()
            val entries = parseUmountPaths(result)
            val status = getFeatureStatus("pkgdata_hide")
            val pkgEnabled = Natives.isPkgDataHideEnabled()
            withContext(Dispatchers.Main) {
                pathList = entries
                pkgDataHideSupported = status == "supported"
                pkgDataHideEnabled = pkgEnabled
                isLoading = false
            }
        }
    }

    fun loadRootApps() {
        scope.launch(Dispatchers.IO) {
            isLoadingRootApps = true
            val apps = SuperUserRepositoryImpl().getAppList().getOrNull()?.suApps.orEmpty()
                .filter { it.allowSu && !it.isWebViewZygote }
                .map { RootAppEntry(it.label.ifBlank { it.packageName }, it.packageName) }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
            withContext(Dispatchers.Main) {
                rootApps = apps
                isLoadingRootApps = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadPaths()
        loadRootApps()
    }

    val actions = UmountManagerActions(
        onRefresh = {
            loadPaths()
            loadRootApps()
        },
        onAddClick = { showAddDialog = true },
        onAddPath = { path, flags ->
            showAddDialog = false

            scope.launch(Dispatchers.IO) {
                val success = addUmountPath(path, flags)
                if (success) {
                    saveUmountConfig()
                }
                withContext(Dispatchers.Main) {
                    if (success) {
                        Toast.makeText(context, umountPathAddedText, Toast.LENGTH_SHORT).show()
                        loadPaths()
                    } else {
                        Toast.makeText(context, operationFailedText, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        },
        onDismissAddDialog = { showAddDialog = false },
        onDeletePath = { pathEntry ->
            scope.launch {
                if (confirmDialog.awaitConfirm(
                        title = confirmDelete,
                        content = context.getString(R.string.confirm_delete_umount_path, pathEntry.path)
                    ) == ConfirmResult.Confirmed) {
                    scope.launch(Dispatchers.IO) {
                        val success = removeUmountPath(pathEntry.path)
                        withContext(Dispatchers.Main) {
                            if (success) {
                                Toast.makeText(context, umountPathRemovedText, Toast.LENGTH_SHORT).show()
                                loadPaths()
                            } else {
                                Toast.makeText(context, operationFailedText, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        },
        onClearCustomPaths = {
            scope.launch {
                if (confirmDialog.awaitConfirm(
                        title = confirmActionText,
                        content = confirmClearCustomPathsText
                    ) == ConfirmResult.Confirmed) {
                    withContext(Dispatchers.IO) {
                        val success = clearCustomUmountPaths()
                        withContext(Dispatchers.Main) {
                            if (success) {
                                Toast.makeText(context, customPathsClearedText, Toast.LENGTH_SHORT).show()
                                loadPaths()
                            } else {
                                Toast.makeText(context, operationFailedText, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        },
        onApplyConfig = {
            scope.launch(Dispatchers.IO) {
                val success = applyUmountConfigToKernel()
                withContext(Dispatchers.Main) {
                    if (success) {
                        Toast.makeText(context, configAppliedText, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, operationFailedText, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        },
        onTogglePkgDataHide = { enabled ->
            scope.launch(Dispatchers.IO) {
                val result = Natives.setPkgDataHideEnabled(enabled)
                if (result == 0) {
                    execKsud("feature save", true)
                }
                withContext(Dispatchers.Main) {
                    if (result == 0) {
                        pkgDataHideEnabled = enabled
                    } else if (result == -OsConstants.EAGAIN) {
                        pkgDataHideEnabled = enabled
                        Toast.makeText(context, pkgDataHideRebootText, Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(
                            context,
                            pkgDataHideFailedFmt.format(result),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        },
        onBack = { navigator.pop() }
    )

    val state = UmountManagerUiState(
        pathList = pathList,
        isLoading = isLoading,
        showAddDialog = showAddDialog,
        pkgDataHideSupported = pkgDataHideSupported,
        pkgDataHideEnabled = pkgDataHideEnabled,
        rootApps = rootApps,
        isLoadingRootApps = isLoadingRootApps
    )

    when (LocalUiMode.current) {
        UiMode.Miuix, UiMode.KaoriosMiuix -> UmountManagerMiuix(
            state = state,
            actions = actions
        )
        UiMode.Material -> UmountManagerMaterial(
            state = state,
            actions = actions
        )
    }
}
