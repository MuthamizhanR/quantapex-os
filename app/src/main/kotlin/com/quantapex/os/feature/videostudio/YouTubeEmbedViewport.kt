package com.quantapex.os.feature.videostudio

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.composables.icons.lucide.CloudDownload
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Maximize2
import com.composables.icons.lucide.Minimize2
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Power
import com.composables.icons.lucide.RotateCcw
import com.composables.icons.lucide.RotateCw
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import com.quantapex.os.core.designsystem.ApexBadge
import com.quantapex.os.core.designsystem.ApexTabularMono
import com.quantapex.os.core.designsystem.ApexThinkingOrbs
import com.quantapex.os.core.designsystem.LocalStudioColors
import com.quantapex.os.core.designsystem.Tactile3DButton
import com.quantapex.os.core.designsystem.Tactile3DButtonStyle
import com.quantapex.os.core.designsystem.Tactile3DChip
import com.quantapex.os.core.designsystem.Tactile3DIconButton
import com.quantapex.os.core.designsystem.Tactile3DSurfaceCard
import com.quantapex.os.core.designsystem.TactileWatchProgressBar
import com.quantapex.os.core.memory.HeavySubsystem
import com.quantapex.os.core.memory.HeavySubsystemCoordinator
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class StudioStreamEngineMode {
    YOUTUBE_IFRAME_SDK,
    THIRD_PARTY_NATIVE_STREAM,
    DIRECT_WEB_PLAYER
}

/**
 * Multi-Engine QuantApex Lecture Player:
 * 1. YOUTUBE_IFRAME_SDK: Fast YouTube IFrame SDK with compliant origin handshake.
 * 2. THIRD_PARTY_NATIVE_STREAM: Automatically triggered whenever YouTube reports
 *    "Video embedding disabled by owner" (or when the user taps "Download & Stream").
 *    Uses `ThirdPartyStreamExtractor` (Piped / Invidious API cluster + local disk cache)
 *    to download/pre-buffer the MP4 stream and play it inside a native hardware `VideoView`.
 * 3. DIRECT_WEB_PLAYER: In-app mobile web stream fallback that plays standard watch pages
 *    inside the app (never blocked by embed owner flags) if 3rd-party API mirrors are offline.
 */
