package com.novahdmi.app.switching

import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import com.novahdmi.app.model.TvControllerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Socket

class NetworkHdmiSwitchDriver {

    suspend fun switchInput(
        controller: TvControllerProfile,
        source: HdmiSource
    ): SwitchResult = withContext(Dispatchers.IO) {
        val portNum = source.switchConfig.hdmiPortNumber.coerceIn(1, 16)
        val customCmd = source.switchConfig.matrixCustomCommand.trim()

        // HTTP URL command mode if user entered an HTTP URL in matrixCustomCommand
        if (customCmd.startsWith("http://", true) || customCmd.startsWith("https://", true)) {
            return@withContext runCatching {
                val req = Request.Builder().url(customCmd).get().build()
                NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        SwitchResult.Success(
                            message = "Switched IP HDMI switch to port $portNum",
                            protocol = ControlProtocol.NETWORK_HDMI_MATRIX
                        )
                    } else {
                        SwitchResult.Failure(
                            error = "HDMI Matrix HTTP ${resp.code}",
                            protocol = ControlProtocol.NETWORK_HDMI_MATRIX
                        )
                    }
                }
            }.getOrElse { err ->
                SwitchResult.Failure(
                    error = err.message ?: "HDMI Matrix HTTP error",
                    protocol = ControlProtocol.NETWORK_HDMI_MATRIX
                )
            }
        }

        // TCP raw socket mode (TESmart binary hex or ASCII serial-over-IP commands)
        val tcpPort = if (controller.port > 0) controller.port else 5000
        val bytesToSend: ByteArray = when {
            customCmd.startsWith("hex:", ignoreCase = true) -> {
                val hex = customCmd.removePrefix("hex:").replace(" ", "").trim()
                ByteArray(hex.length / 2) { i ->
                    hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
            }
            customCmd.isNotBlank() -> {
                val resolved = customCmd
                    .replace("{port}", portNum.toString())
                    .replace("\\r", "\r")
                    .replace("\\n", "\n")
                resolved.toByteArray(Charsets.UTF_8)
            }
            else -> {
                // Default TESmart HDMI matrix binary switch command: AA BB 03 01 <port> EE
                byteArrayOf(
                    0xAA.toByte(),
                    0xBB.toByte(),
                    0x03,
                    0x01,
                    portNum.toByte(),
                    0xEE.toByte()
                )
            }
        }

        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(controller.hostIp, tcpPort), 3000)
                socket.soTimeout = 2000
                socket.getOutputStream().apply {
                    write(bytesToSend)
                    flush()
                }
            }
            SwitchResult.Success(
                message = "Sent HDMI matrix switch (Input $portNum) to ${controller.hostIp}:$tcpPort",
                protocol = ControlProtocol.NETWORK_HDMI_MATRIX
            )
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "TCP connection to ${controller.hostIp}:$tcpPort failed",
                protocol = ControlProtocol.NETWORK_HDMI_MATRIX,
                guidance = "Verify the HDMI switch IP address, TCP port (e.g. 5000 for TESmart, 23 for Telnet), or use 'hex:' / HTTP URL."
            )
        }
    }
}
