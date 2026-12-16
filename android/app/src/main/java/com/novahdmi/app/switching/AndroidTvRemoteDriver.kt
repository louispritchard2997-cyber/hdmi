package com.novahdmi.app.switching

import com.novahdmi.app.data.NovaHdmiRepository
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import com.novahdmi.app.model.TvControllerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Supports:
 * 1) Android TV Remote Protocol v2 (mTLS port 6467 pairing + port 6466 Protobuf RemoteKeyInject)
 * 2) Philips Android TV JointSpace REST API fallback (port 1925)
 */
class AndroidTvRemoteDriver(private val repository: NovaHdmiRepository) {

    companion object {
        // Android KeyEvent keycodes for HDMI inputs
        const val KEYCODE_TV_INPUT = 178
        const val KEYCODE_TV_INPUT_HDMI_1 = 243
        const val KEYCODE_TV_INPUT_HDMI_2 = 244
        const val KEYCODE_TV_INPUT_HDMI_3 = 245
        const val KEYCODE_TV_INPUT_HDMI_4 = 246
    }

    suspend fun switchInput(
        controller: TvControllerProfile,
        source: HdmiSource
    ): SwitchResult = withContext(Dispatchers.IO) {
        val portNum = source.switchConfig.hdmiPortNumber.coerceIn(1, 4)
        val keyCode = when (portNum) {
            1 -> KEYCODE_TV_INPUT_HDMI_1
            2 -> KEYCODE_TV_INPUT_HDMI_2
            3 -> KEYCODE_TV_INPUT_HDMI_3
            4 -> KEYCODE_TV_INPUT_HDMI_4
            else -> KEYCODE_TV_INPUT
        }

        // First try Philips JointSpace if port 1925 configured
        if (controller.port == 1925) {
            return@withContext sendPhilipsJointSpace(controller.hostIp, portNum)
        }

        if (!controller.androidTvPaired) {
            return@withContext SwitchResult.PairingRequired(
                message = "Android TV Remote v2 pairing required",
                protocol = ControlProtocol.ANDROID_TV_REMOTE,
                instructions = "Open Setup Wizard > Pair Device to enter the 6-character PIN shown on your Android TV / Google TV."
            )
        }

        runCatching {
            val sslContext = buildMutualTlsContext()
            val socket = sslContext.socketFactory.createSocket() as SSLSocket
            socket.connect(InetSocketAddress(controller.hostIp, 6466), 4000)
            socket.soTimeout = 4000
            socket.startHandshake()

            socket.use { tls ->
                val out = tls.outputStream
                val inp = tls.inputStream

                // Read RemoteConfigure from server & respond with RemoteConfigure + RemoteSetActive
                readLengthPrefixedFrame(inp)
                writeLengthPrefixedFrame(out, encodeRemoteConfigure())
                readLengthPrefixedFrame(inp)
                writeLengthPrefixedFrame(out, encodeRemoteSetActive(622))

                // Inject KeyEvent SHORT press
                writeLengthPrefixedFrame(out, encodeRemoteKeyInject(keyCode, direction = 3))
                out.flush()
            }

            SwitchResult.Success(
                message = "Sent HDMI $portNum keycode ($keyCode) to ${controller.name}",
                protocol = ControlProtocol.ANDROID_TV_REMOTE,
                details = "Note: Some Android TV boxes (like streaming sticks) do not have physical TV HDMI inputs to switch."
            )
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "Android TV Remote v2 connection failed",
                protocol = ControlProtocol.ANDROID_TV_REMOTE,
                guidance = "Ensure TV is awake and re-pair via Setup Wizard if certificate trust was reset."
            )
        }
    }

    /**
     * Step 1 of Android TV Remote v2 pairing: connects on port 6467 and triggers on-screen PIN.
     * Kept open only long enough to request PIN; completePairingWithPin() finishes handshake.
     */
    suspend fun requestPairingPin(controller: TvControllerProfile): SwitchResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val sslContext = buildMutualTlsContext()
                val socket = sslContext.socketFactory.createSocket() as SSLSocket
                socket.connect(InetSocketAddress(controller.hostIp, 6467), 4500)
                socket.soTimeout = 4500
                socket.startHandshake()

                val out = socket.outputStream
                val inp = socket.inputStream
                writeLengthPrefixedFrame(out, encodePairingRequest("Nova HDMI", "com.novahdmi.app"))
                readLengthPrefixedFrame(inp)
                writeLengthPrefixedFrame(out, encodePairingOption())
                readLengthPrefixedFrame(inp)
                writeLengthPrefixedFrame(out, encodePairingConfiguration())
                readLengthPrefixedFrame(inp)

                // Store active socket for PIN confirmation
                activePairingSocket?.let { runCatching { it.close() } }
                activePairingSocket = socket

                SwitchResult.PairingRequired(
                    message = "PIN displayed on ${controller.name}",
                    protocol = ControlProtocol.ANDROID_TV_REMOTE,
                    instructions = "Enter the 6-character hex code displayed on your TV screen to complete pairing."
                )
            }.getOrElse { err ->
                SwitchResult.Failure(
                    error = err.message ?: "Could not start Android TV pairing on port 6467",
                    protocol = ControlProtocol.ANDROID_TV_REMOTE
                )
            }
        }

    suspend fun completePairingWithPin(
        controller: TvControllerProfile,
        hexPin: String
    ): SwitchResult = withContext(Dispatchers.IO) {
        val socket = activePairingSocket ?: return@withContext SwitchResult.Failure(
            error = "No active pairing session",
            protocol = ControlProtocol.ANDROID_TV_REMOTE,
            guidance = "Start pairing again to show the PIN on your TV."
        )
        runCatching {
            val cleanPin = hexPin.trim()
            require(cleanPin.length >= 6) { "Enter the full 6-character PIN." }

            val session = socket.session
            val serverCert = session.peerCertificates.firstOrNull() as? X509Certificate
                ?: throw IllegalStateException("Missing TV certificate")
            val clientCert = session.localCertificates?.firstOrNull() as? X509Certificate
                ?: throw IllegalStateException("Missing client certificate")

            val clientPub = clientCert.publicKey as RSAPublicKey
            val serverPub = serverCert.publicKey as RSAPublicKey

            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(stripLeadingZero(clientPub.modulus.toByteArray()))
            digest.update(stripLeadingZero(clientPub.publicExponent.toByteArray()))
            digest.update(stripLeadingZero(serverPub.modulus.toByteArray()))
            digest.update(stripLeadingZero(serverPub.publicExponent.toByteArray()))
            val nonceBytes = cleanPin.substring(2).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            digest.update(nonceBytes)
            val secretHash = digest.digest()

            writeLengthPrefixedFrame(socket.outputStream, encodePairingSecret(secretHash))
            readLengthPrefixedFrame(socket.inputStream)
            socket.close()
            activePairingSocket = null

            SwitchResult.Success(
                message = "Paired with ${controller.name}",
                protocol = ControlProtocol.ANDROID_TV_REMOTE
            )
        }.getOrElse { err ->
            runCatching { socket.close() }
            activePairingSocket = null
            SwitchResult.Failure(
                error = err.message ?: "Pairing PIN verification failed",
                protocol = ControlProtocol.ANDROID_TV_REMOTE
            )
        }
    }

    private fun sendPhilipsJointSpace(ip: String, portNum: Int): SwitchResult {
        val key = when (portNum) {
            1 -> "Source"
            else -> "Source"
        }
        val url = "http://$ip:1925/6/input/key"
        val body = """{"key":"$key"}""".toRequestBody("application/json".toMediaType())
        return runCatching {
            val req = Request.Builder().url(url).post(body).build()
            NetworkHttpClientProvider.standardClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    SwitchResult.Success(
                        message = "Sent JointSpace key to Philips Android TV",
                        protocol = ControlProtocol.ANDROID_TV_REMOTE
                    )
                } else {
                    SwitchResult.Failure(
                        error = "JointSpace HTTP ${resp.code}",
                        protocol = ControlProtocol.ANDROID_TV_REMOTE
                    )
                }
            }
        }.getOrElse { err ->
            SwitchResult.Failure(
                error = err.message ?: "Philips JointSpace failed",
                protocol = ControlProtocol.ANDROID_TV_REMOTE
            )
        }
    }

    @Volatile
    private var activePairingSocket: SSLSocket? = null

    private fun buildMutualTlsContext(): SSLContext {
        val (privKey, cert) = loadOrCreateClientIdentity()
        val ks = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null, null)
            setKeyEntry("novahdmi", privKey, CharArray(0), arrayOf(cert))
        }
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(ks, CharArray(0))
        }
        val trustAll = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(c: Array<out X509Certificate>?, a: String?) = Unit
                override fun checkServerTrusted(c: Array<out X509Certificate>?, a: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
        )
        return SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, trustAll, SecureRandom())
        }
    }

    private fun loadOrCreateClientIdentity(): Pair<PrivateKey, X509Certificate> {
        val saved = repository.getAndroidTvClientKeyPair()
        if (saved != null) {
            runCatching {
                val privBytes = android.util.Base64.decode(saved.first, android.util.Base64.DEFAULT)
                val certBytes = android.util.Base64.decode(saved.second, android.util.Base64.DEFAULT)
                val privKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(privBytes))
                val cert = CertificateFactory.getInstance("X.509")
                    .generateCertificate(certBytes.inputStream()) as X509Certificate
                return privKey to cert
            }
        }

        val gen = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val pair = gen.generateKeyPair()
        val certDer = MinimalX509Builder.buildSelfSignedRsaCert(pair.public.encoded, pair.private)
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(certDer.inputStream()) as X509Certificate

        repository.saveAndroidTvClientKeyPair(
            android.util.Base64.encodeToString(pair.private.encoded, android.util.Base64.NO_WRAP),
            android.util.Base64.encodeToString(certDer, android.util.Base64.NO_WRAP)
        )
        return pair.private to cert
    }

    private fun writeLengthPrefixedFrame(out: OutputStream, msg: ByteArray) {
        var v = msg.size
        while ((v and 0x7F.inv()) != 0) {
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        out.write(v and 0x7F)
        out.write(msg)
    }

    private fun readLengthPrefixedFrame(inp: InputStream): ByteArray {
        var len = 0
        var shift = 0
        while (true) {
            val b = inp.read()
            if (b < 0) return ByteArray(0)
            len = len or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) break
            shift += 7
        }
        val buf = ByteArray(len)
        var read = 0
        while (read < len) {
            val n = inp.read(buf, read, len - read)
            if (n < 0) break
            read += n
        }
        return buf
    }

    // Minimal Protobuf wire encoders matching androidtvremote2 messages
    private fun encodeRemoteConfigure(): ByteArray {
        val deviceInfo = ByteArrayOutputStream().apply {
            writeProtoString(1, "Nova HDMI")
            writeProtoString(2, "FireTV")
            writeProtoString(3, "1.0.0")
            writeProtoString(4, "com.novahdmi.app")
            writeProtoString(5, "1.0")
        }.toByteArray()
        val configure = ByteArrayOutputStream().apply {
            writeProtoVarint(1, 622)
            writeProtoBytes(2, deviceInfo)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            writeProtoBytes(1, configure)
        }.toByteArray()
    }

    private fun encodeRemoteSetActive(active: Int): ByteArray {
        val inner = ByteArrayOutputStream().apply {
            writeProtoVarint(1, active)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            writeProtoBytes(2, inner)
        }.toByteArray()
    }

    private fun encodeRemoteKeyInject(keyCode: Int, direction: Int): ByteArray {
        val inner = ByteArrayOutputStream().apply {
            writeProtoVarint(1, keyCode)
            writeProtoVarint(2, direction)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            writeProtoBytes(10, inner)
        }.toByteArray()
    }

    private fun encodePairingRequest(clientName: String, serviceName: String): ByteArray {
        val inner = ByteArrayOutputStream().apply {
            writeProtoString(1, serviceName)
            writeProtoString(2, clientName)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            writeProtoVarint(1, 2)
            writeProtoVarint(2, 200)
            writeProtoBytes(10, inner)
        }.toByteArray()
    }

    private fun encodePairingOption(): ByteArray {
        val encoding = ByteArrayOutputStream().apply {
            writeProtoVarint(1, 3) // ENCODING_TYPE_HEXADECIMAL
            writeProtoVarint(2, 6)
        }.toByteArray()
        val inner = ByteArrayOutputStream().apply {
            writeProtoBytes(1, encoding)
            writeProtoVarint(3, 1) // ROLE_TYPE_INPUT
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            writeProtoVarint(1, 2)
            writeProtoVarint(2, 200)
            writeProtoBytes(20, inner)
        }.toByteArray()
    }

    private fun encodePairingConfiguration(): ByteArray {
        val encoding = ByteArrayOutputStream().apply {
            writeProtoVarint(1, 3)
            writeProtoVarint(2, 6)
        }.toByteArray()
        val inner = ByteArrayOutputStream().apply {
            writeProtoBytes(1, encoding)
            writeProtoVarint(2, 1)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            writeProtoVarint(1, 2)
            writeProtoVarint(2, 200)
            writeProtoBytes(30, inner)
        }.toByteArray()
    }

    private fun encodePairingSecret(secret: ByteArray): ByteArray {
        val inner = ByteArrayOutputStream().apply {
            writeProtoBytes(1, secret)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            writeProtoVarint(1, 2)
            writeProtoVarint(2, 200)
            writeProtoBytes(40, inner)
        }.toByteArray()
    }

    private fun ByteArrayOutputStream.writeProtoVarint(field: Int, value: Int) {
        writeVarint((field shl 3) or 0)
        writeVarint(value)
    }

    private fun ByteArrayOutputStream.writeProtoString(field: Int, value: String) {
        writeProtoBytes(field, value.toByteArray(Charsets.UTF_8))
    }

    private fun ByteArrayOutputStream.writeProtoBytes(field: Int, bytes: ByteArray) {
        writeVarint((field shl 3) or 2)
        writeVarint(bytes.size)
        write(bytes)
    }

    private fun ByteArrayOutputStream.writeVarint(input: Int) {
        var v = input
        while ((v and 0x7F.inv()) != 0) {
            write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        write(v and 0x7F)
    }

    private fun stripLeadingZero(bytes: ByteArray): ByteArray {
        return if (bytes.size > 1 && bytes[0] == 0.toByte()) bytes.copyOfRange(1, bytes.size) else bytes
    }
}

