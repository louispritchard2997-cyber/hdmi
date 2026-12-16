package com.novahdmi.app.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.DiscoveredNetworkDevice
import com.novahdmi.app.switching.BroadLinkDriver
import com.novahdmi.app.switching.NetworkHttpClientProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class NetworkDiscoveryEngine(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun discoverAll(timeoutMs: Long = 4500L): List<DiscoveredNetworkDevice> =
        withContext(Dispatchers.IO) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val multicastLock = runCatching {
                wifiManager?.createMulticastLock("NovaHdmiDiscovery")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()

            try {
                val results = ConcurrentHashMap<String, DiscoveredNetworkDevice>()

                coroutineScope {
                    val ssdpJob = async {
                        discoverSsdpDevices(timeoutMs.coerceAtMost(3500L)).forEach { dev ->
                            results["${dev.ipAddress}_${dev.inferredProtocol}"] = dev
                        }
                    }
                    val mdnsJob = async {
                        discoverMdnsServices(timeoutMs.coerceAtMost(3500L)).forEach { dev ->
                            results["${dev.ipAddress}_${dev.inferredProtocol}"] = dev
                        }
                    }
                    val broadlinkJob = async {
                        BroadLinkDriver.discoverBroadLinkDevices().forEach { dev ->
                            results["${dev.ipAddress}_${dev.inferredProtocol}"] = dev
                        }
                    }
                    awaitAll(ssdpJob, mdnsJob, broadlinkJob)
                }

                // Probe discovered IPs for Samsung API v2 / Roku / Sony / HA details
                val enriched = results.values.map { dev ->
                    enrichDeviceDetails(dev)
                }

                enriched.distinctBy { "${it.ipAddress}_${it.inferredProtocol}" }
                    .sortedBy { it.friendlyName }
            } finally {
                runCatching {
                    if (multicastLock?.isHeld == true) {
                        multicastLock.release()
                    }
                }
            }
        }

    suspend fun probeSingleHost(ip: String): List<DiscoveredNetworkDevice> = withContext(Dispatchers.IO) {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) return@withContext emptyList()
        val found = mutableListOf<DiscoveredNetworkDevice>()

        // Samsung 8001
        probeSamsungInfo(cleanIp)?.let { found.add(it) }
        // Roku 8060
        probeRokuInfo(cleanIp)?.let { found.add(it) }
        // Sony Bravia 80
        probeSonyInfo(cleanIp)?.let { found.add(it) }
        // LG webOS 3000/3001
        if (isTcpPortOpen(cleanIp, 3000, 600) || isTcpPortOpen(cleanIp, 3001, 600)) {
            found.add(
                DiscoveredNetworkDevice(
                    id = "lg_$cleanIp",
                    friendlyName = "LG webOS TV ($cleanIp)",
                    manufacturer = "LG",
                    modelName = "webOS Smart TV",
                    ipAddress = cleanIp,
                    port = 3000,
                    inferredProtocol = ControlProtocol.LG_WEBOS_SSAP,
                    discoveryMethod = "TCP Port Probe"
                )
            )
        }
        // Android TV Remote v2 6466/6467
        if (isTcpPortOpen(cleanIp, 6466, 600) || isTcpPortOpen(cleanIp, 6467, 600)) {
            found.add(
                DiscoveredNetworkDevice(
                    id = "atv_$cleanIp",
                    friendlyName = "Android TV / Google TV ($cleanIp)",
                    manufacturer = "Google / Android TV",
                    modelName = "Android TV Remote v2",
                    ipAddress = cleanIp,
                    port = 6466,
                    inferredProtocol = ControlProtocol.ANDROID_TV_REMOTE,
                    discoveryMethod = "TCP Port Probe"
                )
            )
        }
        // Home Assistant 8123
        probeHomeAssistant(cleanIp, 8123)?.let { found.add(it) }

        found
    }

    private fun discoverSsdpDevices(durationMs: Long): List<DiscoveredNetworkDevice> {
        val searchTargets = listOf(
            "roku:ecp",
            "urn:schemas-sony-com:service:ScalarWebAPI:1",
            "urn:lge-com:service:webos-second-screen:1",
            "urn:dial-multiscreen-org:service:dial:1",
            "urn:schemas-upnp-org:device:MediaRenderer:1"
        )
        val rawResponses = mutableListOf<Pair<String, Map<String, String>>>()

        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 450
                socket.broadcast = true
                val group = InetAddress.getByName("239.255.255.250")

                for (st in searchTargets) {
                    val query = buildString {
                        append("M-SEARCH * HTTP/1.1\r\n")
                        append("HOST: 239.255.255.250:1900\r\n")
                        append("MAN: \"ssdp:discover\"\r\n")
                        append("MX: 2\r\n")
                        append("ST: $st\r\n\r\n")
                    }.toByteArray(Charsets.UTF_8)
                    socket.send(DatagramPacket(query, query.size, group, 1900))
                }

                val deadline = System.currentTimeMillis() + durationMs
                val buffer = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        socket.receive(packet)
                        val senderIp = packet.address.hostAddress ?: continue
                        val payload = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val headers = parseSsdpHeaders(payload)
                        rawResponses.add(senderIp to headers)
                    } catch (_: Exception) {
                        // Receive timeout slice
                    }
                }
            }
        }

        val discovered = mutableListOf<DiscoveredNetworkDevice>()
        val seenLocations = hashSetOf<String>()

        for ((ip, headers) in rawResponses) {
            val location = headers["location"] ?: ""
            val key = "$ip|$location"
            if (!seenLocations.add(key)) continue

            val server = headers["server"].orEmpty()
            val st = headers["st"].orEmpty()
            val usn = headers["usn"].orEmpty()

            val xmlInfo = if (location.startsWith("http")) fetchDeviceXml(location) else XmlDeviceInfo()
            val combined = "$server $st $usn ${xmlInfo.manufacturer} ${xmlInfo.modelName} ${xmlInfo.friendlyName}".lowercase()

            val protocol = when {
                "roku" in combined -> ControlProtocol.ROKU_ECP
                "samsung" in combined || "tizen" in combined -> ControlProtocol.SAMSUNG_TIZEN_WS
                "lge" in combined || "webos" in combined || "lg electronics" in combined -> ControlProtocol.LG_WEBOS_SSAP
                "sony" in combined || "bravia" in combined || "scalarwebapi" in combined -> ControlProtocol.SONY_BRAVIA_REST
                "android" in combined || "shield" in combined || "chromecast" in combined -> ControlProtocol.ANDROID_TV_REMOTE
                else -> continue
            }

            val defaultPort = protocol.defaultPort
            val name = xmlInfo.friendlyName.ifBlank {
                "${protocol.displayName} ($ip)"
            }

            discovered.add(
                DiscoveredNetworkDevice(
                    id = "${protocol.name}_$ip",
                    friendlyName = name,
                    manufacturer = xmlInfo.manufacturer.ifBlank { protocol.displayName },
                    modelName = xmlInfo.modelName.ifBlank { server.take(36) },
                    ipAddress = ip,
                    port = defaultPort,
                    inferredProtocol = protocol,
                    discoveryMethod = "SSDP"
                )
            )
        }
        return discovered
    }

    private suspend fun discoverMdnsServices(durationMs: Long): List<DiscoveredNetworkDevice> {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            ?: return emptyList()

        val servicesToQuery = listOf(
            "_androidtvremote2._tcp." to ControlProtocol.ANDROID_TV_REMOTE,
            "_home-assistant._tcp." to ControlProtocol.HOME_ASSISTANT
        )

        val found = ConcurrentHashMap<String, DiscoveredNetworkDevice>()

        coroutineScope {
            servicesToQuery.map { (serviceType, protocol) ->
                async {
                    withTimeoutOrNull(durationMs) {
                        discoverMdnsType(nsdManager, serviceType, protocol, durationMs - 250)
                    }?.forEach { dev ->
                        found["${dev.ipAddress}_${dev.inferredProtocol}"] = dev
                    }
                }
            }.awaitAll()
        }

        return found.values.toList()
    }

    private suspend fun discoverMdnsType(
        nsdManager: NsdManager,
        serviceType: String,
        protocol: ControlProtocol,
        listenMs: Long
    ): List<DiscoveredNetworkDevice> = suspendCancellableCoroutine { cont ->
        val collected = ConcurrentHashMap<String, DiscoveredNetworkDevice>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                runCatching {
                    @Suppress("DEPRECATION")
                    nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val ip = resolved.host?.hostAddress ?: return
                            val port = if (resolved.port > 0) resolved.port else protocol.defaultPort
                            collected[ip] = DiscoveredNetworkDevice(
                                id = "${protocol.name}_$ip",
                                friendlyName = resolved.serviceName.ifBlank { "${protocol.displayName} ($ip)" },
                                manufacturer = if (protocol == ControlProtocol.HOME_ASSISTANT) "Home Assistant" else "Android TV",
                                modelName = serviceType.trimEnd('.'),
                                ipAddress = ip,
                                port = port,
                                inferredProtocol = protocol,
                                discoveryMethod = "mDNS"
                            )
                        }
                    })
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
            override fun onDiscoveryStopped(serviceType: String) = Unit
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                runCatching { nsdManager.stopServiceDiscovery(this) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }

        runCatching {
            nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        }

        val waiter = Thread {
            try {
                Thread.sleep(listenMs.coerceAtLeast(800))
            } catch (_: InterruptedException) {
            } finally {
                runCatching { nsdManager.stopServiceDiscovery(listener) }
                if (cont.isActive) {
                    cont.resume(collected.values.toList())
                }
            }
        }
        waiter.start()

        cont.invokeOnCancellation {
            waiter.interrupt()
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
    }

    private fun enrichDeviceDetails(device: DiscoveredNetworkDevice): DiscoveredNetworkDevice {
        return when (device.inferredProtocol) {
            ControlProtocol.SAMSUNG_TIZEN_WS -> probeSamsungInfo(device.ipAddress) ?: device
            ControlProtocol.ROKU_ECP -> probeRokuInfo(device.ipAddress) ?: device
            ControlProtocol.SONY_BRAVIA_REST -> probeSonyInfo(device.ipAddress) ?: device
            else -> device
        }
    }

    private fun probeSamsungInfo(ip: String): DiscoveredNetworkDevice? {
        return runCatching {
            val req = Request.Builder().url("http://$ip:8001/api/v2/").get().build()
            NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val root = json.parseToJsonElement(body).jsonObject
                val devObj = root["device"]?.jsonObject ?: return null
                val name = devObj["name"]?.jsonPrimitive?.content ?: "Samsung Smart TV"
                val model = devObj["modelName"]?.jsonPrimitive?.content ?: "Samsung Tizen"
                val mac = devObj["wifiMac"]?.jsonPrimitive?.content ?: ""
                val tokenAuth = devObj["TokenAuthSupport"]?.jsonPrimitive?.content == "true"
                DiscoveredNetworkDevice(
                    id = "samsung_$ip",
                    friendlyName = name,
                    manufacturer = "Samsung",
                    modelName = model,
                    ipAddress = ip,
                    port = if (tokenAuth) 8002 else 8001,
                    inferredProtocol = ControlProtocol.SAMSUNG_TIZEN_WS,
                    discoveryMethod = "Samsung REST v2",
                    macAddress = mac,
                    extraInfo = if (tokenAuth) "Secure WSS (Token Auth)" else "WS Port 8001"
                )
            }
        }.getOrNull()
    }

    private fun probeRokuInfo(ip: String): DiscoveredNetworkDevice? {
        return runCatching {
            val req = Request.Builder().url("http://$ip:8060/query/device-info").get().build()
            NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val xml = resp.body?.string() ?: return null
                val friendly = extractXmlTag(xml, "friendly-device-name")
                    .ifBlank { extractXmlTag(xml, "user-device-name") }
                    .ifBlank { "Roku TV" }
                val model = extractXmlTag(xml, "model-name").ifBlank { "Roku" }
                val mac = extractXmlTag(xml, "wifi-mac")
                DiscoveredNetworkDevice(
                    id = "roku_$ip",
                    friendlyName = friendly,
                    manufacturer = "Roku",
                    modelName = model,
                    ipAddress = ip,
                    port = 8060,
                    inferredProtocol = ControlProtocol.ROKU_ECP,
                    discoveryMethod = "Roku ECP",
                    macAddress = mac
                )
            }
        }.getOrNull()
    }

    private fun probeSonyInfo(ip: String): DiscoveredNetworkDevice? {
        return runCatching {
            val req = Request.Builder()
                .url("http://$ip/sony/system")
                .post(
                    """{"method":"getSystemInformation","id":1,"params":[],"version":"1.0"}"""
                        .toRequestBody("application/json".toMediaType())
                )
                .build()
            NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 403 || body.contains("result") || body.contains("BRAVIA", true)) {
                    DiscoveredNetworkDevice(
                        id = "sony_$ip",
                        friendlyName = "Sony BRAVIA ($ip)",
                        manufacturer = "Sony",
                        modelName = "BRAVIA IP Control",
                        ipAddress = ip,
                        port = 80,
                        inferredProtocol = ControlProtocol.SONY_BRAVIA_REST,
                        discoveryMethod = "Sony JSON-RPC",
                        extraInfo = if (resp.code == 403) "PSK Required" else "Open"
                    )
                } else null
            }
        }.getOrNull()
    }

    private fun probeHomeAssistant(ip: String, port: Int): DiscoveredNetworkDevice? {
        return runCatching {
            val req = Request.Builder().url("http://$ip:$port/api/").get().build()
            NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                if (resp.code == 401 || resp.isSuccessful) {
                    DiscoveredNetworkDevice(
                        id = "ha_$ip",
                        friendlyName = "Home Assistant ($ip)",
                        manufacturer = "Home Assistant",
                        modelName = "REST API :$port",
                        ipAddress = ip,
                        port = port,
                        inferredProtocol = ControlProtocol.HOME_ASSISTANT,
                        discoveryMethod = "HTTP Probe"
                    )
                } else null
            }
        }.getOrNull()
    }

    private fun fetchDeviceXml(url: String): XmlDeviceInfo {
        return runCatching {
            val req = Request.Builder().url(url).get().build()
            NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return XmlDeviceInfo()
                val xml = resp.body?.string() ?: return XmlDeviceInfo()
                XmlDeviceInfo(
                    friendlyName = extractXmlTag(xml, "friendlyName"),
                    manufacturer = extractXmlTag(xml, "manufacturer"),
                    modelName = extractXmlTag(xml, "modelName")
                )
            }
        }.getOrDefault(XmlDeviceInfo())
    }

    private fun parseSsdpHeaders(raw: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        raw.lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val k = line.substring(0, idx).trim().lowercase()
                val v = line.substring(idx + 1).trim()
                map[k] = v
            }
        }
        return map
    }

    private fun extractXmlTag(xml: String, tag: String): String {
        val startTag = "<$tag>"
        val endTag = "</$tag>"
        val start = xml.indexOf(startTag, ignoreCase = true)
        if (start < 0) return ""
        val end = xml.indexOf(endTag, start + startTag.length, ignoreCase = true)
        if (end < 0) return ""
        return xml.substring(start + startTag.length, end).trim()
    }

    private fun isTcpPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    private data class XmlDeviceInfo(
        val friendlyName: String = "",
        val manufacturer: String = "",
        val modelName: String = ""
    )
}
