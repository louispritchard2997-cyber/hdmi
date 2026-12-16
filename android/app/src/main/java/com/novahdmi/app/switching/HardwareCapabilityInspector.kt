package com.novahdmi.app.switching

import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodecList
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.novahdmi.app.model.HardwareCapabilityReport
import com.novahdmi.app.model.TifHdmiInput

object HardwareCapabilityInspector {

    fun inspect(context: Context): HardwareCapabilityReport {
        val pm = context.packageManager
        val manufacturer = Build.MANUFACTURER ?: "Unknown"
        val model = Build.MODEL ?: "Unknown"
        val isFireTv = manufacturer.equals("Amazon", ignoreCase = true) ||
            model.startsWith("AFT", ignoreCase = true)
        val hasLeanback = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val hasCecFeature = pm.hasSystemFeature("android.hardware.hdmi.cec")

        val hasCecPerm = ContextCompat.checkSelfPermission(
            context,
            "android.permission.HDMI_CEC"
        ) == PackageManager.PERMISSION_GRANTED

        val hdmiControlService = runCatching {
            context.getSystemService("hdmi_control") != null
        }.getOrDefault(false)

        val tvInputManager = runCatching {
            context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        }.getOrNull()

        val tifInputs = mutableListOf<TifHdmiInput>()
        if (tvInputManager != null) {
            runCatching {
                tvInputManager.tvInputList.forEach { info ->
                    if (info.type == TvInputInfo.TYPE_HDMI) {
                        val label = info.loadLabel(context)?.toString()?.takeIf { it.isNotBlank() }
                            ?: info.id
                        tifInputs.add(
                            TifHdmiInput(
                                inputId = info.id,
                                label = label,
                                parentId = info.parentId
                            )
                        )
                    }
                }
            }
        }

        val hwDecoders = detectHardwareVideoDecoders()

        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastSupported = wifiManager != null

        return HardwareCapabilityReport(
            deviceModel = model,
            manufacturer = manufacturer,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            apiLevel = Build.VERSION.SDK_INT,
            isFireTv = isFireTv,
            isAndroidTv = hasLeanback && !isFireTv,
            hasLeanbackFeature = hasLeanback,
            hasHdmiCecFeature = hasCecFeature,
            hasHdmiCecPermission = hasCecPerm,
            hdmiControlServiceAvailable = hdmiControlService,
            tvInputServiceAvailable = tvInputManager != null,
            detectedTifHdmiInputs = tifInputs,
            hardwareVideoDecoders = hwDecoders,
            wifiMulticastSupported = multicastSupported
        )
    }

    private fun detectHardwareVideoDecoders(): List<String> {
        val found = linkedSetOf<String>()
        runCatching {
            val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
            for (info in codecList.codecInfos) {
                if (info.isEncoder) continue
                val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.isHardwareAccelerated
                } else {
                    !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                        !info.name.startsWith("c2.android.", ignoreCase = true)
                }
                if (!isHw) continue
                for (type in info.supportedTypes) {
                    when {
                        type.equals("video/avc", ignoreCase = true) -> found.add("H.264 / AVC (${info.name})")
                        type.equals("video/hevc", ignoreCase = true) -> found.add("H.265 / HEVC (${info.name})")
                        type.equals("video/av01", ignoreCase = true) -> found.add("AV1 (${info.name})")
                        type.equals("video/x-vnd.on2.vp9", ignoreCase = true) -> found.add("VP9 (${info.name})")
                    }
                }
            }
        }
        return found.toList()
    }
}
