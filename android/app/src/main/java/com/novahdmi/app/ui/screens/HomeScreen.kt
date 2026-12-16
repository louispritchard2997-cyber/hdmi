package com.novahdmi.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsInputHdmi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.ui.NovaUiState
import com.novahdmi.app.ui.components.HeroPreviewStage
import com.novahdmi.app.ui.components.SourceTileCard
import com.novahdmi.app.ui.theme.NovaColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: NovaUiState,
    onSwitchPhysical: (HdmiSource) -> Unit,
    onWatchInApp: (HdmiSource) -> Unit,
    onEditSource: (HdmiSource) -> Unit,
    onAddSource: () -> Unit,
    onToggleFavorite: (HdmiSource) -> Unit,
    onOpenSetupWizard: () -> Unit,
    onOpenLauncherSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissNotice: () -> Unit
) {
    val sources = uiState.sources
    val prefs = uiState.preferences
    val accent = Color(prefs.accentColorHex)

    var focusedSourceId by remember(sources) {
        mutableStateOf(sources.firstOrNull()?.id.orEmpty())
    }
    val focusedSource = sources.firstOrNull { it.id == focusedSourceId } ?: sources.firstOrNull()

    val favorites = remember(sources) { sources.filter { it.isFavorite } }
    val recent = remember(sources) {
        sources.filter { it.lastUsedEpochMs > 0L }
            .sortedByDescending { it.lastUsedEpochMs }
            .take(6)
    }

    val notice = uiState.internal.hudNotice
    LaunchedEffect(notice?.timestampMs) {
        if (notice != null) {
            delay(4800L)
            onDismissNotice()
        }
    }

    val bgColor = if (prefs.darkModePureOled) Color.Black else NovaColors.DeepObsidian

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(prefs.globalBackgroundStyle.startHex).copy(alpha = if (prefs.darkModePureOled) 0.45f else 1f),
                        bgColor,
                        bgColor
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 44.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Minimalist Apple TV top bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.2f))
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SettingsInputHdmi,
                                contentDescription = "Nova HDMI",
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Nova HDMI",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            val activeTv = uiState.controllers.firstOrNull()
                            if (activeTv != null) {
                                Text(
                                    text = "${activeTv.name} • ${activeTv.hostIp}",
                                    color = Color(0x99FFFFFF),
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onOpenSetupWizard) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Setup Wizard")
                        }
                        OutlinedButton(onClick = onAddSource) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Source")
                        }
                        OutlinedButton(onClick = onOpenLauncherSettings) {
                            Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Launcher")
                        }
                        OutlinedButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Settings")
                        }
                    }
                }
            }

            // Hero preview stage
            if (focusedSource != null) {
                item {
                    HeroPreviewStage(
                        source = focusedSource,
                        livePreviewsEnabled = prefs.liveHeroPreviewsEnabled,
                        animationQuality = prefs.animationQuality,
                        isSwitching = uiState.internal.isSwitching,
                        onSwitchPhysical = onSwitchPhysical,
                        onWatchInApp = onWatchInApp,
                        onEditSource = onEditSource,
                        onToggleFavorite = onToggleFavorite
                    )
                }
            }

            if (favorites.isNotEmpty()) {
                item {
                    SourceCarouselRow(
                        title = "Favourites",
                        sources = favorites,
                        animationQuality = prefs.animationQuality,
                        onSourceFocused = { focusedSourceId = it.id },
                        onSourceActivated = { source ->
                            if (source.hasInAppStream && !source.hasPhysicalSwitch) {
                                onWatchInApp(source)
                            } else if (source.hasPhysicalSwitch) {
                                onSwitchPhysical(source)
                            } else {
                                onEditSource(source)
                            }
                        }
                    )
                }
            }

            if (recent.isNotEmpty()) {
                item {
                    SourceCarouselRow(
                        title = "Recently Used",
                        sources = recent,
                        animationQuality = prefs.animationQuality,
                        onSourceFocused = { focusedSourceId = it.id },
                        onSourceActivated = { source ->
                            if (source.hasInAppStream && !source.hasPhysicalSwitch) {
                                onWatchInApp(source)
                            } else if (source.hasPhysicalSwitch) {
                                onSwitchPhysical(source)
                            } else {
                                onEditSource(source)
                            }
                        }
                    )
                }
            }

            item {
                SourceCarouselRow(
                    title = "All HDMI Sources",
                    sources = sources,
                    animationQuality = prefs.animationQuality,
                    onSourceFocused = { focusedSourceId = it.id },
                    onSourceActivated = { source ->
                        if (source.hasInAppStream && !source.hasPhysicalSwitch) {
                            onWatchInApp(source)
                        } else if (source.hasPhysicalSwitch) {
                            onSwitchPhysical(source)
                        } else {
                            onEditSource(source)
                        }
                    }
                )
            }
        }

        // Floating Apple TV-style HUD notification banner
        AnimatedVisibility(
            visible = notice != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
        ) {
            if (notice != null) {
                val borderColor = if (notice.isError) NovaColors.ErrorCrimson else NovaColors.SuccessGreen
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xEE111622))
                        .border(1.5.dp, borderColor.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(borderColor)
                    )
                    Column {
                        Text(
                            text = notice.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = notice.message,
                            color = Color(0xCCFFFFFF),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SourceCarouselRow(
    title: String,
    sources: List<HdmiSource>,
    animationQuality: com.novahdmi.app.model.AnimationQuality,
    onSourceFocused: (HdmiSource) -> Unit,
    onSourceActivated: (HdmiSource) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            color = Color(0xE6FFFFFF),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 4.dp)
        ) {
            items(sources, key = { "${title}_${it.id}" }) { source ->
                SourceTileCard(
                    source = source,
                    animationQuality = animationQuality,
                    onFocused = { onSourceFocused(source) },
                    onClick = { onSourceActivated(source) }
                )
            }
        }
    }
}
