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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.DefaultPresets
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SourceCategory
import com.novahdmi.app.model.SourceIcon
import com.novahdmi.app.model.TvControllerProfile
import com.novahdmi.app.ui.NovaUiState
import com.novahdmi.app.ui.components.TvTextField
import com.novahdmi.app.ui.theme.NovaColors
import java.util.UUID

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SetupWizardScreen(
    uiState: NovaUiState,
    onScanNetwork: () -> Unit,
    onProbeIp: (String) -> Unit,
    onPairController: (TvControllerProfile, String, (List<String>) -> Unit) -> Unit,
    onSubmitAndroidTvPin: (TvControllerProfile, String) -> Unit,
    onSaveController: (TvControllerProfile, String?) -> Unit,
    onSaveSources: (List<HdmiSource>) -> Unit,
    onTestSwitch: (HdmiSource) -> Unit,
    onFinish: () -> Unit
) {
    val accent = Color(uiState.preferences.accentColorHex)
    var step by remember { mutableIntStateOf(1) }

    var selectedProtocol by remember { mutableStateOf(ControlProtocol.SAMSUNG_TIZEN_WS) }
    var controllerId by remember { mutableStateOf("ctrl_${UUID.randomUUID().toString().take(6)}") }
    var controllerName by remember { mutableStateOf("Living Room TV") }
    var hostIp by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("8002") }
    var macAddress by remember { mutableStateOf("") }
    var authSecret by remember { mutableStateOf("") }
    var entityId by remember { mutableStateOf("") }
    var androidTvPin by remember { mutableStateOf("") }
    var discoveredInputs by remember { mutableStateOf<List<String>>(emptyList()) }

    // Step 4-5 source mapping (HDMI 1..4)
    var portNames by remember {
        mutableStateOf(
            mutableMapOf(
                1 to "HDMI 1",
                2 to "HDMI 2",
                3 to "HDMI 3",
                4 to "HDMI 4"
            )
        )
    }
    var portCategories by remember {
        mutableStateOf(
            mutableMapOf(
                1 to SourceCategory.PLAYSTATION,
                2 to SourceCategory.SKY_TV,
                3 to SourceCategory.XBOX,
                4 to SourceCategory.COMPUTER
            )
        )
    }
    var portStreams by remember {
        mutableStateOf(
            mutableMapOf(
                1 to "",
                2 to "",
                3 to "",
                4 to ""
            )
        )
    }

    fun currentControllerProfile(): TvControllerProfile = TvControllerProfile(
        id = controllerId,
        name = controllerName.ifBlank { selectedProtocol.displayName },
        manufacturer = selectedProtocol.displayName,
        protocol = selectedProtocol,
        hostIp = hostIp.trim(),
        port = portText.toIntOrNull() ?: selectedProtocol.defaultPort,
        useTls = selectedProtocol == ControlProtocol.SAMSUNG_TIZEN_WS && (portText.toIntOrNull() ?: 8002) == 8002,
        macAddress = macAddress.trim(),
        entityId = entityId.trim(),
        discoveredInputs = discoveredInputs
    )

    fun buildWizardSources(): List<HdmiSource> {
        val existing = uiState.sources.associateBy { it.id }.toMutableMap()
        (1..4).forEach { p ->
            val sourceId = "hdmi_$p"
            val cat = portCategories[p] ?: SourceCategory.HDMI_GENERIC
            val preset = DefaultPresets.createPresetForCategory(
                category = cat,
                portNumber = p,
                controllerId = controllerId,
                protocol = selectedProtocol
            )
            val discoveredInputId = discoveredInputs.getOrNull(p - 1)?.substringBefore("|")
                ?: when (selectedProtocol) {
                    ControlProtocol.SAMSUNG_TIZEN_WS -> "KEY_HDMI$p"
                    ControlProtocol.SONY_BRAVIA_REST -> "extInput:hdmi?port=$p"
                    ControlProtocol.ROKU_ECP -> "tvinput.hdmi$p"
                    else -> "HDMI_$p"
                }
            val streamUrl = portStreams[p].orEmpty().trim()
            val prev = existing[sourceId]
            existing[sourceId] = (prev ?: preset).copy(
                id = sourceId,
                name = portNames[p]?.ifBlank { "HDMI $p" } ?: "HDMI $p",
                category = cat,
                icon = categoryToIcon(cat),
                sortOrder = p - 1,
                switchConfig = (prev?.switchConfig ?: preset.switchConfig).copy(
                    protocol = selectedProtocol,
                    controllerId = controllerId,
                    hdmiPortNumber = p,
                    externalInputId = discoveredInputId
                ),
                streamConfig = (prev?.streamConfig ?: preset.streamConfig).copy(
                    enabled = streamUrl.isNotBlank(),
                    url = streamUrl
                )
            )
        }
        return existing.values.sortedBy { it.sortOrder }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaColors.DeepObsidian),
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 30.dp),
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
                        text = "TV & Source Setup Wizard",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Step $step of 7 • ${stepTitle(step)}",
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (step > 1) {
                        OutlinedButton(onClick = { step-- }) { Text("Previous") }
                    }
                    OutlinedButton(onClick = onFinish) { Text("Close Wizard") }
                }
            }
        }

        // Hardware compatibility quick banner
        item {
            val cap = uiState.internal.capabilityReport
            if (cap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF101827))
                        .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    val deviceSummary = "${cap.manufacturer} ${cap.deviceModel} (API ${cap.apiLevel})"
                    val cecNote = if (cap.hasHdmiCecPermission) {
                        "System HDMI_CEC permission granted."
                    } else {
                        "HDMI_CEC restricted to system apps on this OS — use Smart TV IP, Home Assistant, BroadLink IR, or IP Matrix for TV switching, or In-App Encoder Streams."
                    }
                    Text(
                        text = "Detected Hardware: $deviceSummary • $cecNote",
                        color = Color(0xCCFFFFFF),
                        fontSize = 12.sp
                    )
                }
            }
        }

        when (step) {
            1 -> {
                item {
                    SectionCard("1. Select Your Television or HDMI Controller") {
                        Text(
                            text = "Physical TV switching changes your TV's HDMI input. Choose 'In-App Stream Only' if you only want to watch an HDMI-to-IP video encoder inside Fire Stick.",
                            color = Color(0xBBFFFFFF),
                            fontSize = 13.sp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ControlProtocol.entries.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowItems.forEach { proto ->
                                        val isSel = selectedProtocol == proto
                                        Button(
                                            onClick = {
                                                selectedProtocol = proto
                                                portText = proto.defaultPort.toString()
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.colors(
                                                containerColor = if (isSel) accent else Color(0xFF182032),
                                                contentColor = Color.White,
                                                focusedContainerColor = Color.White,
                                                focusedContentColor = Color.Black
                                            )
                                        ) {
                                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                                Text(proto.displayName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                                Text(proto.description, fontSize = 11.sp, color = Color(0xBBFFFFFF), maxLines = 2)
                                            }
                                        }
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                if (selectedProtocol == ControlProtocol.NONE_STREAM_ONLY) {
                                    step = 4
                                } else {
                                    step = 2
                                    onScanNetwork()
                                }
                            }
                        ) {
                            Text("Continue")
                        }
                    }
                }
            }

            2 -> {
                item {
                    SectionCard("2. Discover Compatible Devices on Local Network") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = onScanNetwork,
                                enabled = !uiState.internal.isScanning
                            ) {
                                Text(if (uiState.internal.isScanning) "Scanning LAN…" else "Scan Local Network")
                            }
                            if (uiState.internal.isScanning) {
                                CircularProgressIndicator(color = accent)
                            }
                        }

                        if (uiState.internal.discoveredDevices.isNotEmpty()) {
                            Text("Discovered Devices", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            uiState.internal.discoveredDevices.forEach { dev ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFF161D2D))
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${dev.friendlyName} (${dev.inferredProtocol.displayName})", color = Color.White, fontWeight = FontWeight.SemiBold)
                                        Text("${dev.ipAddress}:${dev.port} • ${dev.manufacturer} ${dev.modelName} • via ${dev.discoveryMethod}", color = Color(0xAAFFFFFF), fontSize = 12.sp)
                                    }
                                    Button(onClick = {
                                        selectedProtocol = dev.inferredProtocol
                                        controllerName = dev.friendlyName
                                        hostIp = dev.ipAddress
                                        portText = dev.port.toString()
                                        macAddress = dev.macAddress
                                        step = 3
                                    }) {
                                        Text("Select Device")
                                    }
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            TvTextField(
                                label = "Manual Device IP / Host",
                                value = hostIp,
                                onValueChange = { hostIp = it },
                                placeholder = "e.g. 192.168.1.45",
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = { if (hostIp.isNotBlank()) onProbeIp(hostIp) }) {
                                Text("Probe IP")
                            }
                            Button(
                                enabled = hostIp.isNotBlank() || selectedProtocol == ControlProtocol.HDMI_CEC_ANDROID || selectedProtocol == ControlProtocol.HTTP_WEBHOOK,
                                onClick = { step = 3 }
                            ) {
                                Text("Next: Pair")
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    SectionCard("3. Pair & Authenticate (${selectedProtocol.displayName})") {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            TvTextField(
                                label = "Controller Name",
                                value = controllerName,
                                onValueChange = { controllerName = it },
                                modifier = Modifier.weight(1f)
                            )
                            TvTextField(
                                label = "IP Address / Host",
                                value = hostIp,
                                onValueChange = { hostIp = it },
                                modifier = Modifier.weight(1f)
                            )
                            TvTextField(
                                label = "Port",
                                value = portText,
                                onValueChange = { portText = it },
                                modifier = Modifier.width(140.dp)
                            )
                        }

                        when (selectedProtocol) {
                            ControlProtocol.SONY_BRAVIA_REST -> {
                                TvTextField(
                                    label = "Sony Pre-Shared Key (PSK)",
                                    value = authSecret,
                                    onValueChange = { authSecret = it },
                                    placeholder = "PSK configured in BRAVIA IP Control settings"
                                )
                            }
                            ControlProtocol.HOME_ASSISTANT -> {
                                TvTextField(
                                    label = "Long-Lived Access Token",
                                    value = authSecret,
                                    onValueChange = { authSecret = it },
                                    placeholder = "eyJhbGciOiJIUzI1NiIs..."
                                )
                                TvTextField(
                                    label = "Target media_player / script entity_id",
                                    value = entityId,
                                    onValueChange = { entityId = it },
                                    placeholder = "media_player.living_room_tv"
                                )
                            }
                            ControlProtocol.SAMSUNG_TIZEN_WS,
                            ControlProtocol.LG_WEBOS_SSAP -> {
                                TvTextField(
                                    label = "TV Wi-Fi MAC (optional, for Wake-on-LAN)",
                                    value = macAddress,
                                    onValueChange = { macAddress = it },
                                    placeholder = "AA:BB:CC:DD:EE:FF"
                                )
                                Text(
                                    text = "Click 'Pair & Discover Inputs' and accept the permission prompt on your TV screen.",
                                    color = Color(0xCCFFFFFF),
                                    fontSize = 13.sp
                                )
                            }
                            else -> Unit
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                enabled = !uiState.internal.isPairing,
                                onClick = {
                                    val profile = currentControllerProfile()
                                    onPairController(profile, authSecret) { inputs ->
                                        discoveredInputs = inputs
                                        if (selectedProtocol == ControlProtocol.HOME_ASSISTANT && entityId.isBlank() && inputs.isNotEmpty()) {
                                            entityId = inputs.first().substringBefore("|")
                                        }
                                    }
                                }
                            ) {
                                Text(if (uiState.internal.isPairing) "Pairing…" else "Pair & Discover Inputs")
                            }

                            Button(onClick = {
                                onSaveController(currentControllerProfile(), authSecret.takeIf { it.isNotBlank() })
                                step = 4
                            }) {
                                Text("Continue to HDMI Inputs")
                            }
                        }

                        if (uiState.internal.androidTvAwaitingPin) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                TvTextField(
                                    label = "Android TV 6-Char Hex PIN",
                                    value = androidTvPin,
                                    onValueChange = { androidTvPin = it },
                                    placeholder = "e.g. A1B2C3",
                                    modifier = Modifier.weight(1f)
                                )
                                Button(onClick = {
                                    onSubmitAndroidTvPin(currentControllerProfile(), androidTvPin)
                                }) {
                                    Text("Confirm PIN")
                                }
                            }
                        }

                        if (uiState.internal.pairingStatus.isNotBlank()) {
                            Text(
                                text = uiState.internal.pairingStatus,
                                color = Color(0xFF64D2FF),
                                fontSize = 13.sp
                            )
                        }

                        if (discoveredInputs.isNotEmpty()) {
                            Text("Detected Inputs/Entities:", color = Color.White, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(discoveredInputs) { item ->
                                    SelectableChip(item.substringAfter("|"), entityId == item.substringBefore("|"), accent) {
                                        if (selectedProtocol == ControlProtocol.HOME_ASSISTANT) {
                                            entityId = item.substringBefore("|")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4, 5 -> {
                item {
                    SectionCard("${step}. Configure HDMI Inputs, Names & Device Icons") {
                        (1..4).forEach { port ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF151C2C))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("HDMI $port", color = accent, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    TvTextField(
                                        label = "Display Name",
                                        value = portNames[port] ?: "HDMI $port",
                                        onValueChange = { newName ->
                                            portNames = portNames.toMutableMap().apply { put(port, newName) }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(SourceCategory.entries) { cat ->
                                        SelectableChip(
                                            label = cat.displayName,
                                            selected = portCategories[port] == cat,
                                            accent = accent
                                        ) {
                                            portCategories = portCategories.toMutableMap().apply { put(port, cat) }
                                            if (portNames[port].orEmpty().startsWith("HDMI ")) {
                                                portNames = portNames.toMutableMap().apply { put(port, cat.displayName) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = {
                                onSaveSources(buildWizardSources())
                                step = 6
                            }) {
                                Text("Save & Test Switching")
                            }
                        }
                    }
                }
            }

            6 -> {
                item {
                    val configuredSources = buildWizardSources().take(4)
                    SectionCard("6. Test Physical TV Input Switching") {
                        Text(
                            text = "Tap any source below to test switching your television's physical HDMI port using ${selectedProtocol.displayName}.",
                            color = Color(0xCCFFFFFF),
                            fontSize = 13.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            configuredSources.forEach { src ->
                                Button(onClick = { onTestSwitch(src) }) {
                                    Text("Test ${src.name}")
                                }
                            }
                        }
                        val notice = uiState.internal.hudNotice
                        if (notice != null) {
                            Text(
                                text = "${notice.title}: ${notice.message}",
                                color = if (notice.isError) NovaColors.ErrorCrimson else NovaColors.SuccessGreen,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(onClick = { step = 7 }) {
                            Text("Next: Optional In-App Video Streams")
                        }
                    }
                }
            }

            7 -> {
                item {
                    SectionCard("7. Configure Optional HDMI-to-IP Video Streams") {
                        Text(
                            text = "If you use an HDMI-to-IP hardware encoder (RTSP, HLS, UDP, HTTP), enter its stream URL to watch directly inside Fire Stick without switching TV inputs.",
                            color = Color(0xCCFFFFFF),
                            fontSize = 13.sp
                        )
                        (1..4).forEach { port ->
                            TvTextField(
                                label = "${portNames[port] ?: "HDMI $port"} Stream URL (optional)",
                                value = portStreams[port].orEmpty(),
                                onValueChange = { url ->
                                    portStreams = portStreams.toMutableMap().apply { put(port, url) }
                                },
                                placeholder = "rtsp://192.168.1.90:554/stream$port"
                            )
                        }
                        Button(
                            onClick = {
                                onSaveController(currentControllerProfile(), authSecret.takeIf { it.isNotBlank() })
                                onSaveSources(buildWizardSources())
                                onFinish()
                            },
                            colors = ButtonDefaults.colors(
                                containerColor = accent,
                                contentColor = Color.White,
                                focusedContainerColor = Color.White,
                                focusedContentColor = Color.Black
                            )
                        ) {
                            Text("Finish Setup", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun stepTitle(step: Int): String = when (step) {
    1 -> "TV Manufacturer & Protocol"
    2 -> "Local Network Discovery"
    3 -> "Pair & Authenticate"
    4 -> "HDMI Ports"
    5 -> "Names & Device Icons"
    6 -> "Test Input Switching"
    else -> "Optional Network Streams"
}

private fun categoryToIcon(cat: SourceCategory): SourceIcon = when (cat) {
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
