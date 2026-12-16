package com.novahdmi.app.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.novahdmi.app.model.BackgroundStyle
import com.novahdmi.app.model.BufferPreset
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.DefaultPresets
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.ResolutionCap
import com.novahdmi.app.model.ShortcutAction
import com.novahdmi.app.model.SourceCategory
import com.novahdmi.app.model.SourceIcon
import com.novahdmi.app.model.StreamProtocol
import com.novahdmi.app.model.TvControllerProfile
import com.novahdmi.app.ui.NovaUiState
import com.novahdmi.app.ui.components.TvTextField
import com.novahdmi.app.ui.theme.NovaColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SourceEditorScreen(
    initialSource: HdmiSource?,
    uiState: NovaUiState,
    onSave: (HdmiSource) -> Unit,
    onDelete: ((String) -> Unit)?,
    onLearnBroadLinkIr: (TvControllerProfile) -> Unit,
    onTestSwitch: (HdmiSource) -> Unit,
    onBack: () -> Unit
) {
    val isNew = initialSource == null
    val base = initialSource ?: DefaultPresets.createPresetForCategory(SourceCategory.CUSTOM, 1)

    var name by remember { mutableStateOf(base.name) }
    var subtitle by remember { mutableStateOf(base.subtitle) }
    var category by remember { mutableStateOf(base.category) }
    var icon by remember { mutableStateOf(base.icon) }
    var accentHex by remember { mutableLongStateOf(base.accentColorHex) }
    var bgStyle by remember { mutableStateOf(base.backgroundStyle) }
    var isFavorite by remember { mutableStateOf(base.isFavorite) }

    var protocol by remember { mutableStateOf(base.switchConfig.protocol) }
    var controllerId by remember { mutableStateOf(base.switchConfig.controllerId) }
    var hdmiPort by remember { mutableIntStateOf(base.switchConfig.hdmiPortNumber) }
    var externalInputId by remember { mutableStateOf(base.switchConfig.externalInputId) }
    var tifInputId by remember { mutableStateOf(base.switchConfig.tifInputId) }
    var broadlinkIr by remember { mutableStateOf(base.switchConfig.broadlinkIrBase64) }
    var matrixCmd by remember { mutableStateOf(base.switchConfig.matrixCustomCommand) }
    var webhookUrl by remember { mutableStateOf(base.switchConfig.webhookUrl) }
    var webhookMethod by remember { mutableStateOf(base.switchConfig.webhookMethod) }
    var webhookBody by remember { mutableStateOf(base.switchConfig.webhookBody) }

    var streamEnabled by remember { mutableStateOf(base.streamConfig.enabled) }
    var streamUrl by remember { mutableStateOf(base.streamConfig.url) }
    var streamProto by remember { mutableStateOf(base.streamConfig.protocol) }
    var bufferPreset by remember { mutableStateOf(base.streamConfig.bufferPreset) }
    var resCap by remember { mutableStateOf(base.streamConfig.resolutionCap) }
    var audioDelayMs by remember { mutableIntStateOf(base.streamConfig.audioSyncDelayMs) }
    var rtspTcp by remember { mutableStateOf(base.streamConfig.rtspForceTcp) }
    var shortcutAction by remember { mutableStateOf(base.shortcutAction) }

    val learnedIr = uiState.internal.learnedBroadLinkIr
    LaunchedEffect(learnedIr) {
        if (learnedIr.isNotBlank()) {
            broadlinkIr = learnedIr
        }
    }

    fun buildCurrentSource(): HdmiSource = base.copy(
        name = name.ifBlank { "HDMI $hdmiPort" },
        subtitle = subtitle,
        category = category,
        icon = icon,
        accentColorHex = accentHex,
        backgroundStyle = bgStyle,
        isFavorite = isFavorite,
        shortcutAction = shortcutAction,
        switchConfig = base.switchConfig.copy(
            protocol = protocol,
            controllerId = controllerId,
            hdmiPortNumber = hdmiPort,
            externalInputId = externalInputId,
            tifInputId = tifInputId,
            broadlinkIrBase64 = broadlinkIr,
            matrixCustomCommand = matrixCmd,
            webhookUrl = webhookUrl,
            webhookMethod = webhookMethod,
            webhookBody = webhookBody
        ),
        streamConfig = base.streamConfig.copy(
            enabled = streamEnabled,
            url = streamUrl,
            protocol = streamProto,
            bufferPreset = bufferPreset,
            resolutionCap = resCap,
            audioSyncDelayMs = audioDelayMs,
            rtspForceTcp = rtspTcp
        )
    )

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
                    text = if (isNew) "Add HDMI Source" else "Configure ${base.name}",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = onBack) { Text("Cancel") }
                    if (protocol != ControlProtocol.NONE_STREAM_ONLY) {
                        OutlinedButton(onClick = { onTestSwitch(buildCurrentSource()) }) {
                            Text("Test Switch")
                        }
                    }
                    if (!isNew && onDelete != null) {
                        OutlinedButton(onClick = { onDelete(base.id) }) {
                            Text("Delete", color = NovaColors.ErrorCrimson)
                        }
                    }
                    Button(
                        onClick = { onSave(buildCurrentSource()) },
                        colors = ButtonDefaults.colors(
                            containerColor = Color(accentHex),
                            contentColor = Color.White,
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Text("Save Source", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Identity & Visual Customization
        item {
            SectionCard("Identity, Artwork & Theme") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TvTextField(
                        label = "Source Name",
                        value = name,
                        onValueChange = { name = it },
                        placeholder = "e.g. PlayStation 5, Sky Q",
                        modifier = Modifier.weight(1f)
                    )
                    TvTextField(
                        label = "Subtitle",
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        placeholder = "e.g. Living Room OLED HDMI 1",
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Device Category", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SourceCategory.entries) { cat ->
                        SelectableChip(
                            label = cat.displayName,
                            selected = category == cat,
                            accent = Color(accentHex)
                        ) {
                            category = cat
                            icon = when (cat) {
                                SourceCategory.PLAYSTATION -> SourceIcon.PLAYSTATION
                                SourceCategory.XBOX -> SourceIcon.XBOX
                                SourceCategory.NINTENDO_SWITCH -> SourceIcon.SWITCH
                                SourceCategory.SKY_TV -> SourceIcon.SKY
                                SourceCategory.VIRGIN_MEDIA -> SourceIcon.VIRGIN
                                SourceCategory.CABLE_SATELLITE -> SourceIcon.SATELLITE
                                SourceCategory.BLURAY -> SourceIcon.BLURAY
                                SourceCategory.COMPUTER -> SourceIcon.PC
                                SourceCategory.CUSTOM -> SourceIcon.CUSTOM
                                SourceCategory.HDMI_GENERIC -> SourceIcon.HDMI
                            }
                        }
                    }
                }

                Text("Tile Colour", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(DefaultPresets.accentColorOptions) { (label, hex) ->
                        SelectableChip(
                            label = label,
                            selected = accentHex == hex,
                            accent = Color(hex)
                        ) { accentHex = hex }
                    }
                }

                Text("Card Background", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BackgroundStyle.entries) { style ->
                        SelectableChip(
                            label = style.label,
                            selected = bgStyle == style,
                            accent = Color(accentHex)
                        ) { bgStyle = style }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { isFavorite = !isFavorite }) {
                        Text(if (isFavorite) "★ Favourited" else "☆ Add to Favourites")
                    }
                    OutlinedButton(onClick = {
                        val vals = ShortcutAction.entries
                        shortcutAction = vals[(vals.indexOf(shortcutAction) + 1) % vals.size]
                    }) {
                        Text("Launcher Action: ${shortcutAction.label}")
                    }
                }
            }
        }

        // Physical TV Switching Method
        item {
            SectionCard("Physical TV HDMI Switching") {
                Text("Switching Protocol", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ControlProtocol.entries) { proto ->
                        SelectableChip(
                            label = proto.displayName,
                            selected = protocol == proto,
                            accent = Color(accentHex)
                        ) { protocol = proto }
                    }
                }

                if (protocol != ControlProtocol.NONE_STREAM_ONLY) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("HDMI Port:", color = Color.White, fontSize = 14.sp)
                        (1..4).forEach { p ->
                            SelectableChip(
                                label = "HDMI $p",
                                selected = hdmiPort == p,
                                accent = Color(accentHex)
                            ) {
                                hdmiPort = p
                                if (externalInputId.startsWith("HDMI_") || externalInputId.isBlank()) {
                                    externalInputId = "HDMI_$p"
                                }
                            }
                        }
                    }

                    val matchingControllers = uiState.controllers.filter { it.protocol == protocol }
                    if (matchingControllers.isNotEmpty()) {
                        Text("Target TV / Controller Profile", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(matchingControllers, key = { it.id }) { ctrl ->
                                SelectableChip(
                                    label = "${ctrl.name} (${ctrl.hostIp})",
                                    selected = controllerId == ctrl.id,
                                    accent = Color(accentHex)
                                ) { controllerId = ctrl.id }
                            }
                        }
                    }

                    TvTextField(
                        label = "External Input / Key ID (optional override)",
                        value = externalInputId,
                        onValueChange = { externalInputId = it },
                        placeholder = "e.g. HDMI_1, KEY_HDMI1, extInput:hdmi?port=1, tvinput.hdmi1"
                    )

                    if (protocol == ControlProtocol.BROADLINK_IR) {
                        val blCtrl = uiState.controllers.firstOrNull {
                            it.id == controllerId || it.protocol == ControlProtocol.BROADLINK_IR
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                enabled = blCtrl != null && !uiState.internal.isLearningIr,
                                onClick = { if (blCtrl != null) onLearnBroadLinkIr(blCtrl) }
                            ) {
                                Text(if (uiState.internal.isLearningIr) "Point remote at BroadLink…" else "Learn IR Code")
                            }
                            if (blCtrl == null) {
                                Text("Add a BroadLink RM controller in Setup Wizard first.", color = NovaColors.WarningAmber, fontSize = 12.sp)
                            }
                        }
                        TvTextField(
                            label = "BroadLink IR Payload (Base64 or Hex)",
                            value = broadlinkIr,
                            onValueChange = { broadlinkIr = it },
                            placeholder = "Learned IR packet or Base64/Hex bytes"
                        )
                    }

                    if (protocol == ControlProtocol.NETWORK_HDMI_MATRIX) {
                        TvTextField(
                            label = "Custom Matrix TCP/HTTP Command (optional)",
                            value = matrixCmd,
                            onValueChange = { matrixCmd = it },
                            placeholder = "e.g. MT00SW0101\\r\\n or hex:aabb030101ee or http://192.168.1.50/switch?in=1"
                        )
                    }

                    if (protocol == ControlProtocol.HTTP_WEBHOOK) {
                        TvTextField(
                            label = "Webhook URL",
                            value = webhookUrl,
                            onValueChange = { webhookUrl = it },
                            placeholder = "http://192.168.1.20:8080/hdmi/1"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("GET", "POST", "PUT").forEach { m ->
                                SelectableChip(m, webhookMethod == m, Color(accentHex)) { webhookMethod = m }
                            }
                        }
                        TvTextField(
                            label = "JSON Body (for POST/PUT)",
                            value = webhookBody,
                            onValueChange = { webhookBody = it },
                            placeholder = """{"input":"hdmi_1"}"""
                        )
                    }

                    if (protocol == ControlProtocol.HDMI_CEC_ANDROID) {
                        val tifInputs = uiState.internal.capabilityReport?.detectedTifHdmiInputs.orEmpty()
                        if (tifInputs.isNotEmpty()) {
                            Text("Detected Android TV TIF Inputs", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(tifInputs, key = { it.inputId }) { tif ->
                                    SelectableChip(tif.label, tifInputId == tif.inputId, Color(accentHex)) {
                                        tifInputId = tif.inputId
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Note: Ordinary Fire Stick / Android TV apps do not hold privileged HDMI_CEC permission. Use Smart TV IP control, Home Assistant, or BroadLink IR for reliable TV port switching.",
                                color = NovaColors.WarningAmber,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // In-App HDMI Viewing (Encoder / RTSP / HLS / UDP)
        item {
            SectionCard("In-App HDMI Viewing (HDMI-to-IP Encoder / Capture Feed)") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = { streamEnabled = !streamEnabled }) {
                        Text(if (streamEnabled) "In-App Stream: ENABLED" else "Enable In-App Stream")
                    }
                    Text(
                        text = "Watches an HDMI-to-IP encoder inside Fire Stick without leaving Nova HDMI (HDCP-compliant).",
                        color = Color(0x99FFFFFF),
                        fontSize = 12.sp
                    )
                }

                if (streamEnabled) {
                    TvTextField(
                        label = "Stream URL (RTSP, HLS .m3u8, UDP MPEG-TS, HTTP)",
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        placeholder = "rtsp://192.168.1.90:554/stream1 or http://192.168.1.90/hls/live.m3u8"
                    )

                    Text("Stream Protocol", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(StreamProtocol.entries) { p ->
                            SelectableChip(p.label, streamProto == p, Color(accentHex)) { streamProto = p }
                        }
                    }

                    Text("Buffering & Latency Profile", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BufferPreset.entries) { bp ->
                            SelectableChip(bp.label, bufferPreset == bp, Color(accentHex)) { bufferPreset = bp }
                        }
                    }

                    Text("Max Resolution Cap", color = Color(0xCCFFFFFF), fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ResolutionCap.entries) { rc ->
                            SelectableChip(rc.label, resCap == rc, Color(accentHex)) { resCap = rc }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(onClick = { audioDelayMs = (audioDelayMs - 25).coerceAtLeast(0) }) {
                            Text("Audio Sync -25ms")
                        }
                        Text("Audio Delay: +${audioDelayMs}ms", color = Color.White, fontSize = 14.sp)
                        OutlinedButton(onClick = { audioDelayMs = (audioDelayMs + 25).coerceAtMost(500) }) {
                            Text("Audio Sync +25ms")
                        }
                        OutlinedButton(onClick = { rtspTcp = !rtspTcp }) {
                            Text(if (rtspTcp) "RTSP Transport: TCP" else "RTSP Transport: UDP")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF101521))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(20.dp))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        content()
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SelectableChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.colors(
            containerColor = if (selected) accent else Color(0xFF1B2335),
            contentColor = Color.White,
            focusedContainerColor = Color.White,
            focusedContentColor = Color.Black
        )
    ) {
        Text(label, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}
