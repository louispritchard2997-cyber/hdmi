package com.novahdmi.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class SourceCategory(val displayName: String) {
    HDMI_GENERIC("HDMI Input"),
    PLAYSTATION("PlayStation"),
    XBOX("Xbox"),
    NINTENDO_SWITCH("Nintendo Switch"),
    SKY_TV("Sky TV"),
    VIRGIN_MEDIA("Virgin Media"),
    CABLE_SATELLITE("Cable & Satellite"),
    BLURAY("Blu-ray Player"),
    COMPUTER("Computer / PC"),
    CUSTOM("Custom Device")
}

@Serializable
enum class SourceIcon(val label: String) {
    HDMI("HDMI Port"),
    PLAYSTATION("PlayStation"),
    XBOX("Xbox"),
    SWITCH("Switch"),
    SKY("Sky TV"),
    VIRGIN("Virgin Media"),
    SATELLITE("Satellite / Cable"),
    BLURAY("Blu-ray Disc"),
    PC("Computer"),
    CUSTOM("Custom")
}

@Serializable
enum class BackgroundStyle(val label: String, val startHex: Long, val endHex: Long) {
    OBSIDIAN_GLASS("Obsidian Glass", 0xFF0A0E17, 0xFF151E30),
    ROYAL_BLUE("Midnight Blue", 0xFF07132C, 0xFF0F2D5E),
    EMERALD_PULSE("Emerald Dark", 0xFF061A12, 0xFF0D3824),
    CRIMSON_GLOW("Crimson Cinema", 0xFF21080E, 0xFF47111C),
    AMBER_CINEMA("Warm Ember", 0xFF1F1206, 0xFF44250B),
    VIOLET_NEBULA("Violet Nebula", 0xFF160B28, 0xFF33185E),
    TEAL_STUDIO("Studio Teal", 0xFF071B20, 0xFF0E3D47),
    PURE_BLACK("OLED Matte", 0xFF000000, 0xFF0D1017)
}

@Serializable
enum class ControlProtocol(
    val displayName: String,
    val description: String,
    val defaultPort: Int,
    val supportsDiscovery: Boolean
) {
    NONE_STREAM_ONLY(
        displayName = "In-App Stream Only",
        description = "Watch an HDMI-to-IP video feed directly inside Nova HDMI without switching the TV.",
        defaultPort = 0,
        supportsDiscovery = false
    ),
    HDMI_CEC_ANDROID(
        displayName = "Android HDMI-CEC / TIF",
        description = "Uses Android TvInputManager & HdmiControlManager where OEM/system privileges permit.",
        defaultPort = 0,
        supportsDiscovery = false
    ),
    SAMSUNG_TIZEN_WS(
        displayName = "Samsung Smart TV",
        description = "Local WebSocket remote API (ports 8001/8002) with TV pairing token.",
        defaultPort = 8002,
        supportsDiscovery = true
    ),
    LG_WEBOS_SSAP(
        displayName = "LG webOS TV",
        description = "SSAP WebSocket protocol (ports 3000/3001) with ssap://tv/switchInput.",
        defaultPort = 3000,
        supportsDiscovery = true
    ),
    SONY_BRAVIA_REST(
        displayName = "Sony BRAVIA TV",
        description = "BRAVIA JSON-RPC /sony/avContent API with Pre-Shared Key (PSK).",
        defaultPort = 80,
        supportsDiscovery = true
    ),
    ROKU_ECP(
        displayName = "Roku TV (ECP)",
        description = "Roku External Control Protocol over HTTP port 8060.",
        defaultPort = 8060,
        supportsDiscovery = true
    ),
    ANDROID_TV_REMOTE(
        displayName = "Android TV / Google TV",
        description = "Android TV Remote v2 (mTLS 6466/6467) & Philips JointSpace.",
        defaultPort = 6466,
        supportsDiscovery = true
    ),
    HOME_ASSISTANT(
        displayName = "Home Assistant",
        description = "Calls media_player.select_source, remote, or script via REST API.",
        defaultPort = 8123,
        supportsDiscovery = true
    ),
    NETWORK_HDMI_MATRIX(
        displayName = "Network HDMI Switch / Matrix",
        description = "Direct TCP socket or HTTP control for TESmart, OREI, or IP HDMI matrices.",
        defaultPort = 5000,
        supportsDiscovery = false
    ),
    BROADLINK_IR(
        displayName = "BroadLink IR Blaster",
        description = "Local UDP AES-encrypted IR control for BroadLink RM3/RM4/Pro.",
        defaultPort = 80,
        supportsDiscovery = true
    ),
    HTTP_WEBHOOK(
        displayName = "Custom HTTP Webhook",
        description = "Configurable GET/POST/PUT HTTP command with custom headers and JSON body.",
        defaultPort = 80,
        supportsDiscovery = false
    )
}

