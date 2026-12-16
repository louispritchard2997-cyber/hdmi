package com.novahdmi.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.novahdmi.app.model.AnimationQuality
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.ui.theme.animationDurationFor

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SourceTileCard(
    source: HdmiSource,
    animationQuality: AnimationQuality,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val animMs = animationDurationFor(animationQuality)
    val accent = Color(source.accentColorHex)

    val focusScale = when (animationQuality) {
        AnimationQuality.FLUID -> 1.07f
        AnimationQuality.REDUCED -> 1.03f
        AnimationQuality.OFF -> 1.0f
    }

    val badgeAlpha by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0.78f,
        animationSpec = tween(durationMillis = animMs),
        label = "tileAlpha"
    )

    Surface(
        onClick = onClick,
        modifier = modifier
            .width(248.dp)
            .height(148.dp)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(18.dp)),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = focusScale,
            pressedScale = 0.98f
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, Color(0x22FFFFFF))),
            focusedBorder = Border(BorderStroke(2.5.dp, Color.White))
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = accent.copy(alpha = 0.55f),
                elevation = if (animationQuality == AnimationQuality.OFF) 0.dp else 18.dp
            )
        ),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color(0xFF111622),
            focusedContainerColor = Color(0xFF182032)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrushFor(source.backgroundStyle, source.accentColorHex))
        ) {
            // Subtle Apple TV-style specular top sheen
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isFocused) 0.14f else 0.05f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.55f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    SourceArtworkBadge(
                        icon = source.icon,
                        accentColor = accent,
                        size = 44.dp
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (source.hasInAppStream) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0x99000000))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = "In-App Stream",
                                        tint = Color(0xFF30D158),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "STREAM",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (source.isFavorite) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x88000000)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "Favourite",
                                    tint = Color(0xFFFFD60A),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }

                Column {
                    Text(
                        text = source.name,
                        color = Color.White.copy(alpha = badgeAlpha),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val modeText = buildString {
                        if (source.subtitle.isNotBlank()) {
                            append(source.subtitle)
                        } else {
                            append(source.category.displayName)
                        }
                        if (source.hasPhysicalSwitch) {
                            append(" • HDMI ${source.switchConfig.hdmiPortNumber}")
                        }
                    }
                    Text(
                        text = modeText,
                        color = Color(0xB8FFFFFF),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
