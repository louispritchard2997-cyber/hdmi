package com.novahdmi.app.switching

import com.novahdmi.app.data.NovaHdmiRepository
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import com.novahdmi.app.model.TvControllerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class SonyBraviaDriver(private val repository: NovaHdmiRepository) {

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testAndFetchInputs(
        controller: TvControllerProfile
    ): Pair<SwitchResult, List<String>> = withContext(Dispatchers.IO) {
        val psk = repository.getControllerToken(controller.id)
        val scheme = if (controller.useTls) "https" else "http"
        val portPart = if (controller.port > 0 && controller.port != 80 && controller.port != 443) ":${controller.port}" else ""
        val url = "$scheme://${controller.hostIp}$portPart/sony/avContent"
        val body = """{"method":"getCurrentExternalInputsStatus","id":1,"params":[],"version":"1.0"}"""

        val client = if (controller.useTls) {
            NetworkHttpClientProvider.localTvInsecureTlsClient
        } else {
            NetworkHttpClientProvider.standardClient
        }

        runCatching {
            val reqBuilder = Request.Builder()
                .url(url)
                .post(body.toRequestBody(jsonMediaType))
            if (psk.isNotBlank()) reqBuilder.addHeader("X-Auth-PSK", psk)

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val respStr = resp.body?.string().orEmpty()
                if (resp.code == 403 || respStr.contains("Forbidden", true)) {
                    return@withContext SwitchResult.PairingRequired(
                        message = "Sony BRAVIA requires Pre-Shared Key (PSK)",
                        protocol = ControlProtocol.SONY_BRAVIA_REST,
                        instructions = "On your Sony TV go to Settings > Network > Home Network > IP Control > Authentication > Normal and Pre-Shared Key, set a PSK, and enter it here."
                    ) to emptyList()
                }
                if (!resp.isSuccessful) {
                    return@withContext SwitchResult.Failure(
                        error = "HTTP ${resp.code}: ${resp.message}",
                        protocol = ControlProtocol.SONY_BRAVIA_REST
                    ) to emptyList()
                }
                val inputs = mutableListOf<String>()
                val root = json.parseToJsonElement(respStr).jsonObject
                val firstResult = root["result"]?.jsonArray?.firstOrNull()?.jsonArray
                firstResult?.forEach { item ->
                    val obj = item.jsonObject
                    val uri = obj["uri"]?.jsonPrimitive?.content ?: return@forEach
                    val title = obj["title"]?.jsonPrimitive?.content ?: uri
                    val label = obj["label"]?.jsonPrimitive?.content.orEmpty()
                    val display = if (label.isNotBlank()) "$title ($label)" else title
                    if (uri.contains("hdmi", ignoreCase = true)) {
                        inputs.add("$uri|$display")
                    }
                }
                SwitchResult.Success(
                    message = "Connected to Sony BRAVIA (${inputs.size} HDMI inputs found)",
                    protocol = ControlProtocol.SONY_BRAVIA_REST
                ) to inputs
            }
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "Failed reaching Sony BRAVIA",
                protocol = ControlProtocol.SONY_BRAVIA_REST,
                guidance = "Enable IP Control / Simple IP Control in Sony TV Network settings."
            ) to emptyList()
        }
    }

    suspend fun switchInput(
        controller: TvControllerProfile,
        source: HdmiSource
    ): SwitchResult = withContext(Dispatchers.IO) {
        val psk = repository.getControllerToken(controller.id)
        val portNum = source.switchConfig.hdmiPortNumber.coerceIn(1, 4)
        val rawInput = source.switchConfig.externalInputId.trim()
        val uri = when {
            rawInput.startsWith("extInput:", true) -> rawInput.substringBefore("|")
            rawInput.contains("|") && rawInput.substringBefore("|").startsWith("extInput:") ->
                rawInput.substringBefore("|")
            else -> "extInput:hdmi?port=$portNum"
        }

        val scheme = if (controller.useTls) "https" else "http"
        val portPart = if (controller.port > 0 && controller.port != 80 && controller.port != 443) ":${controller.port}" else ""
        val url = "$scheme://${controller.hostIp}$portPart/sony/avContent"
        val payload = """{"method":"setPlayContent","id":1,"params":[{"uri":"$uri"}],"version":"1.0"}"""

        val client = if (controller.useTls) {
            NetworkHttpClientProvider.localTvInsecureTlsClient
        } else {
            NetworkHttpClientProvider.standardClient
        }

        runCatching {
            val reqBuilder = Request.Builder()
                .url(url)
                .post(payload.toRequestBody(jsonMediaType))
            if (psk.isNotBlank()) reqBuilder.addHeader("X-Auth-PSK", psk)

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (resp.isSuccessful && !bodyStr.contains("\"error\"")) {
                    SwitchResult.Success(
                        message = "Switched ${controller.name} to $uri",
                        protocol = ControlProtocol.SONY_BRAVIA_REST
                    )
                } else if (resp.code == 403) {
                    SwitchResult.PairingRequired(
                        message = "Invalid or missing Sony PSK",
                        protocol = ControlProtocol.SONY_BRAVIA_REST,
                        instructions = "Update the Pre-Shared Key in controller settings."
                    )
                } else {
                    SwitchResult.Failure(
                        error = "Sony API error (${resp.code}): $bodyStr",
                        protocol = ControlProtocol.SONY_BRAVIA_REST
                    )
                }
            }
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "Sony BRAVIA request failed",
                protocol = ControlProtocol.SONY_BRAVIA_REST
            )
        }
    }
}
