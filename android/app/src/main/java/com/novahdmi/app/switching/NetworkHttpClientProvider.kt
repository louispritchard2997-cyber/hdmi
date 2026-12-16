package com.novahdmi.app.switching

import android.annotation.SuppressLint
import okhttp3.OkHttpClient
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object NetworkHttpClientProvider {

    val standardClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(4, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Dedicated OkHttpClient for local LAN smart TV self-signed certificates
     * (e.g., Samsung wss://TV_IP:8002, LG wss://TV_IP:3001).
     */
    @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
    val localTvInsecureTlsClient: OkHttpClient by lazy {
        val trustAllCerts = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
        )
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, trustAllCerts, SecureRandom())

        OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    fun sendWakeOnLan(macAddress: String, broadcastIp: String = "255.255.255.255"): Boolean {
        val clean = macAddress.replace(":", "").replace("-", "").trim()
        if (clean.length != 12) return false
        return runCatching {
            val macBytes = ByteArray(6) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            val bytes = ByteArray(6 + 16 * 6)
            for (i in 0 until 6) bytes[i] = 0xFF.toByte()
            for (i in 6 until bytes.size step 6) {
                System.arraycopy(macBytes, 0, bytes, i, 6)
            }
            DatagramSocket().use { socket ->
                socket.broadcast = true
                val packet = DatagramPacket(bytes, bytes.size, InetAddress.getByName(broadcastIp), 9)
                socket.send(packet)
            }
            true
        }.getOrDefault(false)
    }
}
