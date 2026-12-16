package com.novahdmi.app.ui.screens

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import com.novahdmi.app.model.BufferPreset
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.ResolutionCap
import com.novahdmi.app.player.HdmiStreamPlayerFactory
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun FullScreenPlayerScreen(
    source: HdmiSource,
    allSources: List<HdmiSource>,
    accentColorHex: Long,
    onUpdateSource: (HdmiSource) -> Unit,
    onSwitchSourceInPlayer: (HdmiSource) -> Unit,
    onSwitchPhysicalTv: (HdmiSource) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val accent = Color(accentColorHex)

    var showOverlay by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isMuted by remember(source.id) { mutableStateOf(false) }
    var audioDelayMs by remember(source.id) { mutableIntStateOf(source.streamConfig.audioSyncDelayMs.coerceIn(0, 500)) }
    var currentCap by remember(source.id) { mutableStateOf(source.streamConfig.resolutionCap) }
    var currentPreset by remember(source.id) { mutableStateOf(source.streamConfig.bufferPreset) }
    var rtspTcp by remember(source.id) { mutableStateOf(source.streamConfig.rtspForceTcp) }
    var videoInfoText by remember { mutableStateOf("Negotiating hardware decoder…") }

    val bundle = remember(source.id, source.streamConfig.url, currentPreset, rtspTcp) {
        val activeCfg = source.streamConfig.copy(
            bufferPreset = currentPreset,
            rtspForceTcp = rtspTcp,
            audioSyncDelayMs = audioDelayMs,
            resolutionCap = currentCap
        )
        HdmiStreamPlayerFactory.createPlayer(context, activeCfg, isPreview = false)
    }

    DisposableEffect(bundle, source.streamConfig.url, currentPreset, rtspTcp) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    errorMessage = null
                    val fmt = bundle.player.videoFormat
                    if (fmt != null) {
                        videoInfoText = "${fmt.width}×${fmt.height} • ${fmt.sampleMimeType ?: "video"} • ${fmt.frameRate.takeIf { it > 0 }?.toInt() ?: "?"}fps"
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                errorMessage = HdmiStreamPlayerFactory.formatPlaybackError(error)
            }
        }
        bundle.player.addListener(listener)
        runCatching {
            val activeCfg = source.streamConfig.copy(bufferPreset = currentPreset, rtspForceTcp = rtspTcp)
            val mediaSource = HdmiStreamPlayerFactory.buildMediaSource(context, activeCfg)
            bundle.player.setMediaSource(mediaSource)
            bundle.player.prepare()
            bundle.player.playWhenReady = true
        }.onFailure { err ->
            errorMessage = err.message ?: "Unable to initialize stream"
        }

        onDispose {
            bundle.player.removeListener(listener)
            bundle.player.release()
        }
    }

    LaunchedEffect(audioDelayMs) {
        bundle.audioDelayProcessor.setDelayMs(audioDelayMs)
    }

    LaunchedEffect(currentCap) {
        HdmiStreamPlayerFactory.applyResolutionCap(bundle.trackSelector, currentCap)
    }

    LaunchedEffect(isMuted) {
        bundle.player.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(showOverlay) {
        if (showOverlay) {
            delay(6500L)
            showOverlay = false
        }
    }

    BackHandler {
        if (showOverlay) {
            showOverlay = false
        } else {
            onClose()
        }
    }

    val surfaceFocusRequester = remember { FocusRequester() }
    LaunchedEffect(showOverlay) {
        if (!showOverlay) {
            runCatching { surfaceFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(surfaceFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val native = keyEvent.nativeKeyEvent
                if (native.action == KeyEvent.ACTION_DOWN) {
                    when (native.keyCode) {
                        KeyEvent.KEYCODE_DPAD_CENTER,
                        KeyEvent.KEYCODE_ENTER,
                        KeyEvent.KEYCODE_MENU,
                        KeyEvent.KEYCODE_INFO -> {
                            if (!showOverlay) {
                                showOverlay = true
                                return@onPreviewKeyEvent true
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_UP,
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!showOverlay) {
                                showOverlay = true
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                }
                false
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                    player = bundle.player
                }
            },
            update = { view -> view.player = bundle.player },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorMessage == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(color = accent)
                Text(
                    text = "Connecting to ${source.name}…",
                    color = Color.White,
                    fontSize = 15.sp
                )
            }
        }

        if (errorMessage != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xEE121622))
                    .border(1.dp, Color(0x55FF453A), RoundedCornerShape(20.dp))
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Stream Playback Issue",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = errorMessage.orEmpty(),
                    color = Color(0xDDFFFFFF),
                    fontSize = 14.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = {
                        errorMessage = null
                        bundle.player.prepare()
                        bundle.player.playWhenReady = true
                    }) {
                        Text("Retry")
                    }
                    OutlinedButton(onClick = onClose) {
                        Text("Exit Player")
                    }
                }
            }
        }

        // Translucent Apple TV-style Quick Control OSD
        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x66000000))
                    .padding(32.dp)
            ) {
                // Top Info Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(onClick = onClose) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Exit")
                        }
                        Column {
                            Text(
                                text = source.name,
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$videoInfoText • Buffer: ${currentPreset.label} • Audio Delay: +${audioDelayMs}ms",
                                color = Color(0xCCFFFFFF),
                                fontSize = 13.sp
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (source.hasPhysicalSwitch) {
                            OutlinedButton(onClick = { onSwitchPhysicalTv(source) }) {
                                Icon(Icons.Rounded.Input, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Switch Physical TV")
                            }
                        }
                        OutlinedButton(onClick = { isMuted = !isMuted }) {
                            Icon(
                                imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isMuted) "Unmute" else "Mute")
                        }
                    }
                }

                // Bottom Control Deck
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xE6111622))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(22.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Quick Source Switcher
                    val streamSources = allSources.filter { it.hasInAppStream }
                    if (streamSources.size > 1) {
                        Text(
                            text = "Quick Switch Stream",
                            color = Color(0xBBFFFFFF),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            items(streamSources, key = { it.id }) { item ->
                                val active = item.id == source.id
                                Button(
                                    onClick = { if (!active) onSwitchSourceInPlayer(item) },
                                    colors = ButtonDefaults.colors(
                                        containerColor = if (active) accent else Color(0x28FFFFFF),
                                        contentColor = Color.White,
                                        focusedContainerColor = Color.White,
                                        focusedContentColor = Color.Black
                                    )
                                ) {
                                    Text(item.name)
                                }
                            }
                        }
                    }

                    // Audio Sync, Buffer, Resolution & RTSP controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = {
                            val next = (audioDelayMs - 25).coerceAtLeast(0)
                            audioDelayMs = next
                            onUpdateSource(source.copy(streamConfig = source.streamConfig.copy(audioSyncDelayMs = next)))
                        }) {
                            Text("Audio -25ms")
                        }
                        Text(
                            text = "Sync: +${audioDelayMs}ms",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(onClick = {
                            val next = (audioDelayMs + 25).coerceAtMost(500)
                            audioDelayMs = next
                            onUpdateSource(source.copy(streamConfig = source.streamConfig.copy(audioSyncDelayMs = next)))
                        }) {
                            Text("Audio +25ms")
                        }

                        Spacer(Modifier.width(8.dp))

                        OutlinedButton(onClick = {
                            val values = BufferPreset.entries
                            val next = values[(values.indexOf(currentPreset) + 1) % values.size]
                            currentPreset = next
                            onUpdateSource(source.copy(streamConfig = source.streamConfig.copy(bufferPreset = next)))
                        }) {
                            Text("Buffer: ${currentPreset.name.replace('_', ' ')}")
                        }

                        OutlinedButton(onClick = {
                            val values = ResolutionCap.entries
                            val next = values[(values.indexOf(currentCap) + 1) % values.size]
                            currentCap = next
                            onUpdateSource(source.copy(streamConfig = source.streamConfig.copy(resolutionCap = next)))
                        }) {
                            Text("Max Res: ${currentCap.label}")
                        }

                        OutlinedButton(onClick = {
                            val next = !rtspTcp
                            rtspTcp = next
                            onUpdateSource(source.copy(streamConfig = source.streamConfig.copy(rtspForceTcp = next)))
                        }) {
                            Text(if (rtspTcp) "RTSP: TCP" else "RTSP: UDP")
                        }
                    }
                }
            }
        }
    }
}
