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

class HomeAssistantDriver(private val repository: NovaHdmiRepository) {

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun testAndFetchMediaPlayers(
        controller: TvControllerProfile
    ): Pair<SwitchResult, List<String>> = withContext(Dispatchers.IO) {
        val token = repository.getControllerToken(controller.id)
        if (token.isBlank()) {
            return@withContext SwitchResult.PairingRequired(
                message = "Home Assistant Long-Lived Access Token required",
                protocol = ControlProtocol.HOME_ASSISTANT,
                instructions = "Create a Long-Lived Access Token in your Home Assistant Profile and paste it here."
            ) to emptyList()
        }
        val baseUrl = buildBaseUrl(controller)
        val client = if (controller.useTls) {
            NetworkHttpClientProvider.localTvInsecureTlsClient
        } else {
            NetworkHttpClientProvider.standardClient
        }

        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/api/states")
                .addHeader("Authorization", "Bearer $token")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) {
                    return@withContext SwitchResult.PairingRequired(
                        message = "Home Assistant token rejected (401)",
                        protocol = ControlProtocol.HOME_ASSISTANT,
                        instructions = "Verify your Long-Lived Access Token."
                    ) to emptyList()
                }
                if (!resp.isSuccessful) {
                    return@withContext SwitchResult.Failure(
                        error = "Home Assistant HTTP ${resp.code}",
                        protocol = ControlProtocol.HOME_ASSISTANT
                    ) to emptyList()
                }
                val body = resp.body?.string().orEmpty()
                val arr = json.parseToJsonElement(body).jsonArray
                val entities = mutableListOf<String>()
                arr.forEach { el ->
                    val obj = el.jsonObject
                    val entityId = obj["entity_id"]?.jsonPrimitive?.content.orEmpty()
                    if (entityId.startsWith("media_player.")) {
                        val attrs = obj["attributes"]?.jsonObject
                        val friendly = attrs?.get("friendly_name")?.jsonPrimitive?.content ?: entityId
                        val sources = attrs?.get("source_list")?.jsonArray
                            ?.mapNotNull { it.jsonPrimitive.content }
                            ?.joinToString(", ")
                            .orEmpty()
                        entities.add("$entityId|$friendly${if (sources.isNotBlank()) " [$sources]" else ""}")
                    }
                }
                SwitchResult.Success(
                    message = "Connected to Home Assistant (${entities.size} media_player entities)",
                    protocol = ControlProtocol.HOME_ASSISTANT
                ) to entities
            }
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "Home Assistant connection failed",
                protocol = ControlProtocol.HOME_ASSISTANT
            ) to emptyList()
        }
    }

    suspend fun switchInput(
        controller: TvControllerProfile,
        source: HdmiSource
    ): SwitchResult = withContext(Dispatchers.IO) {
        val token = repository.getControllerToken(controller.id)
        if (token.isBlank()) {
            return@withContext SwitchResult.PairingRequired(
                message = "Missing Home Assistant token",
                protocol = ControlProtocol.HOME_ASSISTANT,
                instructions = "Add your Home Assistant Long-Lived Access Token in controller settings."
            )
        }

        val entityId = controller.entityId.substringBefore("|").trim()
        if (entityId.isBlank()) {
            return@withContext SwitchResult.Failure(
                error = "No Home Assistant entity_id configured",
                protocol = ControlProtocol.HOME_ASSISTANT,
                guidance = "Select a media_player.* or script.* entity in controller setup."
            )
        }

        val baseUrl = buildBaseUrl(controller)
        val inputName = source.switchConfig.externalInputId
            .takeIf { it.isNotBlank() }
            ?: "HDMI ${source.switchConfig.hdmiPortNumber}"

        val (servicePath, payload) = when {
            entityId.startsWith("script.") -> {
                val scriptName = entityId.removePrefix("script.")
                "/api/services/script/$scriptName" to "{}"
            }
            entityId.startsWith("automation.") -> {
                "/api/services/automation/trigger" to """{"entity_id":"$entityId"}"""
            }
            else -> {
                "/api/services/media_player/select_source" to
                    """{"entity_id":"$entityId","source":"${escapeJson(inputName)}"}"""
            }
        }

        val client = if (controller.useTls) {
            NetworkHttpClientProvider.localTvInsecureTlsClient
        } else {
            NetworkHttpClientProvider.standardClient
        }

        runCatching {
            val req = Request.Builder()
                .url("$baseUrl$servicePath")
                .addHeader("Authorization", "Bearer $token")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    SwitchResult.Success(
                        message = "Home Assistant switched $entityId to $inputName",
                        protocol = ControlProtocol.HOME_ASSISTANT
                    )
                } else {
                    SwitchResult.Failure(
                        error = "Home Assistant HTTP ${resp.code}: ${resp.body?.string().orEmpty()}",
                        protocol = ControlProtocol.HOME_ASSISTANT
                    )
                }
            }
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "Home Assistant request failed",
                protocol = ControlProtocol.HOME_ASSISTANT
            )
        }
    }

    private fun buildBaseUrl(controller: TvControllerProfile): String {
        val rawHost = controller.hostIp.trim().removeSuffix("/")
        if (rawHost.startsWith("http://") || rawHost.startsWith("https://")) {
            return rawHost
        }
        val scheme = if (controller.useTls) "https" else "http"
        val port = if (controller.port > 0) controller.port else 8123
        return "$scheme://$rawHost:$port"
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")
}
