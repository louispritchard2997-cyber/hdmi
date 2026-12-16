package com.novahdmi.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SettingsInputHdmi
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import com.novahdmi.app.model.BackgroundStyle
import com.novahdmi.app.model.SourceIcon

fun backgroundBrushFor(style: BackgroundStyle, accentHex: Long): Brush {
    return Brush.linearGradient(
        colors = listOf(
            Color(style.startHex),
            Color(style.endHex),
            Color(accentHex).copy(alpha = 0.24f)
        )
    )
}

fun vectorForSourceIcon(icon: SourceIcon): ImageVector = when (icon) {
    SourceIcon.HDMI -> Icons.Rounded.SettingsInputHdmi
    SourceIcon.PLAYSTATION -> Icons.Rounded.SportsEsports
    SourceIcon.XBOX -> Icons.Rounded.VideogameAsset
    SourceIcon.SWITCH -> Icons.Rounded.SportsEsports
    SourceIcon.SKY -> Icons.Rounded.LiveTv
    SourceIcon.VIRGIN -> Icons.Rounded.Tv
    SourceIcon.SATELLITE -> Icons.Rounded.Router
    SourceIcon.BLURAY -> Icons.Rounded.Album
    SourceIcon.PC -> Icons.Rounded.Computer
    SourceIcon.CUSTOM -> Icons.Rounded.DevicesOther
}

/**
 * Custom crisp vector artwork rendered via Compose Canvas for flagship devices
 * and HDMI ports, giving every tile bespoke Apple TV-style visual identity.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SourceArtworkBadge(
    icon: SourceIcon,
    accentColor: Color,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        when (icon) {
            SourceIcon.HDMI -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val path = Path().apply {
                        moveTo(w * 0.14f, h * 0.28f)
                        lineTo(w * 0.86f, h * 0.28f)
                        lineTo(w * 0.86f, h * 0.56f)
                        lineTo(w * 0.72f, h * 0.74f)
                        lineTo(w * 0.28f, h * 0.74f)
                        lineTo(w * 0.14f, h * 0.56f)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(width = w * 0.065f, join = StrokeJoin.Round)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.28f, h * 0.47f),
                        size = Size(w * 0.44f, h * 0.10f),
                        cornerRadius = CornerRadius(w * 0.05f)
                    )
                }
            }
            SourceIcon.SWITCH -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    // Left Joy-Con outline
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(w * 0.16f, h * 0.16f),
                        size = Size(w * 0.28f, h * 0.68f),
                        cornerRadius = CornerRadius(w * 0.12f),
                        style = Stroke(width = w * 0.06f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.055f,
                        center = Offset(w * 0.30f, h * 0.38f)
                    )
                    // Right Joy-Con filled
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.56f, h * 0.16f),
                        size = Size(w * 0.28f, h * 0.68f),
                        cornerRadius = CornerRadius(w * 0.12f)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.055f,
                        center = Offset(w * 0.70f, h * 0.56f)
                    )
                }
            }
            SourceIcon.XBOX -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    drawCircle(
                        color = accentColor,
                        radius = w * 0.38f,
                        style = Stroke(width = w * 0.07f)
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.28f, h * 0.28f),
                        end = Offset(w * 0.72f, h * 0.72f),
                        strokeWidth = w * 0.075f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White,
                        start = Offset(w * 0.72f, h * 0.28f),
                        end = Offset(w * 0.28f, h * 0.72f),
                        strokeWidth = w * 0.075f,
                        cap = StrokeCap.Round
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            color = accentColor.copy(alpha = 0.20f),
                            shape = androidx.compose.foundation.shape.CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = vectorForSourceIcon(icon),
                        contentDescription = icon.label,
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.56f)
                    )
                }
            }
        }
    }
}
