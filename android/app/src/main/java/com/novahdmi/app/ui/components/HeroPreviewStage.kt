package com.novahdmi.app.ui.components

import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.novahdmi.app.model.AnimationQuality
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.player.HdmiStreamPlayerFactory
import com.novahdmi.app.ui.theme.animationDurationFor

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HeroPreviewStage(
    source: HdmiSource,
    livePreviewsEnabled: Boolean,
    animationQuality: AnimationQuality,
    isSwitching: Boolean,
    onSwitchPhysical: (HdmiSource) -> Unit,
    onWatchInApp: (HdmiSource) -> Unit,
    onEditSource: (HdmiSource) -> Unit,
    onToggleFavorite: (HdmiSource) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = Color(source.accentColorHex)
    val animMs = animationDurationFor(animationQuality)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(24.dp))
    ) {
        Crossfade(
            targetState = source.id,
            animationSpec = tween(durationMillis = animMs),
            label = "heroBackdrop"
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundBrushFor(source.backgroundStyle, source.accentColorHex))
            )
        }

        // Optional hardware-accelerated live muted stream preview when focused source has a valid stream
        if (livePreviewsEnabled && source.hasInAppStream) {
            var previewReady by remember(source.id, source.streamConfig.url) { mutableStateOf(false) }
            val bundle = remember(source.id, source.streamConfig.url) {
                HdmiStreamPlayerFactory.createPlayer(context, source.streamConfig, isPreview = true)
            }

            DisposableEffect(bundle, source.streamConfig.url) {
                val listener = object : Player.Listener {
                    override fun onRenderedFirstFrame() {
                        previewReady = true
                    }
                }
                bundle.player.addListener(listener)
                runCatching {
                    val mediaSource = HdmiStreamPlayerFactory.buildMediaSource(context, source.streamConfig)
                    bundle.player.setMediaSource(mediaSource)
                    bundle.player.prepare()
                    bundle.player.playWhenReady = true
                }
                onDispose {
                    bundle.player.removeListener(listener)
                    bundle.player.release()
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 24.dp)
                    .width(340.dp)
                    .height(192.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black)
                    .border(1.dp, Color(0x40FFFFFF), RoundedCornerShape(16.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            player = bundle.player
                        }
                    },
                    update = { view -> view.player = bundle.player },
                    modifier = Modifier.fillMaxSize()
                )
                if (!previewReady) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x99090D16)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Connecting Live Preview…",
                            color = Color(0xCCFFFFFF),
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Apple TV readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xE607090F),
                            Color(0xB307090F),
                            Color(0x2207090F)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SourceArtworkBadge(
                    icon = source.icon,
                    accentColor = accent,
                    size = 56.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = source.name,
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val modeLabel = when {
                            source.hasPhysicalSwitch && source.hasInAppStream -> "TV SWITCH + IN-APP STREAM"
                            source.hasPhysicalSwitch -> "PHYSICAL TV SWITCH (${source.switchConfig.protocol.displayName})"
                            source.hasInAppStream -> "IN-APP HDMI STREAM"
                            else -> "UNCONFIGURED"
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(accent.copy(alpha = 0.25f))
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = modeLabel,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(source.subtitle.ifBlank { source.category.displayName })
                            if (source.hasPhysicalSwitch) {
                                append("  •  Port HDMI ${source.switchConfig.hdmiPortNumber}")
                            }
                            if (source.hasInAppStream) {
                                append("  •  ${source.streamConfig.url}")
                            }
                        },
                        color = Color(0xCCFFFFFF),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (source.hasPhysicalSwitch) {
                    Button(
                        onClick = { onSwitchPhysical(source) },
                        enabled = !isSwitching,
                        colors = ButtonDefaults.colors(
                            containerColor = accent,
                            contentColor = Color.White,
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Input,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSwitching) "Switching…" else "Switch TV Input",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (source.hasInAppStream) {
                    Button(
                        onClick = { onWatchInApp(source) },
                        colors = ButtonDefaults.colors(
                            containerColor = if (!source.hasPhysicalSwitch) accent else Color(0x33FFFFFF),
                            contentColor = Color.White,
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Watch In-App", fontWeight = FontWeight.SemiBold)
                    }
                }

                if (!source.hasPhysicalSwitch && !source.hasInAppStream) {
                    Button(
                        onClick = { onEditSource(source) },
                        colors = ButtonDefaults.colors(
                            containerColor = accent,
                            contentColor = Color.White,
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Configure Source", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    OutlinedButton(onClick = { onEditSource(source) }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                }

                OutlinedButton(onClick = { onToggleFavorite(source) }) {
                    Icon(
                        imageVector = if (source.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = null,
                        tint = if (source.isFavorite) Color(0xFFFFD60A) else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (source.isFavorite) "Favourited" else "Favourite")
                }
            }
        }
    }
}
