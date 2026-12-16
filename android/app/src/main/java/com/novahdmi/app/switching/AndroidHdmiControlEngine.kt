package com.novahdmi.app.switching

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputManager
import androidx.core.content.ContextCompat
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult

class AndroidHdmiControlEngine(private val context: Context) {

    fun switchViaAndroidApis(source: HdmiSource): SwitchResult {
        val hasCecPerm = ContextCompat.checkSelfPermission(
            context,
            "android.permission.HDMI_CEC"
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        // 1. Check if device has TvInputManager TIF HDMI passthrough inputs (on Android TV panels)
        val tifInputId = source.switchConfig.tifInputId.trim()
        val tvInputManager = runCatching {
            context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        }.getOrNull()

        if (tifInputId.isNotBlank() && tvInputManager != null) {
            val matching = runCatching {
                tvInputManager.tvInputList.firstOrNull { it.id == tifInputId }
            }.getOrNull()

            if (matching != null) {
                val launched = runCatching {
                    val channelUri = TvContract.buildChannelUriForPassthroughInput(matching.id)
                    val intent = Intent(Intent.ACTION_VIEW, channelUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)

                if (launched) {
                    return SwitchResult.Success(
                        message = "Launched Android TV TIF passthrough input: ${matching.loadLabel(context)}",
                        protocol = ControlProtocol.HDMI_CEC_ANDROID
                    )
                }
            }
        }

        // 2. Probe HdmiControlManager if system-level permission was granted (e.g., OEM / privileged build)
        if (hasCecPerm) {
            val cecInvoked = tryInvokeHdmiControlPortSelect(source.switchConfig.hdmiPortNumber)
            if (cecInvoked) {
                return SwitchResult.Success(
                    message = "Sent HDMI-CEC port select for HDMI ${source.switchConfig.hdmiPortNumber}",
                    protocol = ControlProtocol.HDMI_CEC_ANDROID
                )
            }
        }

        // 3. Honest hardware/platform limitation report (never fake or simulate success)
        val isFireStick = android.os.Build.MANUFACTURER.equals("Amazon", ignoreCase = true)
        return SwitchResult.Unsupported(
            reason = if (isFireStick) {
                "Amazon Fire OS restricts android.permission.HDMI_CEC to system apps."
            } else {
                "Android restricts direct HdmiControlManager input switching to system/privileged apps."
            },
            protocol = ControlProtocol.HDMI_CEC_ANDROID,
            guidance = "On standard Fire Stick or Android TV boxes, use Smart TV IP Control (Samsung, LG, Sony, Roku, Android TV Remote), Home Assistant, BroadLink IR, or an IP HDMI Matrix to switch TV ports."
        )
    }

    private fun tryInvokeHdmiControlPortSelect(portNumber: Int): Boolean {
        return runCatching {
            val mgr = context.getSystemService("hdmi_control") ?: return false
            val playbackClientMethod = mgr.javaClass.getMethod("getPlaybackClient")
            val playbackClient = playbackClientMethod.invoke(mgr)
            if (playbackClient != null) {
                val oneTouchMethod = playbackClient.javaClass.methods.firstOrNull {
                    it.name == "oneTouchPlay" && it.parameterCount == 1
                }
                if (oneTouchMethod != null) {
                    oneTouchMethod.invoke(playbackClient, null)
                    return true
                }
            }
            val tvClientMethod = mgr.javaClass.getMethod("getTvClient")
            val tvClient = tvClientMethod.invoke(mgr)
            if (tvClient != null) {
                val portSelect = tvClient.javaClass.methods.firstOrNull {
                    it.name == "portSelect" && it.parameterCount == 2
                }
                if (portSelect != null) {
                    portSelect.invoke(tvClient, portNumber, null)
                    return true
                }
            }
            false
        }.getOrDefault(false)
    }
}
