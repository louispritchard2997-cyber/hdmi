package com.novahdmi.app.switching

import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import com.novahdmi.app.model.TvControllerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class RokuTvDriver {

    suspend fun fetchInputs(controller: TvControllerProfile): Pair<SwitchResult, List<String>> =
        withContext(Dispatchers.IO) {
            val port = if (controller.port > 0) controller.port else 8060
            val url = "http://${controller.hostIp}:$port/query/apps"
            runCatching {
                val req = Request.Builder().url(url).get().build()
                NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext SwitchResult.Failure(
                            error = "Roku returned HTTP ${resp.code}",
                            protocol = ControlProtocol.ROKU_ECP
                        ) to emptyList()
                    }
                    val xml = resp.body?.string().orEmpty()
                    val regex = Regex("""<app id="([^"]+)"[^>]*>([^<]+)</app>""")
                    val hdmiApps = regex.findAll(xml)
                        .map { it.groupValues[1] to it.groupValues[2] }
                        .filter { (id, _) -> id.startsWith("tvinput.hdmi", ignoreCase = true) }
                        .map { (id, name) -> "$id|$name" }
                        .toList()
                    SwitchResult.Success(
                        message = "Connected to Roku TV (${hdmiApps.size} HDMI inputs detected)",
                        protocol = ControlProtocol.ROKU_ECP
                    ) to hdmiApps
                }
            }.getOrElse { err ->
                SwitchResult.Failure(
                    error = err.message ?: "Could not connect to Roku ECP",
                    protocol = ControlProtocol.ROKU_ECP,
                    guidance = "On Roku TV, go to Settings > System > Advanced system settings > Control by mobile apps > Network access = Enabled."
                ) to emptyList()
            }
        }

    suspend fun switchInput(
        controller: TvControllerProfile,
        source: HdmiSource
    ): SwitchResult = withContext(Dispatchers.IO) {
        val port = if (controller.port > 0) controller.port else 8060
        val portNum = source.switchConfig.hdmiPortNumber.coerceIn(1, 4)
        val raw = source.switchConfig.externalInputId.trim().substringBefore("|")

        val endpoint = if (raw.startsWith("tvinput.", ignoreCase = true)) {
            "http://${controller.hostIp}:$port/launch/$raw"
        } else {
            val keyName = if (raw.startsWith("InputHDMI", true)) raw else "InputHDMI$portNum"
            "http://${controller.hostIp}:$port/keypress/$keyName"
        }

        runCatching {
            val req = Request.Builder()
                .url(endpoint)
                .post(ByteArray(0).toRequestBody(null))
                .build()
            NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    SwitchResult.Success(
                        message = "Switched ${controller.name} via Roku ECP",
                        protocol = ControlProtocol.ROKU_ECP,
                        details = endpoint
                    )
                } else {
                    SwitchResult.Failure(
                        error = "Roku ECP HTTP ${resp.code}",
                        protocol = ControlProtocol.ROKU_ECP,
                        guidance = "Verify 'Control by mobile apps' is set to Enabled or Permissive on your Roku TV."
                    )
                }
            }
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "Roku ECP request failed",
                protocol = ControlProtocol.ROKU_ECP
            )
        }
    }
}
