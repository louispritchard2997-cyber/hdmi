package com.novahdmi.app.switching

import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class WebhookDriver {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun triggerWebhook(source: HdmiSource): SwitchResult = withContext(Dispatchers.IO) {
        val cfg = source.switchConfig
        val url = cfg.webhookUrl.trim()
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            return@withContext SwitchResult.Failure(
                error = "Invalid or empty webhook URL",
                protocol = ControlProtocol.HTTP_WEBHOOK,
                guidance = "Enter an http:// or https:// endpoint in source configuration."
            )
        }

        val method = cfg.webhookMethod.uppercase().ifBlank { "POST" }
        val builder = Request.Builder().url(url)

        if (cfg.webhookHeadersJson.isNotBlank()) {
            runCatching {
                val obj = json.parseToJsonElement(cfg.webhookHeadersJson).jsonObject
                obj.forEach { (k, v) ->
                    builder.addHeader(k, v.jsonPrimitive.content)
                }
            }
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        when (method) {
            "GET" -> builder.get()
            "PUT" -> builder.put(cfg.webhookBody.toRequestBody(mediaType))
            else -> builder.post(cfg.webhookBody.toRequestBody(mediaType))
        }

        runCatching {
            NetworkHttpClientProvider.standardClient.newCall(builder.build()).execute().use { resp ->
                if (resp.isSuccessful) {
                    SwitchResult.Success(
                        message = "Webhook $method returned HTTP ${resp.code}",
                        protocol = ControlProtocol.HTTP_WEBHOOK,
                        details = url
                    )
                } else {
                    SwitchResult.Failure(
                        error = "Webhook HTTP ${resp.code}: ${resp.message}",
                        protocol = ControlProtocol.HTTP_WEBHOOK
                    )
                }
            }
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "Webhook request failed",
                protocol = ControlProtocol.HTTP_WEBHOOK
            )
        }
    }
}
