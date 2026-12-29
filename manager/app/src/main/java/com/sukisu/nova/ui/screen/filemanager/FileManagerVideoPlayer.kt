package com.sukisu.nova.ui.screen.filemanager

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness7
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sukisu.nova.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

private enum class VideoAspectMode(val label: String) {
    FIT("Fit"),
    FILL("Crop"),
    STRETCH("Stretch"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
}

private val PlaybackSpeeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private data class VideoMetadataDetails(
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val mimeType: String = "",
    val bitrateBps: Long = 0L,
)

@Composable
internal fun FileManagerVideoOverlay(
    video: VideoViewerState,
    theme: FileManagerTheme,
    topPadding: Dp,
    onSwitchPlaylistIndex: (Int) -> Unit,
    onOpenExternal: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val lifecycleOwner = LocalLifecycleOwner.current

    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    var isPrepared by remember(video.playFilePath) { mutableStateOf(false) }
    var isPlaying by remember(video.playFilePath) { mutableStateOf(false) }
    var hasError by remember(video.playFilePath) { mutableStateOf(false) }
    var errorDetail by remember(video.playFilePath) { mutableStateOf("") }
    var positionMs by remember(video.playFilePath) { mutableIntStateOf(0) }
    var durationMs by remember(video.playFilePath) { mutableIntStateOf(0) }
    var videoWidth by remember(video.playFilePath) { mutableIntStateOf(0) }
    var videoHeight by remember(video.playFilePath) { mutableIntStateOf(0) }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var metadata by remember(video.playFilePath) { mutableStateOf<VideoMetadataDetails?>(null) }

    var isDraggingSlider by remember { mutableStateOf(false) }
    var sliderDragPosMs by remember { mutableIntStateOf(0) }
    var interactionNonce by remember { mutableIntStateOf(0) }

    // Gesture feedback HUD
    var hudIcon by remember { mutableStateOf<ImageVector?>(null) }
    var hudText by remember { mutableStateOf<String?>(null) }
    var hudToken by remember { mutableIntStateOf(0) }
    var brightnessLevel by remember { mutableFloatStateOf(activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f) }

    val showHud: (ImageVector?, String) -> Unit = { icon, text ->
        hudIcon = icon
        hudText = text
        hudToken++
    }

    // Restore original activity orientation and brightness on exit.
    DisposableEffect(activity) {
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val prevBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = prevOrientation
                val lp = act.window.attributes
                lp.screenBrightness = prevBrightness
                act.window.attributes = lp
            }
        }
    }

    // Load metadata asynchronously for Info dialog.
    LaunchedEffect(showInfoDialog, video.playFilePath) {
        if (showInfoDialog && metadata == null) {
            metadata = withContext(Dispatchers.IO) {
                runCatching {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(video.playFilePath)
                        VideoMetadataDetails(
                            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0,
                            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0,
                            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                            mimeType = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE).orEmpty(),
                            bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L,
                        )
                    } finally {
                        runCatching { retriever.release() }
                    }
                }.getOrDefault(VideoMetadataDetails())
            }
        }
    }

    // Apply aspect ratio transform matrix whenever dimensions or mode change.
    LaunchedEffect(videoWidth, videoHeight, containerSize, aspectMode, textureViewRef) {
        val tv = textureViewRef ?: return@LaunchedEffect
        if (containerSize.width <= 0 || containerSize.height <= 0 || videoWidth <= 0 || videoHeight <= 0) return@LaunchedEffect
        tv.setTransform(computeAspectMatrix(containerSize.width, containerSize.height, videoWidth, videoHeight, aspectMode))
    }

    // Initialize & release MediaPlayer cleanly whenever the video path changes.
    DisposableEffect(video.playFilePath) {
        val mp = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build(),
            )
            setOnPreparedListener { player ->
                durationMs = player.duration.coerceAtLeast(0)
                videoWidth = player.videoWidth
                videoHeight = player.videoHeight
                isPrepared = true
                player.isLooping = isLooping
                player.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                runCatching {
                    val params = player.playbackParams
                    player.playbackParams = params.setSpeed(playbackSpeed)
                }
                player.start()
                isPlaying = true
                interactionNonce++
            }
            setOnVideoSizeChangedListener { _, w, h ->
                if (w > 0 && h > 0) {
                    videoWidth = w
                    videoHeight = h
                }
            }
            setOnCompletionListener {
                if (!isLooping) {
                    isPlaying = false
                    controlsVisible = true
                    if (video.currentIndex + 1 < video.playlist.size) {
                        onSwitchPlaylistIndex(video.currentIndex + 1)
                    }
                }
            }
            setOnErrorListener { _, what, extra ->
                hasError = true
                isPrepared = false
                isPlaying = false
                controlsVisible = true
                errorDetail = "MediaPlayer error ($what / $extra)"
                true
            }
        }
        runCatching {
            mp.setDataSource(video.playFilePath)
            surfaceRef?.let { mp.setSurface(it) }
            mp.prepareAsync()
        }.onFailure { err ->
            hasError = true
            controlsVisible = true
            errorDetail = err.message ?: "Unsupported video"
        }
        mediaPlayer = mp

        onDispose {
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
            if (mediaPlayer === mp) mediaPlayer = null
        }
    }

    // Pause playback automatically when app goes to background.
    DisposableEffect(lifecycleOwner, mediaPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                mediaPlayer?.let { mp ->
                    runCatching {
                        if (mp.isPlaying) {
                            mp.pause()
                            isPlaying = false
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Poll playback position while playing.
    LaunchedEffect(mediaPlayer, isPrepared, isPlaying, isDraggingSlider) {
        while (mediaPlayer != null && isPrepared && isPlaying && !isDraggingSlider) {
            runCatching {
                positionMs = mediaPlayer?.currentPosition?.coerceAtLeast(0) ?: positionMs
            }
            delay(250)
        }
    }

    // Keep screen on only while video is playing.
    LaunchedEffect(textureViewRef, isPlaying) {
        textureViewRef?.keepScreenOn = isPlaying
    }

    // Auto-hide HUD after 3.5s during playback.
    LaunchedEffect(controlsVisible, isPlaying, isDraggingSlider, interactionNonce, isLocked) {
        if (controlsVisible && isPlaying && !isDraggingSlider && !showInfoDialog) {
            delay(3500)
            controlsVisible = false
        }
    }

    // Hide transient gesture HUD after 1.1s.
    LaunchedEffect(hudToken) {
        if (hudToken > 0) {
            delay(1100)
            hudText = null
            hudIcon = null
        }
    }

    val togglePlayPause: () -> Unit = {
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            runCatching {
                if (mp.isPlaying) {
                    mp.pause()
                    isPlaying = false
                    controlsVisible = true
                } else {
                    mp.start()
                    isPlaying = true
                }
                interactionNonce++
            }
        }
    }

    val seekBy: (Int) -> Unit = { deltaMs ->
        val mp = mediaPlayer
        if (mp != null && isPrepared && durationMs > 0) {
            val target = (positionMs + deltaMs).coerceIn(0, durationMs)
            runCatching { mp.seekTo(target) }
            positionMs = target
            val prefix = if (deltaMs >= 0) "+" else ""
            showHud(
                if (deltaMs >= 0) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                "$prefix${deltaMs / 1000}s · ${formatVideoTime(target)}",
            )
            interactionNonce++
        }
    }

    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.captionBar)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it },
    ) {
        // Video TextureView surface
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    textureViewRef = this
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            val surf = Surface(st)
                            surfaceRef = surf
                            mediaPlayer?.setSurface(surf)
                            if (videoWidth > 0 && videoHeight > 0) {
                                setTransform(computeAspectMatrix(width, height, videoWidth, videoHeight, aspectMode))
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {
                            if (videoWidth > 0 && videoHeight > 0) {
                                setTransform(computeAspectMatrix(width, height, videoWidth, videoHeight, aspectMode))
                            }
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            mediaPlayer?.setSurface(null)
                            surfaceRef?.release()
                            surfaceRef = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Gesture layer (tap, double-tap seek, drag brightness/volume/seek)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked, isPrepared, durationMs, containerSize) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            interactionNonce++
                        },
                        onDoubleTap = { offset ->
                            if (isLocked) return@detectTapGestures
                            val w = containerSize.width.toFloat().coerceAtLeast(1f)
                            when {
                                offset.x < w * 0.35f -> seekBy(-10_000)
                                offset.x > w * 0.65f -> seekBy(10_000)
                                else -> togglePlayPause()
                            }
                        },
                    )
                }
                .pointerInput(isLocked, isPrepared, durationMs, containerSize) {
                    if (isLocked) return@pointerInput
                    var mode = 0 // 0=undecided, 1=seek, 2=brightness, 3=volume
                    var startSeekPos = 0
                    var startBright = 0.5f
                    var startVol = 0f
                    var totalDragX = 0f
                    var totalDragY = 0f
                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

                    detectDragGestures(
                        onDragStart = { startOffset ->
                            mode = 0
                            totalDragX = 0f
                            totalDragY = 0f
                            startSeekPos = positionMs
                            startBright = brightnessLevel
                            startVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            totalDragX += dragAmount.x
                            totalDragY += dragAmount.y
                            if (mode == 0 && (abs(totalDragX) > 18f || abs(totalDragY) > 18f)) {
                                mode = if (abs(totalDragX) > abs(totalDragY)) {
                                    1
                                } else if (change.position.x < containerSize.width * 0.5f) {
                                    2
                                } else {
                                    3
                                }
                            }
                            when (mode) {
                                1 -> if (isPrepared && durationMs > 0) {
                                    val frac = totalDragX / containerSize.width.coerceAtLeast(1).toFloat()
                                    val delta = (frac * 90_000f).toInt()
                                    val target = (startSeekPos + delta).coerceIn(0, durationMs)
                                    isDraggingSlider = true
                                    sliderDragPosMs = target
                                    val sign = if (delta >= 0) "+" else ""
                                    showHud(null, "${formatVideoTime(target)} / ${formatVideoTime(durationMs)} ($sign${delta / 1000}s)")
                                }
                                2 -> {
                                    val frac = -totalDragY / containerSize.height.coerceAtLeast(1).toFloat()
                                    val next = (startBright + frac).coerceIn(0.02f, 1.0f)
                                    brightnessLevel = next
                                    activity?.let { act ->
                                        val lp = act.window.attributes
                                        lp.screenBrightness = next
                                        act.window.attributes = lp
                                    }
                                    showHud(Icons.Rounded.Brightness7, "${(next * 100).toInt()}%")
                                }
                                3 -> {
                                    val frac = -totalDragY / containerSize.height.coerceAtLeast(1).toFloat()
                                    val nextVol = (startVol + frac * maxVol).coerceIn(0f, maxVol.toFloat())
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol.toInt(), 0)
                                    isMuted = nextVol.toInt() == 0
                                    showHud(Icons.AutoMirrored.Rounded.VolumeUp, "${((nextVol / maxVol) * 100).toInt()}%")
                                }
                            }
                        },
                        onDragEnd = {
                            if (mode == 1 && isDraggingSlider && isPrepared) {
                                runCatching { mediaPlayer?.seekTo(sliderDragPosMs) }
                                positionMs = sliderDragPosMs
                                isDraggingSlider = false
                            }
                            mode = 0
                        },
                        onDragCancel = {
                            isDraggingSlider = false
                            mode = 0
                        },
                    )
                },
        )

        // Loading / error overlays
        if (!isPrepared && !hasError) {
            CircularProgressIndicator(
                color = theme.accentColor,
                modifier = Modifier.align(Alignment.Center).size(42.dp),
            )
        }
        if (hasError) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xDD1E1E1E))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.fm_video_error), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                if (errorDetail.isNotEmpty()) {
                    Text(errorDetail, color = Color(0xFFB0B7C3), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.accentColor)
                        .clickable { onOpenExternal(video.sourcePath) }
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                ) {
                    Text(stringResource(R.string.fm_video_open_external), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Transient center gesture HUD pill
        AnimatedVisibility(
            visible = hudText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                hudIcon?.let { Icon(it, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                Text(hudText.orEmpty(), color = Color.White, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
            }
        }

        // Lock button shown alone when controls are locked
        if (isLocked && controlsVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 18.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable {
                        isLocked = false
                        interactionNonce++
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Lock, stringResource(R.string.fm_video_unlock), tint = theme.accentColor, modifier = Modifier.size(22.dp))
            }
        }

        // Top Bar
        AnimatedVisibility(
            visible = controlsVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)),
                    )
                    .padding(top = topPadding + 4.dp, start = 6.dp, end = 6.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.close),
                    tint = Color.White,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClose)
                        .padding(7.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(video.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val resText = if (videoWidth > 0 && videoHeight > 0) "${videoWidth}×${videoHeight} · " else ""
                    Text(
                        text = "$resText${FileSystemEngine.formatFileSize(video.sizeBytes)}",
                        color = Color(0xFFD0D5DC),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.fm_video_info),
                    tint = Color.White,
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable { showInfoDialog = true }.padding(7.dp),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.fm_video_open_external),
                    tint = Color.White,
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable { onOpenExternal(video.sourcePath) }.padding(7.dp),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                    contentDescription = stringResource(R.string.fm_video_rotate),
                    tint = Color.White,
                    modifier = Modifier.size(36.dp).clip(CircleShape).clickable {
                        activity?.let { act ->
                            val isLand = act.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE ||
                                act.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE ||
                                containerSize.width > containerSize.height
                            act.requestedOrientation = if (isLand) {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                        }
                        interactionNonce++
                    }.padding(7.dp),
                )
            }
        }

        // Bottom Controls Bar
        AnimatedVisibility(
            visible = controlsVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))),
                    )
                    .windowInsetsPadding(bottomInsets)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Seekbar row
                val shownPos = if (isDraggingSlider) sliderDragPosMs else positionMs
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(formatVideoTime(shownPos), color = Color.White, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                    Slider(
                        value = if (durationMs > 0) (shownPos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                        onValueChange = { frac ->
                            isDraggingSlider = true
                            sliderDragPosMs = (frac * durationMs).toInt()
                            interactionNonce++
                        },
                        onValueChangeFinished = {
                            if (isPrepared) {
                                runCatching { mediaPlayer?.seekTo(sliderDragPosMs) }
                                positionMs = sliderDragPosMs
                            }
                            isDraggingSlider = false
                            interactionNonce++
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = theme.accentColor,
                            activeTrackColor = theme.accentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(formatVideoTime(durationMs), color = Color(0xFFD0D5DC), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                }

                // Transport buttons row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = stringResource(R.string.fm_video_lock),
                        tint = Color.White,
                        modifier = Modifier.size(36.dp).clip(CircleShape).clickable {
                            isLocked = true
                            interactionNonce++
                        }.padding(7.dp),
                    )
                    if (video.playlist.size > 1) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = if (video.currentIndex > 0) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(38.dp).clip(CircleShape).clickable(enabled = video.currentIndex > 0) {
                                onSwitchPlaylistIndex(video.currentIndex - 1)
                            }.padding(5.dp),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = "-10s",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp).clip(CircleShape).clickable { seekBy(-10_000) }.padding(6.dp),
                    )
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(52.dp).clip(CircleShape).clickable(onClick = togglePlayPause),
                    )
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "+10s",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp).clip(CircleShape).clickable { seekBy(10_000) }.padding(6.dp),
                    )
                    if (video.playlist.size > 1) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = if (video.currentIndex + 1 < video.playlist.size) Color.White else Color.White.copy(alpha = 0.35f),
                            modifier = Modifier.size(38.dp).clip(CircleShape).clickable(enabled = video.currentIndex + 1 < video.playlist.size) {
                                onSwitchPlaylistIndex(video.currentIndex + 1)
                            }.padding(5.dp),
                        )
                    }
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Mute",
                        tint = if (isMuted) theme.errorColor else Color.White,
                        modifier = Modifier.size(36.dp).clip(CircleShape).clickable {
                            isMuted = !isMuted
                            mediaPlayer?.setVolume(if (isMuted) 0f else 1f, if (isMuted) 0f else 1f)
                            interactionNonce++
                        }.padding(7.dp),
                    )
                }

                // Quick option pills row (Speed, Aspect ratio, Loop)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VideoPill(Icons.Rounded.Speed, "${playbackSpeed}×", playbackSpeed != 1.0f, theme.accentColor) {
                        val nextIdx = (PlaybackSpeeds.indexOf(playbackSpeed) + 1) % PlaybackSpeeds.size
                        playbackSpeed = PlaybackSpeeds[nextIdx]
                        mediaPlayer?.let { mp ->
                            if (isPrepared) {
                                runCatching {
                                    val params = mp.playbackParams
                                    mp.playbackParams = params.setSpeed(playbackSpeed)
                                    if (!isPlaying) mp.pause()
                                }
                            }
                        }
                        showHud(Icons.Rounded.Speed, "${playbackSpeed}×")
                        interactionNonce++
                    }
                    Spacer(Modifier.width(10.dp))
                    VideoPill(Icons.Rounded.AspectRatio, aspectMode.label, aspectMode != VideoAspectMode.FIT, theme.accentColor) {
                        val entries = VideoAspectMode.entries
                        aspectMode = entries[(entries.indexOf(aspectMode) + 1) % entries.size]
                        showHud(Icons.Rounded.AspectRatio, aspectMode.label)
                        interactionNonce++
                    }
                    Spacer(Modifier.width(10.dp))
                    VideoPill(Icons.Rounded.Loop, stringResource(R.string.fm_video_loop), isLooping, theme.accentColor) {
                        isLooping = !isLooping
                        mediaPlayer?.isLooping = isLooping
                        showHud(Icons.Rounded.Loop, if (isLooping) "ON" else "OFF")
                        interactionNonce++
                    }
                }
            }
        }
    }

    if (showInfoDialog) {
        val m = metadata
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showInfoDialog = false },
            title = { Text(stringResource(R.string.fm_video_info)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    InfoLine(stringResource(R.string.fm_prop_path), video.sourcePath)
                    InfoLine(stringResource(R.string.fm_prop_size), FileSystemEngine.formatFileSize(video.sizeBytes))
                    val w = m?.width?.takeIf { it > 0 } ?: videoWidth
                    val h = m?.height?.takeIf { it > 0 } ?: videoHeight
                    if (w > 0 && h > 0) InfoLine(stringResource(R.string.fm_video_resolution), "${w}×${h}")
                    val dur = m?.durationMs?.takeIf { it > 0L } ?: durationMs.toLong()
                    if (dur > 0L) InfoLine(stringResource(R.string.fm_video_duration), formatVideoTime(dur.toInt()))
                    if (!m?.mimeType.isNullOrEmpty()) InfoLine("MIME", m!!.mimeType)
                    if ((m?.bitrateBps ?: 0L) > 0L) InfoLine("Bitrate", "${m!!.bitrateBps / 1000} kbps")
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(R.string.close), theme.accentColor) { showInfoDialog = false }
            },
        )
    }
}

