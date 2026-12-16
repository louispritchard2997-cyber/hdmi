package com.novahdmi.app.switching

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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.coroutines.resume

class LgWebOsDriver(private val repository: NovaHdmiRepository) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun pairAndFetchInputs(
        controller: TvControllerProfile
    ): Pair<SwitchResult, List<String>> = withContext(Dispatchers.IO) {
        val discoveredInputs = mutableListOf<String>()
        val result = executeSsapCommand(
            controller = controller,
            commandId = "list_inputs",
            commandUri = "ssap://tv/getExternalInputList",
            commandPayloadJson = "{}",
            onResponsePayload = { payloadJson ->
                runCatching {
                    val obj = json.parseToJsonElement(payloadJson).jsonObject
                    val devices = obj["devices"]?.jsonArray
                    devices?.forEach { item ->
                        val dev = item.jsonObject
                        val id = dev["id"]?.jsonPrimitive?.content ?: return@forEach
                        val label = dev["label"]?.jsonPrimitive?.content ?: id
                        discoveredInputs.add("$id|$label")
                    }
                }
            }
        )
        result to discoveredInputs
    }

    suspend fun switchInput(
        controller: TvControllerProfile,
        source: HdmiSource
    ): SwitchResult = withContext(Dispatchers.IO) {
        val portNum = source.switchConfig.hdmiPortNumber.coerceIn(1, 4)
        val inputId = source.switchConfig.externalInputId
            .takeIf { it.isNotBlank() && !it.startsWith("KEY_", true) }
            ?.let { raw -> if (raw.contains("|")) raw.substringBefore("|") else raw }
            ?: "HDMI_$portNum"

        executeSsapCommand(
            controller = controller,
            commandId = "switch_input",
            commandUri = "ssap://tv/switchInput",
            commandPayloadJson = """{"inputId":"$inputId"}"""
        )
    }

    private suspend fun executeSsapCommand(
        controller: TvControllerProfile,
        commandId: String,
        commandUri: String,
        commandPayloadJson: String,
        onResponsePayload: ((String) -> Unit)? = null
    ): SwitchResult {
        val scheme = if (controller.useTls || controller.port == 3001) "wss" else "ws"
        val port = if (controller.port > 0) controller.port else if (scheme == "wss") 3001 else 3000
        val url = "$scheme://${controller.hostIp}:$port"
        val client = if (scheme == "wss") {
            NetworkHttpClientProvider.localTvInsecureTlsClient
        } else {
            NetworkHttpClientProvider.standardClient
        }

        val savedClientKey = repository.getControllerToken(controller.id)

        val outcome = withTimeoutOrNull(14000L) {
            suspendCancellableCoroutine<SwitchResult> { cont ->
                val request = Request.Builder().url(url).build()
                val ws = client.newWebSocket(request, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        val registerMsg = buildRegisterPayload(savedClientKey)
                        webSocket.send(registerMsg)
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        runCatching {
                            val root = json.parseToJsonElement(text).jsonObject
                            val type = root["type"]?.jsonPrimitive?.content.orEmpty()
                            val id = root["id"]?.jsonPrimitive?.content.orEmpty()
                            val payload = root["payload"]?.jsonObject

                            if (id == "reg_0" && type == "registered") {
                                val clientKey = payload?.get("client-key")?.jsonPrimitive?.content
                                if (!clientKey.isNullOrBlank()) {
                                    repository.saveControllerToken(controller.id, clientKey)
                                }
                                val req = """
                                    {
                                      "id": "$commandId",
                                      "type": "request",
                                      "uri": "$commandUri",
                                      "payload": $commandPayloadJson
                                    }
                                """.trimIndent()
                                webSocket.send(req)
                            } else if (id == commandId && type == "response") {
                                val payloadStr = payload?.toString() ?: "{}"
                                onResponsePayload?.invoke(payloadStr)
                                webSocket.close(1000, "Done")
                                if (cont.isActive) {
                                    cont.resume(
                                        SwitchResult.Success(
                                            message = "LG webOS command executed on ${controller.name}",
                                            protocol = ControlProtocol.LG_WEBOS_SSAP,
                                            details = commandUri
                                        )
                                    )
                                }
                            } else if (type == "error") {
                                val errText = root["error"]?.jsonPrimitive?.content ?: "LG webOS rejected command"
                                webSocket.close(1000, "Error")
                                if (cont.isActive) {
                                    cont.resume(
                                        SwitchResult.Failure(
                                            error = errText,
                                            protocol = ControlProtocol.LG_WEBOS_SSAP,
                                            guidance = "If pairing prompt appeared on TV, accept it and retry."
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
                                    error = t.message ?: "LG webOS connection failed",
                                    protocol = ControlProtocol.LG_WEBOS_SSAP,
                                    guidance = "Enable 'LG Connect Apps' in TV Network settings and confirm port $port."
                                )
                            )
                        }
                    }
                })

                cont.invokeOnCancellation { ws.cancel() }
            }
        }

        return outcome ?: SwitchResult.PairingRequired(
            message = "Awaiting pairing approval on LG TV",
            protocol = ControlProtocol.LG_WEBOS_SSAP,
            instructions = "Select 'Yes' on your LG webOS TV prompt to authorize Nova HDMI, then tap again."
        )
    }

    private fun buildRegisterPayload(clientKey: String): String {
        val keyLine = if (clientKey.isNotBlank()) """"client-key": "$clientKey",""" else ""
        return """
            {
              "id": "reg_0",
              "type": "register",
              "payload": {
                $keyLine
                "pairingType": "PROMPT",
                "manifest": {
                  "manifestVersion": 1,
                  "appVersion": "1.0.0",
                  "signed": {
                    "created": "20260101",
                    "appId": "com.novahdmi.app",
                    "vendorId": "com.novahdmi",
                    "localizedAppNames": {
                      "": "Nova HDMI"
                    },
                    "localizedVendorNames": {
                      "": "Nova HDMI"
                    },
                    "permissions": [
                      "LAUNCH",
                      "LAUNCH_WEBAPP",
                      "CONTROL_INPUT_TV",
                      "CONTROL_POWER",
                      "READ_INPUT_DEVICE_LIST",
                      "READ_INSTALLED_APPS"
                    ]
                  }
                }
              }
            }
        """.trimIndent()
    }
}
