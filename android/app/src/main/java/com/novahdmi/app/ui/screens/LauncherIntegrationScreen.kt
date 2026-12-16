package com.novahdmi.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import com.novahdmi.app.launcher.LauncherAliasManager
import com.novahdmi.app.model.ShortcutAction
import com.novahdmi.app.ui.NovaUiState
import com.novahdmi.app.ui.theme.NovaColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun LauncherIntegrationScreen(
    uiState: NovaUiState,
    onToggleAlias: (String, Boolean) -> Unit,
    onCycleSourceShortcutAction: (String) -> Unit,
    onBack: () -> Unit
) {
    val accent = Color(uiState.preferences.accentColorHex)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.DeepObsidian),
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Launcher Integration",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Projectivy Launcher, Nova TV Launcher, Deep Links & Direct HDMI Tiles",
                        color = Color(0xAAFFFFFF),
                        fontSize = 14.sp
                    )
                }
                OutlinedButton(onClick = onBack) { Text("Back") }
            }
        }

        item {
            SectionCard("Dedicated Launcher Shortcut Tiles (Projectivy / Nova TV)") {
                Text(
                    text = "Enable individual HDMI shortcut tiles below. Each enabled tile registers its own Leanback launcher banner so Projectivy and Nova TV Launcher can place HDMI 1–4, PlayStation, Xbox, or Switch directly on your TV home screen.",
                    color = Color(0xCCFFFFFF),
                    fontSize = 13.sp
                )
                LauncherAliasManager.supportedAliases.forEach { alias ->
                    val enabled = alias.aliasClassName in uiState.internal.enabledAliasClasses
                    val matchingSource = uiState.sources.firstOrNull { it.id == alias.sourceId }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF151C2C))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${alias.defaultTitle}${if (matchingSource != null && matchingSource.name != alias.defaultTitle) " (${matchingSource.name})" else ""}",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Action: ${matchingSource?.shortcutAction?.label ?: ShortcutAction.SWITCH_PHYSICAL.label}",
                                color = Color(0xAAFFFFFF),
                                fontSize = 12.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (matchingSource != null) {
                                OutlinedButton(onClick = { onCycleSourceShortcutAction(matchingSource.id) }) {
                                    Text("Change Action")
                                }
                            }
                            Button(
                                onClick = { onToggleAlias(alias.aliasClassName, !enabled) },
                                colors = ButtonDefaults.colors(
                                    containerColor = if (enabled) accent else Color(0xFF202A3F),
                                    contentColor = Color.White,
                                    focusedContainerColor = Color.White,
                                    focusedContentColor = Color.Black
                                )
                            ) {
                                Text(if (enabled) "Enabled" else "Disabled")
                            }
                        }
                    }
                }
            }
        }

        item {
            SectionCard("Android Deep Links & Custom Launch Intents") {
                Text(
                    text = "Use these URIs or Intent extras in Projectivy custom shortcuts, Nova TV Launcher, Button Mapper, or Home Assistant ADB commands:",
                    color = Color(0xCCFFFFFF),
                    fontSize = 13.sp
                )
                Text(
                    text = "• Direct Action Intent: com.novahdmi.app.ACTION_SWITCH_SOURCE (or ACTION_WATCH_SOURCE)\n• Component: com.novahdmi.app/.launcher.ShortcutDispatchActivity\n• Extra String: source_id = <id>",
                    color = Color(0xFF64D2FF),
                    fontSize = 13.sp
                )
            }
        }

        items(uiState.sources, key = { it.id }) { source ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF101622))
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(source.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Switch URI: novahdmi://switch/${source.id}   |   Watch URI: novahdmi://watch/${source.id}",
                        color = Color(0xBBFFFFFF),
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = "ID: ${source.id}",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
