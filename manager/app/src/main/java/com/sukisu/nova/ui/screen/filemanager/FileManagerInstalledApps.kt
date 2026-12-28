package com.sukisu.nova.ui.screen.filemanager

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.AppIconImage
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FileManagerInstalledAppsOverlay(
    apps: List<InstalledAppEntry>,
    isLoading: Boolean,
    theme: FileManagerTheme,
    topPadding: Dp,
    onRefresh: () -> Unit,
    onSelectApp: (InstalledAppEntry) -> Unit,
    onClose: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = User, 1 = System
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val userApps = remember(apps) { apps.filter { !it.isSystem } }
    val systemApps = remember(apps) { apps.filter { it.isSystem } }
    val displayed = remember(userApps, systemApps, selectedTab, searchQuery) {
        val base = if (selectedTab == 0) userApps else systemApps
        val q = searchQuery.trim()
        if (q.isEmpty()) base
        else base.filter { it.appName.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true) }
    }

    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.captionBar)
    val overlayBackground = if (theme.surfaceColor == Color.Transparent) {
        if (theme.isDark) Color.Black.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.78f)
    } else {
        theme.surfaceColor
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(overlayBackground)
            .padding(top = topPadding)
            .windowInsetsPadding(bottomInsets),
    ) {
        // MT Installed Apps Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.cardColor)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = theme.onSurface,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = {
                        if (searchOpen) {
                            searchOpen = false
                            searchQuery = ""
                        } else {
                            onClose()
                        }
                    })
                    .padding(6.dp),
            )
            if (searchOpen) {
                val queryState = rememberControlledTextFieldState(searchQuery) { searchQuery = it }
                Box(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        state = queryState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = TextStyle(color = theme.onSurface, fontSize = 15.sp),
                        cursorBrush = SolidColor(theme.accentColor),
                        modifier = Modifier.fillMaxWidth(),
                        decorator = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text(stringResource(R.string.fm_extract_apps_hint), color = theme.onSurfaceVariant, fontSize = 14.sp)
                            }
                            inner()
                        },
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = theme.onSurfaceVariant,
                    modifier = Modifier
                        .size(30.dp)
                        .clickable { searchQuery = "" }
                        .padding(5.dp),
                )
            } else {
                Text(
                    text = stringResource(R.string.fm_extract_apps),
                    color = theme.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = theme.onSurface,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { searchOpen = true }
                        .padding(6.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = theme.onSurface,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onRefresh)
                        .padding(6.dp),
                )
            }
        }

        // Tabs: USER APP | SYSTEM APP
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.cardColor),
        ) {
            listOf(
                0 to "${stringResource(R.string.fm_apps_user_tab)} (${userApps.size})",
                1 to "${stringResource(R.string.fm_apps_system_tab)} (${systemApps.size})",
            ).forEach { (idx, label) ->
                val active = selectedTab == idx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTab = idx },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = label,
                        color = if (active) theme.accentColor else theme.onSurfaceVariant,
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .background(if (active) theme.accentColor else Color.Transparent),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor)

        when {
            isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp, color = theme.accentColor)
            }
            displayed.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.fm_apps_no_match), color = theme.onSurfaceVariant, fontSize = 13.5.sp)
            }
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(displayed, key = { "${it.packageName}:${it.uid}" }) { app ->
                    InstalledAppRow(app = app, theme = theme, onClick = { onSelectApp(app) })
                    HorizontalDivider(thickness = 0.4.dp, color = theme.borderColor.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun InstalledAppIcon(
    app: InstalledAppEntry,
    size: Dp,
) {
    val appInfo = app.applicationInfo
    if (appInfo != null) {
        AppIconImage(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp)),
            applicationInfo = appInfo,
            label = app.appName,
        )
    } else {
        val context = LocalContext.current
        val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = "${app.packageName}:${app.apkPath}") {
            value = withContext(Dispatchers.IO) {
                ApkIconCache.getApkFileIcon(context, app.apkPath)
                    ?: ApkIconCache.getAppIcon(context, app.packageName)
            }
        }
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap!!,
                contentDescription = app.appName,
                modifier = Modifier
                    .size(size)
                    .clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Android,
                contentDescription = null,
                tint = Color(0xFF3FB950),
                modifier = Modifier
                    .size(size)
                    .padding((size / 10).coerceAtLeast(2.dp)),
            )
        }
    }
}