@Composable
fun YouTubeEmbedViewport(
    youtubeId: String,
    lectureTitle: String = "Institutional Quant Lecture",
    institutionTag: String = "OPEN STUDIO",
    initialPositionSec: Float = 0f,
    savedDurationSec: Float = 0f,
    isCompletedHistory: Boolean = false,
    autoActivate: Boolean = false,
    customStreamApiHost: String? = null,
    onCachedFileReady: (localPath: String) -> Unit = {},
    onCurrentPositionChanged: (positionSec: Float) -> Unit = {},
    onSaveProgress: (positionSec: Float, durationSec: Float, completed: Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalStudioColors.current
    val scope = rememberCoroutineScope()

    val isDirectStreamUrl = remember(youtubeId) {
        val lower = youtubeId.trim().lowercase(Locale.US)
        (lower.startsWith("http://") || lower.startsWith("https://")) &&
            (lower.contains(".mp4") || lower.contains(".m3u8") || lower.contains("/videoplayback"))
    }
    val cleanId = remember(youtubeId) { UrlSanitizer.cleanYouTubeId(youtubeId) }

    val latestSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestPositionCallback by rememberUpdatedState(onCurrentPositionChanged)

    val existingCachedFile = remember(cleanId, youtubeId) {
        ThirdPartyStreamExtractor.getCachedStreamFile(context, cleanId)
    }

    var isPlayerActivated by rememberSaveable(youtubeId) { mutableStateOf(autoActivate) }
    var engineMode by rememberSaveable(youtubeId) {
        mutableStateOf(
            if (isDirectStreamUrl || existingCachedFile != null) {
                StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM
            } else {
                StudioStreamEngineMode.YOUTUBE_IFRAME_SDK
            }
        )
    }

    var startOffsetSec by remember(youtubeId) {
        mutableFloatStateOf(if (isCompletedHistory) 0f else initialPositionSec.coerceAtLeast(0f))
    }
    var isPlaying by remember(youtubeId) { mutableStateOf(false) }
    var isBuffering by remember(youtubeId) { mutableStateOf(true) }
    var currentSec by remember(youtubeId) { mutableFloatStateOf(initialPositionSec.coerceAtLeast(0f)) }
    var durationSec by remember(youtubeId) { mutableFloatStateOf(savedDurationSec.coerceAtLeast(0f)) }
    var isUserSeeking by remember { mutableStateOf(false) }
    var seekSliderVal by remember { mutableFloatStateOf(0f) }
    var playbackRate by rememberSaveable { mutableFloatStateOf(1.0f) }
    var reloadNonce by remember(youtubeId) { mutableIntStateOf(0) }
    var isExpandedFullscreen by rememberSaveable { mutableStateOf(false) }
    var lastPersistedSec by remember(youtubeId) { mutableFloatStateOf(initialPositionSec) }

    // 3rd-party extraction & download state
    var extractedPayload by remember(youtubeId) {
        mutableStateOf(
            existingCachedFile?.let { file ->
                ExtractedStreamPayload(
                    streamUrl = file.absolutePath,
                    qualityLabel = "Cached MP4",
                    sourceApiHost = "Local Disk Cache",
                    isLocalCachedFile = true,
                    localFilePath = file.absolutePath
                )
            }
        )
    }
    var extractionStatus by remember(youtubeId) { mutableStateOf<String?>(null) }
    var extractionProgress by remember(youtubeId) { mutableFloatStateOf(0f) }
    var isExtractingStream by remember(youtubeId) { mutableStateOf(false) }

    fun launchThirdPartyExtractionAndStream(preferFullDownload: Boolean = true) {
        if (isExtractingStream) return
        engineMode = StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM
        isPlayerActivated = true
        isExtractingStream = true
        isBuffering = true
        extractionStatus = "Bypassing embed restriction via 3rd-party stream API..."
        extractionProgress = 0.06f

        scope.launch {
            val result = ThirdPartyStreamExtractor.extractAndDownloadStream(
                context = context,
                youtubeIdOrUrl = youtubeId,
                customApiHost = customStreamApiHost,
                preferFullDownload = preferFullDownload,
                onStatusUpdate = { msg, ratio ->
                    extractionStatus = msg
                    extractionProgress = ratio
                }
            )
            isExtractingStream = false
            result.onSuccess { payload ->
                extractedPayload = payload
                extractionStatus = if (payload.isLocalCachedFile) {
                    "Downloaded & playing from local cache (${payload.qualityLabel})"
                } else {
                    "Streaming ${payload.qualityLabel} via ${payload.sourceApiHost}"
                }
                payload.localFilePath?.let(onCachedFileReady)
            }.onFailure {
                // Automatic seamless fallback to in-app Direct Web Stream Player (never blocked by embed flags)
                extractionStatus = "3rd-party API mirrors busy — switched to In-App Web Stream"
                engineMode = StudioStreamEngineMode.DIRECT_WEB_PLAYER
                isBuffering = false
            }
        }
    }

    LaunchedEffect(initialPositionSec, savedDurationSec, isCompletedHistory) {
        if (!isPlayerActivated) {
            currentSec = initialPositionSec.coerceAtLeast(0f)
            if (savedDurationSec > 0f) durationSec = savedDurationSec
            startOffsetSec = if (isCompletedHistory) 0f else initialPositionSec.coerceAtLeast(0f)
        }
    }

    LaunchedEffect(currentSec) {
        latestPositionCallback(currentSec)
    }

    // If user opens a lecture with a direct URL, start extraction immediately when activated
    LaunchedEffect(isPlayerActivated, engineMode) {
        if (isPlayerActivated &&
            engineMode == StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM &&
            extractedPayload == null &&
            !isExtractingStream
        ) {
            launchThirdPartyExtractionAndStream(preferFullDownload = true)
        }
    }

    val availableRates = remember {
        listOf(
            0.75f to PlayerConstants.PlaybackRate.RATE_0_75,
            1.0f to PlayerConstants.PlaybackRate.RATE_1,
            1.25f to PlayerConstants.PlaybackRate.RATE_1_25,
            1.5f to PlayerConstants.PlaybackRate.RATE_1_5,
            2.0f to PlayerConstants.PlaybackRate.RATE_2
        )
    }

    fun rateEnumFor(rate: Float): PlayerConstants.PlaybackRate {
        return availableRates.firstOrNull { abs(it.first - rate) < 0.05f }?.second
            ?: PlayerConstants.PlaybackRate.RATE_1
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isPlayerActivated) {
            LazyLecturePosterViewport(
                cleanId = cleanId,
                lectureTitle = lectureTitle,
                institutionTag = institutionTag,
                savedPositionSec = initialPositionSec,
                savedDurationSec = savedDurationSec,
                isCompleted = isCompletedHistory,
                isCachedOffline = existingCachedFile != null,
                onActivatePlayer = { resumeFrom ->
                    startOffsetSec = resumeFrom.coerceAtLeast(0f)
                    isBuffering = true
                    isPlayerActivated = true
                },
                onDownloadAndStream = {
                    startOffsetSec = if (isCompletedHistory) 0f else initialPositionSec.coerceAtLeast(0f)
                    launchThirdPartyExtractionAndStream(preferFullDownload = true)
                },
                onOpenExternal = { openExternalYouTube(context, cleanId) }
            )
        } else {
            var activeYouTubePlayer by remember(cleanId, reloadNonce) { mutableStateOf<YouTubePlayer?>(null) }
            var activeNativeMediaPlayer by remember(youtubeId, extractedPayload?.streamUrl) {
                mutableStateOf<MediaPlayer?>(null)
            }
            var activeNativeVideoView by remember(youtubeId, extractedPayload?.streamUrl) {
                mutableStateOf<VideoView?>(null)
            }

            // Poll progress for Native Hardware VideoView when in 3rd-party stream mode
            LaunchedEffect(engineMode, activeNativeVideoView, isPlaying) {
                if (engineMode == StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM) {
                    while (isActive) {
                        val vv = activeNativeVideoView
                        if (vv != null && runCatching { vv.isPlaying }.getOrDefault(false)) {
                            val posSec = (vv.currentPosition / 1000f).coerceAtLeast(0f)
                            val durSec = (vv.duration / 1000f).coerceAtLeast(0f)
                            if (durSec > 0f) durationSec = durSec
                            if (!isUserSeeking) {
                                currentSec = posSec
                                seekSliderVal = posSec
                            }
                            if (posSec > 2f && abs(posSec - lastPersistedSec) >= 3f) {
                                lastPersistedSec = posSec
                                latestSaveProgress(posSec, durationSec, false)
                            }
                        }
                        delay(500L)
                    }
                }
            }

            LaunchedEffect(cleanId, reloadNonce, engineMode) {
                HeavySubsystemCoordinator.activateSubsystem(HeavySubsystem.VIDEO_STUDIO, context.applicationContext)
            }

            @Composable
            fun PlayerTransportHud(inFullscreen: Boolean) {
                Tactile3DSurfaceCard(
                    cornerRadius = 10.dp,
                    contentPadding = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Stream Engine Mode & Status Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val modeBadgeText = when (engineMode) {
                            StudioStreamEngineMode.YOUTUBE_IFRAME_SDK -> "EMBED ENGINE"
                            StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM ->
                                if (extractedPayload?.isLocalCachedFile == true) "LOCAL CACHED MP4" else "3RD-PARTY STREAM"
                            StudioStreamEngineMode.DIRECT_WEB_PLAYER -> "IN-APP WEB STREAM"
                        }
                        val modeAccent = when (engineMode) {
                            StudioStreamEngineMode.YOUTUBE_IFRAME_SDK -> palette.signalCyan
                            StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM -> palette.bidEmerald
                            StudioStreamEngineMode.DIRECT_WEB_PLAYER -> palette.amber
                        }
                        ApexBadge(text = modeBadgeText, accent = modeAccent)

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Tactile3DChip(
                                label = if (extractedPayload?.isLocalCachedFile == true) "Cached MP4" else "Download & Stream",
                                icon = Lucide.CloudDownload,
                                selected = engineMode == StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM,
                                onClick = {
                                    startOffsetSec = currentSec
                                    launchThirdPartyExtractionAndStream(preferFullDownload = true)
                                },
                                accent = palette.bidEmerald
                            )
                            Tactile3DChip(
                                label = "Web Stream",
                                icon = Lucide.Globe,
                                selected = engineMode == StudioStreamEngineMode.DIRECT_WEB_PLAYER,
                                onClick = {
                                    startOffsetSec = currentSec
                                    engineMode = StudioStreamEngineMode.DIRECT_WEB_PLAYER
                                    isBuffering = false
                                },
                                accent = palette.amber
                            )
                        }
                    }

                    extractionStatus?.let { msg ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = msg,
                            style = ApexTabularMono.copy(fontSize = 10.5.sp, color = palette.bidEmerald),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Scrub Bar Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = formatSeconds(if (isUserSeeking) seekSliderVal else currentSec),
                            style = ApexTabularMono.copy(
                                fontSize = 11.sp,
                                color = palette.signalCyan,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Slider(
                            value = if (durationSec > 0f) {
                                (if (isUserSeeking) seekSliderVal else currentSec).coerceIn(0f, durationSec)
                            } else {
                                0f
                            },
                            onValueChange = { newVal ->
                                isUserSeeking = true
                                seekSliderVal = newVal
                            },
                            onValueChangeFinished = {
                                val target = seekSliderVal.coerceAtLeast(0f)
                                currentSec = target
                                isUserSeeking = false
                                when (engineMode) {
                                    StudioStreamEngineMode.YOUTUBE_IFRAME_SDK ->
                                        activeYouTubePlayer?.seekTo(target)
                                    StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM ->
                                        activeNativeVideoView?.seekTo((target * 1000f).roundToInt())
                                    StudioStreamEngineMode.DIRECT_WEB_PLAYER -> Unit
                                }
                                lastPersistedSec = target
                                latestSaveProgress(target, durationSec, false)
                            },
                            valueRange = 0f..(durationSec.coerceAtLeast(1f)),
                            colors = SliderDefaults.colors(
                                thumbColor = palette.signalCyan,
                                activeTrackColor = palette.progressCrimson,
                                inactiveTrackColor = palette.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp)
                                .testTag("player_seek_slider")
                        )
                        Text(
                            text = formatSeconds(durationSec),
                            style = ApexTabularMono.copy(fontSize = 11.sp, color = palette.textMuted)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Machined Transport Keys Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Tactile3DIconButton(
                            icon = if (isPlaying) Lucide.Pause else Lucide.Play,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            onClick = {
                                when (engineMode) {
                                    StudioStreamEngineMode.YOUTUBE_IFRAME_SDK -> {
                                        if (isPlaying) activeYouTubePlayer?.pause() else activeYouTubePlayer?.play()
                                    }
                                    StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM -> {
                                        val vv = activeNativeVideoView
                                        if (vv != null) {
                                            if (vv.isPlaying) {
                                                vv.pause()
                                                isPlaying = false
                                                latestSaveProgress(currentSec, durationSec, false)
                                            } else {
                                                vv.start()
                                                isPlaying = true
                                            }
                                        }
                                    }
                                    StudioStreamEngineMode.DIRECT_WEB_PLAYER -> Unit
                                }
                            },
                            accent = palette.signalCyan,
                            active = true,
                            size = 40.dp,
                            modifier = Modifier.testTag("player_play_pause_button")
                        )

                        Tactile3DIconButton(
                            icon = Lucide.RotateCcw,
                            contentDescription = "Rewind 10 seconds",
                            onClick = {
                                val target = (currentSec - 10f).coerceAtLeast(0f)
                                currentSec = target
                                when (engineMode) {
                                    StudioStreamEngineMode.YOUTUBE_IFRAME_SDK -> activeYouTubePlayer?.seekTo(target)
                                    StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM ->
                                        activeNativeVideoView?.seekTo((target * 1000f).roundToInt())
                                    StudioStreamEngineMode.DIRECT_WEB_PLAYER -> Unit
                                }
                            },
                            accent = palette.textPrimary,
                            size = 40.dp
                        )

                        Tactile3DIconButton(
                            icon = Lucide.RotateCw,
                            contentDescription = "Forward 10 seconds",
                            onClick = {
                                val target = if (durationSec > 0f) (currentSec + 10f).coerceAtMost(durationSec) else currentSec + 10f
                                currentSec = target
                                when (engineMode) {
                                    StudioStreamEngineMode.YOUTUBE_IFRAME_SDK -> activeYouTubePlayer?.seekTo(target)
                                    StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM ->
                                        activeNativeVideoView?.seekTo((target * 1000f).roundToInt())
                                    StudioStreamEngineMode.DIRECT_WEB_PLAYER -> Unit
                                }
                            },
                            accent = palette.textPrimary,
                            size = 40.dp
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        Tactile3DIconButton(
                            icon = if (inFullscreen) Lucide.Minimize2 else Lucide.Maximize2,
                            contentDescription = if (inFullscreen) "Exit Fullscreen" else "Fullscreen",
                            onClick = { isExpandedFullscreen = !inFullscreen },
                            accent = palette.textPrimary,
                            size = 40.dp
                        )

                        if (!inFullscreen) {
                            Tactile3DIconButton(
                                icon = Lucide.Power,
                                contentDescription = "Unload Player to Save RAM",
                                onClick = {
                                    if (currentSec > 1f) {
                                        latestSaveProgress(currentSec, durationSec, false)
                                    }
                                    isPlayerActivated = false
                                    HeavySubsystemCoordinator.releaseSubsystem(HeavySubsystem.VIDEO_STUDIO)
                                },
                                accent = palette.amber,
                                size = 40.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Machined Speed Selector Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availableRates.forEach { (rateVal, rateEnum) ->
                            val selected = abs(playbackRate - rateVal) < 0.05f
                            val label = if (rateVal == 1.0f) "1x" else "${rateVal}x"
                            Tactile3DChip(
                                label = label,
                                selected = selected,
                                onClick = {
                                    playbackRate = rateVal
                                    when (engineMode) {
                                        StudioStreamEngineMode.YOUTUBE_IFRAME_SDK ->
                                            activeYouTubePlayer?.setPlaybackRate(rateEnum)
                                        StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM -> {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                                runCatching {
                                                    val mp = activeNativeMediaPlayer
                                                    if (mp != null) {
                                                        mp.playbackParams = mp.playbackParams.setSpeed(rateVal)
                                                    }
                                                }
                                            }
                                        }
                                        StudioStreamEngineMode.DIRECT_WEB_PLAYER -> Unit
                                    }
                                },
                                accent = palette.signalCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            @Composable
            fun RenderActiveVideoSurface(modifier: Modifier = Modifier) {
                Box(
                    modifier = modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.codeBackground)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                ) {
                    when (engineMode) {
                        StudioStreamEngineMode.YOUTUBE_IFRAME_SDK -> {
                            val playerView = remember(cleanId, reloadNonce) {
                                YouTubePlayerView(context).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    enableAutomaticInitialization = false
                                    val options = IFramePlayerOptions.Builder(context)
                                        .controls(1)
                                        .rel(0)
                                        .ivLoadPolicy(3)
                                        .ccLoadPolicy(0)
                                        .build()

                                    initialize(
                                        object : AbstractYouTubePlayerListener() {
                                            override fun onReady(youTubePlayer: YouTubePlayer) {
                                                activeYouTubePlayer = youTubePlayer
                                                isBuffering = false
                                                youTubePlayer.setPlaybackRate(rateEnumFor(playbackRate))
                                                youTubePlayer.loadVideo(cleanId, startOffsetSec)
                                            }

                                            override fun onStateChange(
                                                youTubePlayer: YouTubePlayer,
                                                state: PlayerConstants.PlayerState
                                            ) {
                                                when (state) {
                                                    PlayerConstants.PlayerState.PLAYING -> {
                                                        isPlaying = true
                                                        isBuffering = false
                                                    }
                                                    PlayerConstants.PlayerState.PAUSED -> {
                                                        isPlaying = false
                                                        isBuffering = false
                                                        if (currentSec > 1f) {
                                                            lastPersistedSec = currentSec
                                                            latestSaveProgress(currentSec, durationSec, false)
                                                        }
                                                    }
                                                    PlayerConstants.PlayerState.BUFFERING -> {
                                                        isBuffering = true
                                                    }
                                                    PlayerConstants.PlayerState.ENDED -> {
                                                        isPlaying = false
                                                        isBuffering = false
                                                        val finalPos = if (durationSec > 0f) durationSec else currentSec
                                                        lastPersistedSec = finalPos
                                                        latestSaveProgress(finalPos, durationSec, true)
                                                    }
                                                    else -> {
                                                        isPlaying = false
                                                    }
                                                }
                                            }

                                            override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
                                                if (duration > 0f) {
                                                    durationSec = duration
                                                }
                                            }

                                            override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                                                if (!isUserSeeking) {
                                                    currentSec = second.coerceAtLeast(0f)
                                                    seekSliderVal = currentSec
                                                }
                                                if (second > 2f && abs(second - lastPersistedSec) >= 3f) {
                                                    lastPersistedSec = second
                                                    latestSaveProgress(second, durationSec, false)
                                                }
                                            }

                                            override fun onError(
                                                youTubePlayer: YouTubePlayer,
                                                error: PlayerConstants.PlayerError
                                            ) {
                                                // Automatic 3rd-Party Stream Extraction & Download whenever owner disables embedding!
                                                startOffsetSec = currentSec
                                                launchThirdPartyExtractionAndStream(preferFullDownload = true)
                                            }
                                        },
                                        true,
                                        options
                                    )
                                }
                            }

                            DisposableEffect(lifecycleOwner, playerView) {
                                lifecycleOwner.lifecycle.addObserver(playerView)
                                HeavySubsystemCoordinator.registerCleanupHook(HeavySubsystem.VIDEO_STUDIO) {
                                    runCatching { activeYouTubePlayer?.pause() }
                                }
                                onDispose {
                                    if (currentSec > 1f) {
                                        latestSaveProgress(currentSec, durationSec, false)
                                    }
                                    HeavySubsystemCoordinator.unregisterCleanupHook(HeavySubsystem.VIDEO_STUDIO)
                                    runCatching {
                                        lifecycleOwner.lifecycle.removeObserver(playerView)
                                        (playerView.parent as? ViewGroup)?.removeView(playerView)
                                        playerView.release()
                                    }
                                }
                            }

                            AndroidView(
                                factory = { ctx ->
                                    FrameLayout(ctx).apply {
                                        (playerView.parent as? ViewGroup)?.removeView(playerView)
                                        addView(
                                            playerView,
                                            FrameLayout.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                        )
                                    }
                                },
                                update = { container ->
                                    if (playerView.parent !== container) {
                                        (playerView.parent as? ViewGroup)?.removeView(playerView)
                                        container.addView(
                                            playerView,
                                            FrameLayout.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        StudioStreamEngineMode.THIRD_PARTY_NATIVE_STREAM -> {
                            val payload = extractedPayload
                            if (isExtractingStream || payload == null) {
                                StreamExtractionProgressOverlay(
                                    statusText = extractionStatus ?: "Extracting stream via 3rd-party API...",
                                    progressRatio = extractionProgress,
                                    onSwitchToWebStream = {
                                        isExtractingStream = false
                                        engineMode = StudioStreamEngineMode.DIRECT_WEB_PLAYER
                                        isBuffering = false
                                    }
                                )
                            } else {
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            activeNativeVideoView = this
                                            setVideoURI(Uri.parse(payload.streamUrl))
                                            setOnPreparedListener { mp ->
                                                activeNativeMediaPlayer = mp
                                                isBuffering = false
                                                val dur = (mp.duration / 1000f).coerceAtLeast(0f)
                                                if (dur > 0f) durationSec = dur
                                                if (startOffsetSec > 1f) {
                                                    seekTo((startOffsetSec * 1000f).roundToInt())
                                                }
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && abs(playbackRate - 1f) > 0.05f) {
                                                    runCatching {
                                                        mp.playbackParams = mp.playbackParams.setSpeed(playbackRate)
                                                    }
                                                }
                                                start()
                                                isPlaying = true
                                            }
                                            setOnCompletionListener {
                                                isPlaying = false
                                                val finalPos = if (durationSec > 0f) durationSec else currentSec
                                                latestSaveProgress(finalPos, durationSec, true)
                                            }
                                            setOnErrorListener { _, _, _ ->
                                                // If hardware decoder rejects codec, fall back to in-app direct web player
                                                engineMode = StudioStreamEngineMode.DIRECT_WEB_PLAYER
                                                true
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                DisposableEffect(payload.streamUrl) {
                                    onDispose {
                                        if (currentSec > 1f) {
                                            latestSaveProgress(currentSec, durationSec, false)
                                        }
                                        runCatching {
                                            activeNativeVideoView?.stopPlayback()
                                            activeNativeVideoView = null
                                            activeNativeMediaPlayer = null
                                        }
                                    }
                                }
                            }
                        }

                        StudioStreamEngineMode.DIRECT_WEB_PLAYER -> {
                            InAppDirectWebStreamViewport(
                                cleanId = cleanId,
                                startOffsetSec = startOffsetSec.roundToInt()
                            )
                        }
                    }

                    if (isBuffering && !isExtractingStream && engineMode != StudioStreamEngineMode.DIRECT_WEB_PLAYER) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.obsidianDeep.copy(alpha = 0.88f))
                                .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ApexThinkingOrbs(modifier = Modifier.size(13.dp))
                                Text(
                                    text = "BUFFERING",
                                    style = ApexTabularMono.copy(fontSize = 10.sp, color = palette.signalCyan)
                                )
                            }
                        }
                    }
                }
            }

            if (!isExpandedFullscreen) {
                RenderActiveVideoSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                )
                PlayerTransportHud(inFullscreen = false)
            } else {
                BackHandler { isExpandedFullscreen = false }
                Dialog(
                    onDismissRequest = { isExpandedFullscreen = false },
                    properties = DialogProperties(
                        usePlatformDefaultWidth = false,
                        dismissOnBackPress = true
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.codeBackground)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RenderActiveVideoSurface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                        PlayerTransportHud(inFullscreen = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamExtractionProgressOverlay(
    statusText: String,
    progressRatio: Float,
    onSwitchToWebStream: () -> Unit
) {
    val palette = LocalStudioColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.codeBackground.copy(alpha = 0.96f))
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ApexThinkingOrbs(modifier = Modifier.size(18.dp))
                Text(
                    text = "3RD-PARTY STREAM EXTRACTOR & BUFFER",
                    style = ApexTabularMono.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.bidEmerald
                    )
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall.copy(color = palette.textSecondary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            TactileWatchProgressBar(
                progress = progressRatio.coerceIn(0.05f, 1f),
                completed = true,
                height = 4.dp
            )
            Tactile3DButton(
                text = "Play Immediately in Web Stream",
                icon = Lucide.Globe,
                onClick = onSwitchToWebStream,
                accent = palette.amber,
                style = Tactile3DButtonStyle.SECONDARY
            )
        }
    }
}

/**
 * In-App Direct Web Stream Viewport:
 * Loads the standard mobile watch stream (not `/embed/`) inside a dark-slate framed WebView,
 * bypassing owner embed restrictions while keeping the user inside QuantApex Studio.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InAppDirectWebStreamViewport(
    cleanId: String,
    startOffsetSec: Int
) {
    val watchUrl = remember(cleanId, startOffsetSec) {
        val timeParam = if (startOffsetSec > 3) "&t=${startOffsetSec}s" else ""
        "https://m.youtube.com/watch?v=$cleanId$timeParam"
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadsImagesAutomatically = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                }
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val u = request?.url?.toString() ?: return false
                        return !(u.contains("youtube.com") || u.contains("googlevideo.com") || u.contains("ytimg.com"))
                    }
                }
                loadUrl(watchUrl)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun LazyLecturePosterViewport(
    cleanId: String,
    lectureTitle: String,
    institutionTag: String,
    savedPositionSec: Float,
    savedDurationSec: Float,
    isCompleted: Boolean,
    isCachedOffline: Boolean,
    onActivatePlayer: (resumeSec: Float) -> Unit,
    onDownloadAndStream: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalStudioColors.current
    val thumbUrl = "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg"
    val canResume = savedPositionSec > 5f && !isCompleted
    val progressRatio = if (savedDurationSec > 0f) {
        (savedPositionSec / savedDurationSec).coerceIn(0f, 1f)
    } else if (isCompleted) {
        1f
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.codeBackground)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .clickable { onActivatePlayer(if (canResume) savedPositionSec else 0f) }
            .testTag("lazy_player_poster")
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(thumbUrl)
                .crossfade(true)
                .build(),
            contentDescription = lectureTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.codeBackground.copy(alpha = 0.58f),
                            palette.codeBackground.copy(alpha = 0.46f),
                            palette.codeBackground.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        // Top Institution & Offline Cache Status Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ApexBadge(text = institutionTag, accent = palette.signalCyan)
            if (isCachedOffline) {
                ApexBadge(text = "CACHED MP4 READY", accent = palette.bidEmerald)
            }
        }

        // Center Machined Play / Resume + Download & Stream Action Row
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tactile3DButton(
                text = if (canResume) "Resume ${formatSeconds(savedPositionSec)}" else "Play Lecture",
                icon = Lucide.Play,
                onClick = { onActivatePlayer(if (canResume) savedPositionSec else 0f) },
                accent = palette.signalCyan,
                style = Tactile3DButtonStyle.PRIMARY,
                modifier = Modifier.testTag("activate_player_button")
            )
            Tactile3DButton(
                text = if (isCachedOffline) "Play Local MP4" else "Download & Stream",
                icon = Lucide.CloudDownload,
                onClick = onDownloadAndStream,
                accent = palette.bidEmerald,
                style = Tactile3DButtonStyle.SECONDARY,
                modifier = Modifier.testTag("download_stream_button")
            )
            if (canResume) {
                Tactile3DIconButton(
                    icon = Lucide.RotateCcw,
                    contentDescription = "Restart from beginning",
                    onClick = { onActivatePlayer(0f) },
                    accent = palette.inkWhite,
                    size = 40.dp
                )
            }
        }

        // Bottom Title & External YouTube Key
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lectureTitle,
                    style = MaterialTheme.typography.titleSmall.copy(color = palette.inkWhite),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                )
                Tactile3DIconButton(
                    icon = Lucide.ExternalLink,
                    contentDescription = "Watch in YouTube App",
                    onClick = onOpenExternal,
                    accent = palette.signalCyan,
                    size = 36.dp
                )
            }

            if (progressRatio > 0.01f) {
                TactileWatchProgressBar(
                    progress = progressRatio,
                    completed = isCompleted,
                    height = 3.dp
                )
            }
        }
    }
}

fun formatSeconds(sec: Float): String {
    val total = sec.roundToInt().coerceAtLeast(0)
    val hrs = total / 3600
    val mins = (total % 3600) / 60
    val secs = total % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun openExternalYouTube(context: Context, youtubeId: String) {
    val cleanId = UrlSanitizer.cleanYouTubeId(youtubeId)
    val uri = Uri.parse("https://www.youtube.com/watch?v=$cleanId")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