@Serializable
enum class StreamProtocol(val label: String) {
    AUTO("Auto Detect"),
    RTSP("RTSP (Encoder / Camera)"),
    HLS("HLS (.m3u8)"),
    UDP("UDP MPEG-TS"),
    HTTP_TS("HTTP MPEG-TS"),
    HTTP_VIDEO("HTTP Video Stream")
}

@Serializable
enum class BufferPreset(
    val label: String,
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val playbackMs: Int,
    val rebufferMs: Int
) {
    ULTRA_LOW("Ultra Low (~150ms)", 150, 450, 100, 200),
    LOW_LATENCY("Low Latency (~350ms)", 350, 900, 200, 400),
    BALANCED("Balanced (~1000ms)", 1000, 2500, 500, 1000),
    SMOOTH("Smooth (~2500ms)", 2500, 6000, 1200, 2000)
}

@Serializable
enum class ResolutionCap(val label: String, val maxWidth: Int, val maxHeight: Int) {
    NATIVE("Native / Auto", Int.MAX_VALUE, Int.MAX_VALUE),
    UHD_4K("4K 2160p", 3840, 2160),
    FHD_1080("1080p Full HD", 1920, 1080),
    HD_720("720p HD", 1280, 720),
    SD_480("480p SD", 854, 480)
}

@Serializable
enum class AnimationQuality(val label: String) {
    FLUID("Fluid (Recommended)"),
    REDUCED("Reduced (Fire Stick Lite / Older)"),
    OFF("Off (Instant Focus)")
}

@Serializable
enum class ShortcutAction(val label: String) {
    SWITCH_PHYSICAL("Switch TV HDMI Input"),
    WATCH_IN_APP("Watch In-App Stream"),
    SWITCH_AND_CLOSE("Switch TV & Exit App")
}

@Serializable
data class StreamConfig(
    val enabled: Boolean = false,
    val url: String = "",
    val protocol: StreamProtocol = StreamProtocol.AUTO,
    val rtspForceTcp: Boolean = true,
    val bufferPreset: BufferPreset = BufferPreset.LOW_LATENCY,
    val useCustomBuffer: Boolean = false,
    val customMinBufferMs: Int = 350,
    val customMaxBufferMs: Int = 900,
    val resolutionCap: ResolutionCap = ResolutionCap.NATIVE,
    val audioSyncDelayMs: Int = 0,
    val mutedPreview: Boolean = true,
    val hardwareDecodePreferred: Boolean = true
) {
    fun effectiveMinBufferMs(): Int = if (useCustomBuffer) customMinBufferMs.coerceIn(50, 10000) else bufferPreset.minBufferMs
    fun effectiveMaxBufferMs(): Int = if (useCustomBuffer) customMaxBufferMs.coerceAtLeast(effectiveMinBufferMs() + 100) else bufferPreset.maxBufferMs
    fun effectivePlaybackMs(): Int = if (useCustomBuffer) (effectiveMinBufferMs() * 0.6f).toInt().coerceAtLeast(50) else bufferPreset.playbackMs
    fun effectiveRebufferMs(): Int = if (useCustomBuffer) effectiveMinBufferMs() else bufferPreset.rebufferMs
}

