package com.novahdmi.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.novahdmi.app.NovaHdmiApplication
import com.novahdmi.app.launcher.LauncherAliasManager
import com.novahdmi.app.model.AppPreferences
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.DefaultPresets
import com.novahdmi.app.model.DiscoveredNetworkDevice
import com.novahdmi.app.model.HardwareCapabilityReport
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import com.novahdmi.app.model.TvControllerProfile
import com.novahdmi.app.switching.HardwareCapabilityInspector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NovaHudNotice(
    val title: String,
    val message: String,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class NovaInternalState(
    val discoveredDevices: List<DiscoveredNetworkDevice> = emptyList(),
    val isScanning: Boolean = false,
    val isSwitching: Boolean = false,
    val hudNotice: NovaHudNotice? = null,
    val pairingStatus: String = "",
    val isPairing: Boolean = false,
    val androidTvAwaitingPin: Boolean = false,
    val learnedBroadLinkIr: String = "",
    val isLearningIr: Boolean = false,
    val capabilityReport: HardwareCapabilityReport? = null,
    val activePlayerSourceId: String? = null,
    val enabledAliasClasses: Set<String> = emptySet()
)

data class NovaUiState(
    val sources: List<HdmiSource> = DefaultPresets.initialSources(),
    val controllers: List<TvControllerProfile> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val internal: NovaInternalState = NovaInternalState()
)

class NovaHdmiViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as NovaHdmiApplication
    private val repository = app.repository
    private val discoveryEngine = app.discoveryEngine
    private val switchCoordinator = app.switchCoordinator

    private val internalState = MutableStateFlow(
        NovaInternalState(
            capabilityReport = HardwareCapabilityInspector.inspect(application),
            enabledAliasClasses = LauncherAliasManager.supportedAliases
                .filter { LauncherAliasManager.isAliasEnabled(application, it.aliasClassName) }
                .map { it.aliasClassName }
                .toSet()
        )
    )

    val uiState: StateFlow<NovaUiState> = combine(
        repository.sourcesFlow,
        repository.controllersFlow,
        repository.preferencesFlow,
        internalState
    ) { sources, controllers, prefs, internal ->
        LauncherAliasManager.syncDynamicShortcuts(app, sources)
        NovaUiState(
            sources = sources.sortedBy { it.sortOrder },
            controllers = controllers,
            preferences = prefs,
            internal = internal
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NovaUiState(internal = internalState.value)
    )

    fun clearHudNotice() {
        internalState.update { it.copy(hudNotice = null) }
    }

    fun refreshCapabilities() {
        internalState.update {
            it.copy(capabilityReport = HardwareCapabilityInspector.inspect(app))
        }
    }

    fun switchPhysicalInput(source: HdmiSource, onAutoCloseRequested: (() -> Unit)? = null) {
        viewModelScope.launch {
            internalState.update { it.copy(isSwitching = true, hudNotice = null) }
            val result = switchCoordinator.switchSource(source)
            val prefs = repository.getPreferencesSnapshot()
            when (result) {
                is SwitchResult.Success -> {
                    internalState.update {
                        it.copy(
                            isSwitching = false,
                            hudNotice = NovaHudNotice(
                                title = "Switched to ${source.name}",
                                message = result.message,
                                isError = false
                            )
                        )
                    }
                    if (prefs.autoCloseAfterPhysicalSwitch) {
                        onAutoCloseRequested?.invoke()
                    }
                }
                is SwitchResult.PairingRequired -> {
                    internalState.update {
                        it.copy(
                            isSwitching = false,
                            hudNotice = NovaHudNotice(
                                title = result.message,
                                message = result.instructions,
                                isError = true
                            )
                        )
                    }
                }
                is SwitchResult.Unsupported -> {
                    internalState.update {
                        it.copy(
                            isSwitching = false,
                            hudNotice = NovaHudNotice(
                                title = result.reason,
                                message = result.guidance,
                                isError = true
                            )
                        )
                    }
                }
                is SwitchResult.Failure -> {
                    internalState.update {
                        it.copy(
                            isSwitching = false,
                            hudNotice = NovaHudNotice(
                                title = result.error,
                                message = result.guidance.ifBlank { "Check TV network connection and power state." },
                                isError = true
                            )
                        )
                    }
                }
            }
        }
    }

    fun openStreamPlayer(source: HdmiSource) {
        viewModelScope.launch {
            repository.markSourceUsed(source.id)
            internalState.update { it.copy(activePlayerSourceId = source.id) }
        }
    }

    fun closeStreamPlayer() {
        internalState.update { it.copy(activePlayerSourceId = null) }
    }

    fun toggleFavorite(sourceId: String) {
        viewModelScope.launch {
            repository.toggleFavorite(sourceId)
        }
    }

    fun upsertSource(source: HdmiSource) {
        viewModelScope.launch {
            repository.upsertSource(source)
        }
    }

    fun deleteSource(sourceId: String) {
        viewModelScope.launch {
            repository.deleteSource(sourceId)
        }
    }

    fun upsertController(controller: TvControllerProfile, tokenOrPsk: String? = null) {
        viewModelScope.launch {
            repository.upsertController(controller)
            if (!tokenOrPsk.isNullOrBlank()) {
                repository.saveControllerToken(controller.id, tokenOrPsk)
            }
        }
    }

    fun deleteController(controllerId: String) {
        viewModelScope.launch {
            repository.deleteController(controllerId)
        }
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch {
            val current = repository.getPreferencesSnapshot()
            repository.savePreferences(transform(current))
        }
    }

    fun scanLocalNetwork() {
        viewModelScope.launch {
            internalState.update { it.copy(isScanning = true) }
            val devices = discoveryEngine.discoverAll()
            internalState.update {
                it.copy(isScanning = false, discoveredDevices = devices)
            }
        }
    }

    fun probeManualIp(ip: String) {
        viewModelScope.launch {
            internalState.update { it.copy(isScanning = true) }
            val probed = discoveryEngine.probeSingleHost(ip)
            internalState.update { state ->
                val merged = (state.discoveredDevices + probed)
                    .distinctBy { "${it.ipAddress}_${it.inferredProtocol}" }
                state.copy(isScanning = false, discoveredDevices = merged)
            }
        }
    }

    fun pairAndInspectController(
        controller: TvControllerProfile,
        authSecret: String,
        onInputsDiscovered: (List<String>) -> Unit = {}
    ) {
        viewModelScope.launch {
            internalState.update {
                it.copy(isPairing = true, pairingStatus = "Connecting to ${controller.hostIp}…", androidTvAwaitingPin = false)
            }
            repository.upsertController(controller)
            if (authSecret.isNotBlank()) {
                repository.saveControllerToken(controller.id, authSecret)
            }

            when (controller.protocol) {
                ControlProtocol.SAMSUNG_TIZEN_WS -> {
                    val res = switchCoordinator.samsungDriver.pairTv(controller)
                    handlePairResult(controller, res, emptyList(), onInputsDiscovered)
                }
                ControlProtocol.LG_WEBOS_SSAP -> {
                    val (res, inputs) = switchCoordinator.lgDriver.pairAndFetchInputs(controller)
                    handlePairResult(controller, res, inputs, onInputsDiscovered)
                }
                ControlProtocol.SONY_BRAVIA_REST -> {
                    val (res, inputs) = switchCoordinator.sonyDriver.testAndFetchInputs(controller)
                    handlePairResult(controller, res, inputs, onInputsDiscovered)
                }
                ControlProtocol.ROKU_ECP -> {
                    val (res, inputs) = switchCoordinator.rokuDriver.fetchInputs(controller)
                    handlePairResult(controller, res, inputs, onInputsDiscovered)
                }
                ControlProtocol.HOME_ASSISTANT -> {
                    val (res, entities) = switchCoordinator.homeAssistantDriver.testAndFetchMediaPlayers(controller)
                    handlePairResult(controller, res, entities, onInputsDiscovered)
                }
                ControlProtocol.ANDROID_TV_REMOTE -> {
                    if (controller.port == 1925) {
                        internalState.update {
                            it.copy(isPairing = false, pairingStatus = "Philips JointSpace configured on port 1925.")
                        }
                    } else {
                        val res = switchCoordinator.androidTvDriver.requestPairingPin(controller)
                        val awaiting = res is SwitchResult.PairingRequired
                        internalState.update {
                            it.copy(
                                isPairing = false,
                                androidTvAwaitingPin = awaiting,
                                pairingStatus = when (res) {
                                    is SwitchResult.PairingRequired -> res.instructions
                                    is SwitchResult.Failure -> "${res.error} ${res.guidance}"
                                    else -> "Ready"
                                }
                            )
                        }
                    }
                }
                else -> {
                    internalState.update {
                        it.copy(isPairing = false, pairingStatus = "Controller profile saved. Ready to test input switching.")
                    }
                }
            }
        }
    }

    fun submitAndroidTvPin(controller: TvControllerProfile, pin: String) {
        viewModelScope.launch {
            internalState.update { it.copy(isPairing = true, pairingStatus = "Verifying PIN…") }
            val res = switchCoordinator.androidTvDriver.completePairingWithPin(controller, pin)
            if (res is SwitchResult.Success) {
                repository.upsertController(controller.copy(androidTvPaired = true))
                internalState.update {
                    it.copy(
                        isPairing = false,
                        androidTvAwaitingPin = false,
                        pairingStatus = "Android TV paired successfully."
                    )
                }
            } else if (res is SwitchResult.Failure) {
                internalState.update {
                    it.copy(isPairing = false, pairingStatus = res.error)
                }
            }
        }
    }

    private suspend fun handlePairResult(
        controller: TvControllerProfile,
        result: SwitchResult,
        discoveredInputs: List<String>,
        onInputsDiscovered: (List<String>) -> Unit
    ) {
        if (discoveredInputs.isNotEmpty()) {
            repository.upsertController(controller.copy(discoveredInputs = discoveredInputs))
            onInputsDiscovered(discoveredInputs)
        }
        val statusText = when (result) {
            is SwitchResult.Success -> "${result.message} ${result.details}".trim()
            is SwitchResult.PairingRequired -> "${result.message}: ${result.instructions}"
            is SwitchResult.Unsupported -> "${result.reason} ${result.guidance}"
            is SwitchResult.Failure -> "${result.error} ${result.guidance}".trim()
        }
        internalState.update {
            it.copy(isPairing = false, pairingStatus = statusText)
        }
    }

    fun learnBroadLinkIr(controller: TvControllerProfile) {
        viewModelScope.launch {
            internalState.update { it.copy(isLearningIr = true, learnedBroadLinkIr = "") }
            val res = switchCoordinator.broadLinkDriver.learnIrCode(controller)
            res.onSuccess { b64 ->
                internalState.update {
                    it.copy(
                        isLearningIr = false,
                        learnedBroadLinkIr = b64,
                        hudNotice = NovaHudNotice("IR Code Captured", "BroadLink learned IR signal successfully.")
                    )
                }
            }.onFailure { err ->
                internalState.update {
                    it.copy(
                        isLearningIr = false,
                        hudNotice = NovaHudNotice("IR Learn Failed", err.message ?: "No IR signal captured.", isError = true)
                    )
                }
            }
        }
    }

    fun toggleLauncherAlias(aliasClassName: String, enabled: Boolean) {
        LauncherAliasManager.setAliasEnabled(app, aliasClassName, enabled)
        internalState.update { state ->
            val next = if (enabled) state.enabledAliasClasses + aliasClassName else state.enabledAliasClasses - aliasClassName
            state.copy(enabledAliasClasses = next)
        }
        updatePreferences { prefs ->
            val nextList = if (enabled) {
                (prefs.enabledLauncherAliases + aliasClassName).distinct()
            } else {
                prefs.enabledLauncherAliases.filterNot { it == aliasClassName }
            }
            prefs.copy(enabledLauncherAliases = nextList)
        }
    }

    fun getControllerToken(controllerId: String): String = repository.getControllerToken(controllerId)

    fun handleDeepLink(uri: Uri?, onOpenSetup: () -> Unit) {
        if (uri == null || uri.scheme != "novahdmi") return
        val host = uri.host?.lowercase().orEmpty()
        val targetId = uri.lastPathSegment.orEmpty()
        viewModelScope.launch {
            val sources = repository.getSourcesSnapshot()
            val match = sources.firstOrNull { it.id == targetId }
            when (host) {
                "setup" -> onOpenSetup()
                "watch" -> if (match != null) openStreamPlayer(match)
                "switch", "source" -> if (match != null) switchPhysicalInput(match)
            }
        }
    }
}
