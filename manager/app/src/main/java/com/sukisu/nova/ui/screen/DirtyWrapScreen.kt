package com.sukisu.nova.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.sukisu.nova.R
import com.sukisu.nova.RootlessRuntime
import com.sukisu.nova.data.shizuku.ShizukuStatus
import com.sukisu.nova.ui.component.rootless.AppBackButton
import com.sukisu.nova.ui.component.rootless.SegmentedColumn
import com.sukisu.nova.ui.component.rootless.SettingsBaseWidget
import com.sukisu.nova.ui.component.rootless.WarningCard
import com.sukisu.nova.ui.navigation3.LocalNavigator

/**
 * DirtyWrap (CVE-2026-145930) one-click root: kTLS page-cache write + DWRoot
 * chain + WaguriSU ksud late-load, temporary until the next reboot. Requires
 * Shizuku.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirtyWrapScreen() {
    val repository = RootlessRuntime.dirtyWrapRepository
    val navigator = LocalNavigator.current
    val state by repository.state.collectAsState()

    LaunchedEffect(Unit) { repository.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.dirtywrap_page_title)) },
                navigationIcon = {
                    AppBackButton(onClick = { navigator.pop() })
                },
                windowInsets = TopAppBarDefaults.windowInsets.add(WindowInsets(left = 12.dp)),
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WarningCard(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.errorContainer,
                message = stringResource(R.string.dirtywrap_warning_body),
            )

            SegmentedColumn(title = stringResource(R.string.dirtywrap_section_device)) {
                item {
                    SettingsBaseWidget(
                        icon = Icons.Filled.Info,
                        iconSize = 18.dp,
                        title = stringResource(R.string.dirtywrap_device_model),
                        description = state.deviceModel.ifBlank { "-" },
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.Filled.Info,
                        iconSize = 18.dp,
                        title = stringResource(R.string.dirtywrap_device_kernel),
                        description = state.kernelRelease.ifBlank { "-" },
                    )
                }
                item {
                    SettingsBaseWidget(
                        icon = Icons.Filled.Info,
                        iconSize = 18.dp,
                        title = stringResource(R.string.dirtywrap_device_chain),
                        description = state.chain ?: stringResource(R.string.dirtywrap_unsupported_short),
                    )
                }
            }

            val supportNote = state.supportNote
            if (state.chain == null && supportNote != null) {
                WarningCard(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.errorContainer,
                    message = supportNote,
                )
            }

            SegmentedColumn(title = stringResource(R.string.dirtywrap_section_shizuku)) {
                item {
                    val shizukuText = when (state.shizukuStatus) {
                        ShizukuStatus.READY -> stringResource(R.string.dirtywrap_shizuku_ready)
                        ShizukuStatus.PERMISSION_REQUIRED ->
                            stringResource(R.string.dirtywrap_shizuku_permission_required)
                        ShizukuStatus.NOT_RUNNING -> stringResource(R.string.dirtywrap_shizuku_not_running)
                    }
                    SettingsBaseWidget(
                        icon = Icons.Rounded.Block,
                        iconSize = 18.dp,
                        title = stringResource(R.string.dirtywrap_section_shizuku),
                        description = shizukuText,
                        onClick = {
                            if (state.shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED) {
                                repository.requestShizukuPermission()
                            } else {
                                repository.refresh()
                            }
                        },
                    )
                }
            }

            Button(
                onClick = { repository.run() },
                enabled = state.chain != null &&
                    state.shizukuStatus == ShizukuStatus.READY &&
                    !state.running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (state.running) R.string.dirtywrap_running else R.string.dirtywrap_start,
                    ),
                )
            }

            val exitCode = state.exitCode
            if (state.finished && exitCode != null) {
                WarningCard(
                    modifier = Modifier.fillMaxWidth(),
                    color = if (state.success) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    message = if (state.success) {
                        stringResource(R.string.dirtywrap_success) + " " + stringResource(R.string.dirtywrap_reboot_hint)
                    } else {
                        stringResource(R.string.dirtywrap_failed, exitCode)
                    },
                )
            }

            SegmentedColumn(title = stringResource(R.string.dirtywrap_section_log)) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .heightIn(min = 120.dp, max = 320.dp)
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            Text(
                                text = if (state.logs.isEmpty()) {
                                    stringResource(R.string.dirtywrap_log_empty)
                                } else {
                                    state.logs.joinToString("\n")
                                },
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TextButton(onClick = { repository.refresh() }) {
                            Text(stringResource(R.string.dirtywrap_refresh))
                        }
                        TextButton(onClick = { repository.clearLog() }) {
                            Text(stringResource(R.string.dirtywrap_clear_log))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