@Serializable
data class SwitchCommandConfig(
    val protocol: ControlProtocol = ControlProtocol.NONE_STREAM_ONLY,
    val controllerId: String = "",
    val hdmiPortNumber: Int = 1,
    val externalInputId: String = "",
    val tifInputId: String = "",
    val broadlinkIrBase64: String = "",
    val matrixCustomCommand: String = "",
    val webhookUrl: String = "",
    val webhookMethod: String = "POST",
    val webhookHeadersJson: String = "",
    val webhookBody: String = ""
)

@Serializable
data class HdmiSource(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val category: SourceCategory = SourceCategory.HDMI_GENERIC,
    val icon: SourceIcon = SourceIcon.HDMI,
    val accentColorHex: Long = 0xFF0A84FF,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.OBSIDIAN_GLASS,
    val customBackgroundUri: String = "",
    val isFavorite: Boolean = false,
    val lastUsedEpochMs: Long = 0L,
    val sortOrder: Int = 0,
    val switchConfig: SwitchCommandConfig = SwitchCommandConfig(),
    val streamConfig: StreamConfig = StreamConfig(),
    val shortcutAction: ShortcutAction = ShortcutAction.SWITCH_PHYSICAL
) {
    val hasPhysicalSwitch: Boolean
        get() = switchConfig.protocol != ControlProtocol.NONE_STREAM_ONLY

    val hasInAppStream: Boolean
        get() = streamConfig.enabled && streamConfig.url.isNotBlank()
}

@Serializable
data class TvControllerProfile(
    val id: String,
    val name: String,
    val manufacturer: String,
    val protocol: ControlProtocol,
    val hostIp: String,
    val port: Int = protocol.defaultPort,
    val useTls: Boolean = protocol == ControlProtocol.SAMSUNG_TIZEN_WS,
    val macAddress: String = "",
    val entityId: String = "",
    val broadlinkDeviceType: Int = 0x2737,
    val androidTvPaired: Boolean = false,
    val discoveredInputs: List<String> = emptyList()
)

@Serializable
data class AppPreferences(
    val darkModePureOled: Boolean = false,
    val accentColorHex: Long = 0xFF0A84FF,
    val globalBackgroundStyle: BackgroundStyle = BackgroundStyle.OBSIDIAN_GLASS,
    val animationQuality: AnimationQuality = AnimationQuality.FLUID,
    val liveHeroPreviewsEnabled: Boolean = true,
    val autoCloseAfterPhysicalSwitch: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val defaultControllerId: String = "",
    val enabledLauncherAliases: List<String> = emptyList()
)

@Serializable
data class DiscoveredNetworkDevice(
    val id: String,
    val friendlyName: String,
    val manufacturer: String,
    val modelName: String,
    val ipAddress: String,
    val port: Int,
    val inferredProtocol: ControlProtocol,
    val discoveryMethod: String,
    val macAddress: String = "",
    val extraInfo: String = ""
)

data class HardwareCapabilityReport(
    val deviceModel: String,
    val manufacturer: String,
    val androidVersion: String,
    val apiLevel: Int,
    val isFireTv: Boolean,
    val isAndroidTv: Boolean,
    val hasLeanbackFeature: Boolean,
    val hasHdmiCecFeature: Boolean,
    val hasHdmiCecPermission: Boolean,
    val hdmiControlServiceAvailable: Boolean,
    val tvInputServiceAvailable: Boolean,
    val detectedTifHdmiInputs: List<TifHdmiInput>,
    val hardwareVideoDecoders: List<String>,
    val wifiMulticastSupported: Boolean
)

data class TifHdmiInput(
    val inputId: String,
    val label: String,
    val parentId: String?
)

sealed class SwitchResult {
    data class Success(
        val message: String,
        val protocol: ControlProtocol,
        val details: String = ""
    ) : SwitchResult()

    data class PairingRequired(
        val message: String,
        val protocol: ControlProtocol,
        val instructions: String
    ) : SwitchResult()

    data class Unsupported(
        val reason: String,
        val protocol: ControlProtocol,
        val guidance: String
    ) : SwitchResult()

    data class Failure(
        val error: String,
        val protocol: ControlProtocol,
        val guidance: String = ""
    ) : SwitchResult()
}