private object MinimalX509Builder {
    fun buildSelfSignedRsaCert(subjectPubKeySpki: ByteArray, privateKey: PrivateKey): ByteArray {
        // Minimal ASN.1 DER X.509 v3 self-signed certificate signed with SHA256withRSA
        val version = derTag(0xA0, derInteger(BigInteger.valueOf(2)))
        val serial = derInteger(BigInteger(64, SecureRandom()).abs())
        val sigAlg = derSequence(
            byteArrayOf(0x06, 0x09, 0x2A, 0x86.toByte(), 0x48, 0x86.toByte(), 0xF7.toByte(), 0x0D, 0x01, 0x01, 0x0B, 0x05, 0x00)
        )
        val cnAttr = derSequence(
            byteArrayOf(0x06, 0x03, 0x55, 0x04, 0x03) + derUtf8String("NovaHDMI")
        )
        val name = derSequence(derSet(cnAttr))
        val now = Date()
        val end = Date(now.time + 10L * 365L * 24L * 3600L * 1000L)
        val validity = derSequence(derUtcTime(now) + derUtcTime(end))

        val tbs = derSequence(version + serial + sigAlg + name + validity + name + subjectPubKeySpki)

        val sig = java.security.Signature.getInstance("SHA256withRSA").apply {
            initSign(privateKey)
            update(tbs)
        }.sign()

        val bitStringSig = derTag(0x03, byteArrayOf(0x00) + sig)
        return derSequence(tbs + sigAlg + bitStringSig)
    }

    private fun derSequence(content: ByteArray) = derTag(0x30, content)
    private fun derSet(content: ByteArray) = derTag(0x31, content)
    private fun derInteger(value: BigInteger) = derTag(0x02, value.toByteArray())
    private fun derUtf8String(str: String) = derTag(0x0C, str.toByteArray(Charsets.UTF_8))

    private fun derUtcTime(date: Date): ByteArray {
        val fmt = java.text.SimpleDateFormat("yyMMddHHmmss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        return derTag(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val len = content.size
        val lenBytes = when {
            len < 128 -> byteArrayOf(len.toByte())
            len <= 0xFF -> byteArrayOf(0x81.toByte(), len.toByte())
            else -> byteArrayOf(0x82.toByte(), ((len shr 8) and 0xFF).toByte(), (len and 0xFF).toByte())
        }
        return byteArrayOf(tag.toByte()) + lenBytes + content
    }
}
