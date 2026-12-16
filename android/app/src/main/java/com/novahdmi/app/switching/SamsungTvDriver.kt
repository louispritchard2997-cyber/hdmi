package com.novahdmi.app.switching

import android.util.Base64
import com.novahdmi.app.data.NovaHdmiRepository
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import com.novahdmi.app.model.TvControllerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.coroutines.resume

class SamsungTvDriver(private val repository: NovaHdmiRepository) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun pairTv(controller: TvControllerProfile): SwitchResult = withContext(Dispatchers.IO) {
        executeSamsungSession(controller, keyToSend = null, isPairing = true)
    }

    suspend fun switchInput(
        controller: TvControllerProfile,
        source: HdmiSource
    ): SwitchResult = withContext(Dispatchers.IO) {
        val portNum = source.switchConfig.hdmiPortNumber.coerceIn(1, 4)
        val rawKey = source.switchConfig.externalInputId.trim()
        val keyCmd = when {
            rawKey.startsWith("KEY_", ignoreCase = true) -> rawKey.uppercase()
            rawKey.equals("HDMI_1", true) -> "KEY_HDMI1"
            rawKey.equals("HDMI_2", true) -> "KEY_HDMI2"
            rawKey.equals("HDMI_3", true) -> "KEY_HDMI3"
            rawKey.equals("HDMI_4", true) -> "KEY_HDMI4"
            else -> "KEY_HDMI$portNum"
        }
        executeSamsungSession(controller, keyToSend = keyCmd, isPairing = false)
    }

    private suspend fun executeSamsungSession(
        controller: TvControllerProfile,
        keyToSend: String?,
        isPairing: Boolean
    ): SwitchResult {
        val appNameB64 = Base64.encodeToString("Nova HDMI".toByteArray(), Base64.NO_WRAP)
        val savedToken = repository.getControllerToken(controller.id)
        val scheme = if (controller.useTls || controller.port == 8002) "wss" else "ws"
        val port = if (controller.port > 0) controller.port else if (scheme == "wss") 8002 else 8001
        val tokenQuery = if (savedToken.isNotBlank()) "&token=$savedToken" else ""
        val url = "$scheme://${controller.hostIp}:$port/api/v2/channels/samsung.remote.control?name=$appNameB64$tokenQuery"

        val client = if (scheme == "wss") {
            NetworkHttpClientProvider.localTvInsecureTlsClient
        } else {
            NetworkHttpClientProvider.standardClient
        }

        val outcome = withTimeoutOrNull(9500L) {
            suspendCancellableCoroutine<SwitchResult> { cont ->
                val request = Request.Builder().url(url).build()
                val ws = client.newWebSocket(request, object : WebSocketListener() {
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        runCatching {
                            val root = json.parseToJsonElement(text).jsonObject
                            val event = root["event"]?.jsonPrimitive?.content.orEmpty()
                            if (event == "ms.channel.connect") {
                                val dataObj = root["data"]?.jsonObject
                                val newToken = dataObj?.get("token")?.jsonPrimitive?.content
                                if (!newToken.isNullOrBlank()) {
                                    repository.saveControllerToken(controller.id, newToken)
                                }
                                if (keyToSend != null) {
                                    val payload = """
                                        {
                                          "method": "ms.remote.control",
                                          "params": {
                                            "Cmd": "Click",
                                            "DataOfCmd": "$keyToSend",
                                            "Option": "false",
                                            "TypeOfRemote": "SendRemoteKey"
                                          }
                                        }
                                    """.trimIndent()
                                    webSocket.send(payload)
                                    webSocket.close(1000, "Done")
                                    if (cont.isActive) {
                                        cont.resume(
                                            SwitchResult.Success(
                                                message = "Sent $keyToSend to ${controller.name}",
                                                protocol = ControlProtocol.SAMSUNG_TIZEN_WS,
                                                details = "WebSocket $scheme://${controller.hostIp}:$port"
                                            )
                                        )
                                    }
                                } else {
                                    webSocket.close(1000, "Paired")
                                    if (cont.isActive) {
                                        cont.resume(
                                            SwitchResult.Success(
                                                message = "Paired with ${controller.name}",
                                                protocol = ControlProtocol.SAMSUNG_TIZEN_WS,
                                                details = if (!newToken.isNullOrBlank()) "Session token saved securely." else "Connected without token."
                                            )
                                        )
                                    }
                                }
                            } else if (event == "ms.channel.unauthorized") {
                                webSocket.close(1000, "Unauthorized")
                                if (cont.isActive) {
                                    cont.resume(
                                        SwitchResult.PairingRequired(
                                            message = "Samsung TV denied or timed out pairing",
                                            protocol = ControlProtocol.SAMSUNG_TIZEN_WS,
                                            instructions = "Accept the 'Nova HDMI' connection popup on your Samsung TV screen and retry."
                                        )
                                    )
                                }
                            }
                        }
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (cont.isActive) {
                            cont.resume(
                                SwitchResult.Failure(
                                    error = t.message ?: "Samsung WebSocket connection failed",
                                    protocol = ControlProtocol.SAMSUNG_TIZEN_WS,
                                    guidance = "Ensure the TV is powered on, on the same Wi-Fi/LAN, and External Device Manager > Access Notification is enabled."
                                )
                            )
                        }
                    }
                })

                cont.invokeOnCancellation {
                    ws.cancel()
                }
            }
        }

        return outcome ?: if (isPairing) {
            SwitchResult.PairingRequired(
                message = "Waiting for Samsung TV confirmation",
                protocol = ControlProtocol.SAMSUNG_TIZEN_WS,
                instructions = "Look at your Samsung TV and choose 'Allow' on the Nova HDMI prompt."
            )
        } else {
            SwitchResult.Failure(
                error = "Timed out waiting for Samsung TV at ${controller.hostIp}:$port",
                protocol = ControlProtocol.SAMSUNG_TIZEN_WS,
                guidance = "Verify TV IP address and check if TV is in standby."
            )
        }
    }
}
