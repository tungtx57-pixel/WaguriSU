package com.sukisu.nova.ui.component.avatar

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch as MaterialSwitch
import androidx.compose.material3.Text as MaterialText
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.sukisu.nova.R
import com.sukisu.nova.data.repository.SettingsRepositoryImpl
import com.sukisu.nova.ui.LocalUiMode
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import com.sukisu.nova.ui.util.AvatarFetchResult
import com.sukisu.nova.ui.util.TelegramAvatarFetcher
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AvatarPickerDialog(
    show: Boolean,
    avatarUpdatedAt: Long,
    avatarIconHidden: Boolean,
    initialTelegramUsername: String,
    onDismiss: () -> Unit,
    onAvatarChanged: (Long) -> Unit,
    onAvatarIconHiddenChange: (Boolean) -> Unit,
    onTelegramUsernameSaved: (String) -> Unit,
) {
    if (!show) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isMiuix = LocalUiMode.current.isMiuixFamily

    var telegramInput by rememberSaveable(show, initialTelegramUsername) {
        mutableStateOf(initialTelegramUsername)
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var currentUpdatedAt by remember(avatarUpdatedAt) { mutableStateOf(avatarUpdatedAt) }

    val avatarFile = remember(context, currentUpdatedAt) {
        TelegramAvatarFetcher.avatarFile(context)
    }
    val hasCustomAvatar = avatarFile.isFile && avatarFile.length() > 0L

    fun persistAvatarUpdate(timestamp: Long, username: String? = null) {
        val repo = SettingsRepositoryImpl()
        repo.customAvatarUpdatedAt = timestamp
        if (username != null) {
            repo.telegramAvatarUsername = username.trim()
            onTelegramUsernameSaved(username.trim())
        }
        currentUpdatedAt = timestamp
        onAvatarChanged(timestamp)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isLoading = true
        errorMessage = null
        statusMessage = null
        scope.launch {
            when (val result = TelegramAvatarFetcher.saveFromGalleryUri(context, uri)) {
                is AvatarFetchResult.Success -> {
                    persistAvatarUpdate(result.updatedAt, "")
                    statusMessage = context.getString(R.string.avatar_updated_success)
                }
                is AvatarFetchResult.Error -> {
                    errorMessage = context.getString(result.messageRes)
                }
            }
            isLoading = false
        }
    }

    fun fetchTelegram() {
        val trimmed = telegramInput.trim()
        if (trimmed.isEmpty() || isLoading) return
        isLoading = true
        errorMessage = null
        statusMessage = null
        scope.launch {
            when (val result = TelegramAvatarFetcher.fetchFromTelegram(context, trimmed)) {
                is AvatarFetchResult.Success -> {
                    persistAvatarUpdate(result.updatedAt, trimmed)
                    statusMessage = context.getString(R.string.avatar_updated_success)
                }
                is AvatarFetchResult.Error -> {
                    errorMessage = buildString {
                        append(context.getString(result.messageRes))
                        if (!result.detail.isNullOrBlank()) {
                            append(": ")
                            append(result.detail)
                        }
                    }
                }
            }
            isLoading = false
        }
    }

    fun removeAvatar() {
        TelegramAvatarFetcher.removeAvatar(context)
        errorMessage = null
        statusMessage = context.getString(R.string.avatar_removed_success)
        persistAvatarUpdate(System.currentTimeMillis(), "")
    }

    val title = stringResource(R.string.avatar_dialog_title)
    val summary = stringResource(R.string.avatar_dialog_summary)
    val galleryLabel = stringResource(R.string.avatar_choose_gallery)
    val telegramHint = stringResource(R.string.avatar_telegram_hint)
    val fetchLabel = stringResource(R.string.avatar_use_telegram)
    val loadingLabel = stringResource(R.string.avatar_downloading)
    val removeLabel = stringResource(R.string.avatar_remove)
    val hideLabel = stringResource(R.string.avatar_hide_icon)
    val closeLabel = stringResource(R.string.close)

    val previewBox: @Composable () -> Unit = {
        val shape = RoundedCornerShape(16.dp)
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(shape)
                .background(
                    if (isMiuix) MiuixTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                )
                .border(
                    width = 0.75.dp,
                    color = if (isMiuix) MiuixTheme.colorScheme.outline.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (hasCustomAvatar) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(avatarFile)
                        .memoryCacheKey("home-avatar-$currentUpdatedAt")
                        .diskCacheKey("home-avatar-$currentUpdatedAt")
                        .crossfade(true)
                        .build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    if (isMiuix) {
        val textFieldState = rememberControlledTextFieldState(telegramInput) { telegramInput = it }
        OverlayDialog(
            show = true,
            title = title,
            summary = summary,
            onDismissRequest = onDismiss,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    previewBox()
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (hasCustomAvatar) {
                                initialTelegramUsername.ifBlank { stringResource(R.string.avatar_custom_active) }
                            } else {
                                stringResource(R.string.avatar_default_active)
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        TextButton(
                            text = galleryLabel,
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isLoading,
                        )
                    }
                }

                TextField(
                    state = textFieldState,
                    label = telegramHint,
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        InfiniteProgressIndicator(modifier = Modifier.size(18.dp))
                        Text(
                            text = loadingLabel,
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.error,
                    )
                }

                statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }

                TextButton(
                    text = fetchLabel,
                    onClick = ::fetchTelegram,
                    enabled = telegramInput.isNotBlank() && !isLoading,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (hasCustomAvatar) {
                    TextButton(
                        text = removeLabel,
                        onClick = ::removeAvatar,
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = hideLabel,
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = avatarIconHidden,
                        onCheckedChange = { hidden ->
                            SettingsRepositoryImpl().avatarIconHidden = hidden
                            onAvatarIconHiddenChange(hidden)
                        },
                    )
                }

                TextButton(
                    text = closeLabel,
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { MaterialText(title) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MaterialText(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        previewBox()
                        OutlinedButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            enabled = !isLoading,
                            modifier = Modifier.weight(1f),
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp),
                            )
                            MaterialText(galleryLabel)
                        }
                    }

                    OutlinedTextField(
                        value = telegramInput,
                        onValueChange = { telegramInput = it },
                        label = { MaterialText(telegramHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (isLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            MaterialText(
                                text = loadingLabel,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    errorMessage?.let { msg ->
                        MaterialText(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    statusMessage?.let { msg ->
                        MaterialText(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = ::fetchTelegram,
                            enabled = telegramInput.isNotBlank() && !isLoading,
                            modifier = Modifier.weight(1f),
                        ) {
                            MaterialText(fetchLabel)
                        }
                        if (hasCustomAvatar) {
                            OutlinedButton(
                                onClick = ::removeAvatar,
                                enabled = !isLoading,
                            ) {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = removeLabel,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MaterialText(
                            text = hideLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        MaterialSwitch(
                            checked = avatarIconHidden,
                            onCheckedChange = { hidden ->
                                SettingsRepositoryImpl().avatarIconHidden = hidden
                                onAvatarIconHiddenChange(hidden)
                            },
                        )
                    }
                }
            },
            confirmButton = {
                MaterialTextButton(onClick = onDismiss) {
                    MaterialText(closeLabel)
                }
            },
        )
    }
}