@Composable
private fun VideoPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (active) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.12f))
            .border(0.6.dp, if (active) accent else Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = if (active) accent else Color.White, modifier = Modifier.size(14.dp))
        Text(label, color = if (active) accent else Color.White, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = Color(0xFF9EA4AE), fontSize = 12.sp)
        Text(value, color = Color(0xFFE6EDF3), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

private fun formatVideoTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val sec = totalSec % 60
    val min = (totalSec / 60) % 60
    val hrs = totalSec / 3600
    return if (hrs > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hrs, min, sec)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", min, sec)
    }
}

private fun computeAspectMatrix(
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int,
    mode: VideoAspectMode,
): Matrix {
    val matrix = Matrix()
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return matrix
    val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
    val videoRatio = when (mode) {
        VideoAspectMode.STRETCH -> viewRatio
        VideoAspectMode.RATIO_16_9 -> 16f / 9f
        VideoAspectMode.RATIO_4_3 -> 4f / 3f
        VideoAspectMode.FIT, VideoAspectMode.FILL -> videoWidth.toFloat() / videoHeight.toFloat()
    }
    var scaleX = 1f
    var scaleY = 1f
    if (mode == VideoAspectMode.FILL) {
        if (videoRatio > viewRatio) scaleX = videoRatio / viewRatio else scaleY = viewRatio / videoRatio
    } else if (mode != VideoAspectMode.STRETCH) {
        if (videoRatio > viewRatio) scaleY = viewRatio / videoRatio else scaleX = videoRatio / viewRatio
    }
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    return matrix
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