@Composable
private fun InstalledAppRow(
    app: InstalledAppEntry,
    theme: FileManagerTheme,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InstalledAppIcon(app = app, size = 40.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = app.appName,
                color = theme.onSurface,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.packageName,
                color = theme.onSurfaceVariant,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val rawVersion = app.versionName.ifBlank { app.versionCode.toString() }
                val displayVersion = "v${rawVersion.trimStart('v', 'V')}"
                Text(
                    text = "$displayVersion · ${FileSystemEngine.formatShortSize(app.apkSize)}",
                    color = theme.onSurfaceVariant.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                )
                if (app.splitSize > 0L) {
                    Text(
                        text = "SPLIT+${FileSystemEngine.formatShortSize(app.splitSize)}",
                        color = theme.accentColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(theme.accentColor.copy(alpha = if (theme.isDark) 0.24f else 0.16f))
                            .border(0.5.dp, theme.accentColor.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun FmInstalledAppDetailDialog(
    app: InstalledAppEntry,
    theme: FileManagerTheme,
    onDismiss: () -> Unit,
    onJumpToPath: (String) -> Unit,
    onExtractApk: (InstalledAppEntry) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var moreExpanded by remember { mutableStateOf(false) }

    FmAlertDialog(
        theme = theme,
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InstalledAppIcon(app = app, size = 36.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.appName, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.packageName, fontSize = 11.sp, color = theme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppMetaRow(
                    leftLabel = stringResource(R.string.fm_apk_version),
                    leftValue = "${app.versionName.ifBlank { "—" }} (${app.versionCode})",
                    rightLabel = stringResource(R.string.fm_apk_sdk),
                    rightValue = "${app.minSdk}/${app.targetSdk}",
                    theme = theme,
                )
                AppMetaRow(
                    leftLabel = stringResource(R.string.fm_apps_uid),
                    leftValue = app.uid.toString(),
                    rightLabel = stringResource(R.string.fm_prop_size),
                    rightValue = buildString {
                        append(FileSystemEngine.formatShortSize(app.apkSize))
                        if (app.splitSize > 0L) append(" +${FileSystemEngine.formatShortSize(app.splitSize)}")
                    },
                    theme = theme,
                )
                AppMetaRow(
                    leftLabel = stringResource(R.string.fm_apps_first_install),
                    leftValue = FileSystemEngine.formatShortTimestamp(app.firstInstallTime),
                    rightLabel = stringResource(R.string.fm_apps_last_update),
                    rightValue = FileSystemEngine.formatShortTimestamp(app.lastUpdateTime),
                    theme = theme,
                )
                HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor, modifier = Modifier.padding(vertical = 2.dp))
                AppPathLinkRow(stringResource(R.string.fm_apps_data_dir1), app.dataDir1, theme) { onJumpToPath(app.dataDir1) }
                AppPathLinkRow(stringResource(R.string.fm_apps_data_dir2), app.dataDir2, theme) { onJumpToPath(app.dataDir2) }
                AppPathLinkRow(stringResource(R.string.fm_apps_obb_dir), app.obbDir, theme) { onJumpToPath(app.obbDir) }
                AppPathLinkRow(stringResource(R.string.fm_apps_apk_path), app.apkPath, theme) {
                    onJumpToPath(FileSystemEngine.parentOf(app.apkPath))
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                FmDialogTextButton(stringResource(R.string.close), theme.onSurfaceVariant, onClick = onDismiss)
                FmDialogTextButton(stringResource(R.string.fm_apps_extract_btn), theme.accentColor) {
                    onDismiss()
                    onExtractApk(app)
                }
            }
        },
        dismissButton = {
            Box {
                FmDialogTextButton(stringResource(R.string.fm_apps_more), theme.onSurfaceVariant) {
                    moreExpanded = true
                }
                DropdownMenu(
                    expanded = moreExpanded,
                    onDismissRequest = { moreExpanded = false },
                    containerColor = theme.dialogColor,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.fm_apps_open_app), color = theme.onSurface) },
                        onClick = {
                            moreExpanded = false
                            scope.launch(Dispatchers.IO) {
                                ApkInspector.launchApp(context, app.packageName)
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.fm_apps_app_settings), color = theme.onSurface) },
                        onClick = {
                            moreExpanded = false
                            runCatching {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", app.packageName, null)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.fm_apps_copy_pkg), color = theme.onSurface) },
                        onClick = {
                            moreExpanded = false
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("package", app.packageName))
                            Toast.makeText(context, R.string.fm_apps_pkg_copied, Toast.LENGTH_SHORT).show()
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun AppMetaRow(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    theme: FileManagerTheme,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(leftLabel, fontSize = 10.sp, color = theme.onSurfaceVariant)
            Text(leftValue, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, color = theme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(rightLabel, fontSize = 10.sp, color = theme.onSurfaceVariant)
            Text(rightValue, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, color = theme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AppPathLinkRow(
    label: String,
    path: String,
    theme: FileManagerTheme,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 2.dp),
    ) {
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = theme.onSurfaceVariant)
        Text(
            text = path,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Monospace,
            color = theme.accentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
