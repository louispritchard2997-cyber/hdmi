package com.novahdmi.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import com.novahdmi.app.model.AnimationQuality
import com.novahdmi.app.model.AppPreferences
import com.novahdmi.app.model.BackgroundStyle
import com.novahdmi.app.model.DefaultPresets
import com.novahdmi.app.ui.NovaUiState
import com.novahdmi.app.ui.theme.NovaColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SettingsAndCapabilitiesScreen(
    uiState: NovaUiState,
    onUpdatePreferences: ((AppPreferences) -> AppPreferences) -> Unit,
    onDeleteController: (String) -> Unit,
    onRefreshCapabilities: () -> Unit,
    onBack: () -> Unit
) {
    val prefs = uiState.preferences
    val accent = Color(prefs.accentColorHex)
    val cap = uiState.internal.capabilityReport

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
                Text(
                    text = "Settings & Hardware Capabilities",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = onBack) { Text("Back") }
            }
        }

        // Appearance & Fire Stick Performance
        item {
            SectionCard("Appearance & Fire Stick Performance") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {
                        onUpdatePreferences { it.copy(darkModePureOled = !it.darkModePureOled) }
                    }) {
                        Text(if (prefs.darkModePureOled) "Dark Mode: Pure OLED Black" else "Dark Mode: Deep Obsidian")
                    }
                    OutlinedButton(onClick = {
                        onUpdatePreferences { it.copy(liveHeroPreviewsEnabled = !it.liveHeroPreviewsEnabled) }
                    }) {
                        Text(if (prefs.liveHeroPreviewsEnabled) "Live Hero Stream Previews: ON" else "Live Hero Stream Previews: OFF")
                    }
                    OutlinedButton(onClick = {
                        onUpdatePreferences { it.copy(autoCloseAfterPhysicalSwitch = !it.autoCloseAfterPhysicalSwitch) }
                    }) {
                        Text(if (prefs.autoCloseAfterPhysicalSwitch) "Auto-Exit After TV Switch: ON" else "Auto-Exit After TV Switch: OFF")
                    }
                }

                Text("Accent Colour", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(DefaultPresets.accentColorOptions) { (label, hex) ->
                        SelectableChip(label, prefs.accentColorHex == hex, Color(hex)) {
                            onUpdatePreferences { it.copy(accentColorHex = hex) }
                        }
                    }
                }

                Text("Global Backdrop Style", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BackgroundStyle.entries) { style ->
                        SelectableChip(style.label, prefs.globalBackgroundStyle == style, accent) {
                            onUpdatePreferences { it.copy(globalBackgroundStyle = style) }
                        }
                    }
                }

                Text("Focus Animation Quality", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(AnimationQuality.entries) { aq ->
                        SelectableChip(aq.label, prefs.animationQuality == aq, accent) {
                            onUpdatePreferences { it.copy(animationQuality = aq) }
                        }
                    }
                }
            }
        }

        // Saved TV Controllers
        item {
            SectionCard("Paired Televisions & Controllers") {
                if (uiState.controllers.isEmpty()) {
                    Text(
                        text = "No TV controllers saved yet. Use the Setup Wizard to discover and pair your TV.",
                        color = Color(0xAAFFFFFF),
                        fontSize = 13.sp
                    )
                } else {
                    uiState.controllers.forEach { ctrl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF151C2C))
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("${ctrl.name} (${ctrl.protocol.displayName})", color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text("${ctrl.hostIp}:${ctrl.port}${if (ctrl.macAddress.isNotBlank()) " • MAC ${ctrl.macAddress}" else ""}", color = Color(0xAAFFFFFF), fontSize = 12.sp)
                            }
                            OutlinedButton(onClick = { onDeleteController(ctrl.id) }) {
                                Text("Remove", color = NovaColors.ErrorCrimson)
                            }
                        }
                    }
                }
            }
        }

        // Hardware Capabilities & Restrictions Report
        item {
            SectionCard("Live Hardware & OS Capability Inspection") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Real-time inspection of Android TV / Fire OS APIs & MediaCodec hardware decoders",
                        color = Color(0xBBFFFFFF),
                        fontSize = 13.sp
                    )
                    Button(onClick = onRefreshCapabilities) {
                        Text("Re-Scan Hardware")
                    }
                }

                if (cap != null) {
                    CapabilityRow("Device", "${cap.manufacturer} ${cap.deviceModel} (Android ${cap.androidVersion}, API ${cap.apiLevel})")
                    CapabilityRow("Platform Mode", if (cap.isFireTv) "Amazon Fire TV / Fire OS" else if (cap.isAndroidTv) "Android TV / Google TV" else "Standard Android")
                    CapabilityRow("HDMI-CEC Feature Flag", if (cap.hasHdmiCecFeature) "Present" else "Not Advertised")
                    CapabilityRow(
                        "HDMI_CEC Permission",
                        if (cap.hasHdmiCecPermission) "GRANTED (Privileged CEC switching unlocked)"
                        else "RESTRICTED BY OS (Ordinary apps cannot invoke HdmiControlManager portSelect; use Smart TV IP, Home Assistant, BroadLink IR, or IP Matrix)"
                    )
                    CapabilityRow("TvInputManager HDMI Inputs", if (cap.detectedTifHdmiInputs.isEmpty()) "None exposed to 3rd-party apps" else cap.detectedTifHdmiInputs.joinToString { "${it.label} (${it.inputId})" })
                    CapabilityRow("Wi-Fi Multicast (SSDP / mDNS)", if (cap.wifiMulticastSupported) "Supported" else "Unavailable")
                    CapabilityRow("Hardware Video Decoders", if (cap.hardwareVideoDecoders.isEmpty()) "None detected" else cap.hardwareVideoDecoders.take(6).joinToString(" • "))
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CapabilityRow(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF151C2C))
            .padding(12.dp)
    ) {
        Text(label, color = Color(0xFF64D2FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = Color.White, fontSize = 13.sp)
    }
}
