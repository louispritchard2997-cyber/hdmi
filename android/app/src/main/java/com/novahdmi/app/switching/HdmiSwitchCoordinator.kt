package com.novahdmi.app.switching

import android.content.Context
import com.novahdmi.app.data.NovaHdmiRepository
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import com.novahdmi.app.model.TvControllerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HdmiSwitchCoordinator(
    private val context: Context,
    private val repository: NovaHdmiRepository
) {
    val samsungDriver = SamsungTvDriver(repository)
    val lgDriver = LgWebOsDriver(repository)
    val sonyDriver = SonyBraviaDriver(repository)
    val rokuDriver = RokuTvDriver()
    val androidTvDriver = AndroidTvRemoteDriver(repository)
    val homeAssistantDriver = HomeAssistantDriver(repository)
    val networkMatrixDriver = NetworkHdmiSwitchDriver()
    val broadLinkDriver = BroadLinkDriver()
    val webhookDriver = WebhookDriver()
    val androidHdmiEngine = AndroidHdmiControlEngine(context)

    suspend fun switchSource(source: HdmiSource): SwitchResult {
        val cfg = source.switchConfig
        val protocol = cfg.protocol

        if (protocol == ControlProtocol.NONE_STREAM_ONLY) {
            return SwitchResult.Unsupported(
                reason = "${source.name} is configured for In-App Stream Viewing only.",
                protocol = protocol,
                guidance = "Open Source Settings or the Setup Wizard to assign a TV controller (Samsung, LG, Sony, Roku, Home Assistant, BroadLink IR, or IP Matrix) for physical TV switching."
            )
        }

        if (protocol == ControlProtocol.HDMI_CEC_ANDROID) {
            val res = androidHdmiEngine.switchViaAndroidApis(source)
            if (res is SwitchResult.Success) repository.markSourceUsed(source.id)
            return res
        }

        if (protocol == ControlProtocol.HTTP_WEBHOOK) {
            val res = webhookDriver.triggerWebhook(source)
            if (res is SwitchResult.Success) repository.markSourceUsed(source.id)
            return res
        }

        val controllers = repository.getControllersSnapshot()
        val prefs = repository.getPreferencesSnapshot()
        val controller: TvControllerProfile? = controllers.firstOrNull { it.id == cfg.controllerId }
            ?: controllers.firstOrNull { it.id == prefs.defaultControllerId && it.protocol == protocol }
            ?: controllers.firstOrNull { it.protocol == protocol }

        if (controller == null) {
            return SwitchResult.Failure(
                error = "No ${protocol.displayName} controller profile linked to ${source.name}.",
                protocol = protocol,
                guidance = "Open Setup Wizard to discover or add your ${protocol.displayName} IP address."
            )
        }

        if (controller.macAddress.isNotBlank()) {
            withContext(Dispatchers.IO) {
                NetworkHttpClientProvider.sendWakeOnLan(controller.macAddress)
            }
        }

        val result = when (protocol) {
            ControlProtocol.SAMSUNG_TIZEN_WS -> samsungDriver.switchInput(controller, source)
            ControlProtocol.LG_WEBOS_SSAP -> lgDriver.switchInput(controller, source)
            ControlProtocol.SONY_BRAVIA_REST -> sonyDriver.switchInput(controller, source)
            ControlProtocol.ROKU_ECP -> rokuDriver.switchInput(controller, source)
            ControlProtocol.ANDROID_TV_REMOTE -> androidTvDriver.switchInput(controller, source)
            ControlProtocol.HOME_ASSISTANT -> homeAssistantDriver.switchInput(controller, source)
            ControlProtocol.NETWORK_HDMI_MATRIX -> networkMatrixDriver.switchInput(controller, source)
            ControlProtocol.BROADLINK_IR -> broadLinkDriver.sendIrCode(controller, source)
            ControlProtocol.HDMI_CEC_ANDROID,
            ControlProtocol.HTTP_WEBHOOK,
            ControlProtocol.NONE_STREAM_ONLY -> SwitchResult.Unsupported("Handled above", protocol, "")
        }

        if (result is SwitchResult.Success) {
            repository.markSourceUsed(source.id)
        }
        return result
    }
}
