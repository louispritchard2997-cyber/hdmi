package com.novahdmi.app.switching

import android.util.Base64
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.DiscoveredNetworkDevice
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SwitchResult
import com.novahdmi.app.model.TvControllerProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.Calendar
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class BroadLinkDriver {

    companion object {
        private val INITIAL_AES_KEY = byteArrayOf(
            0x09, 0x76, 0x28, 0x34, 0x3f, 0xe9.toByte(), 0x9e.toByte(), 0x23,
            0x76, 0x5c, 0x15, 0x13, 0xac.toByte(), 0xcf.toByte(), 0x8b.toByte(), 0xef.toByte()
        )
        private val AES_IV = byteArrayOf(
            0x56, 0x2e, 0x17, 0x99.toByte(), 0x6d, 0x09, 0x3d, 0x28,
            0xdd.toByte(), 0xb3.toByte(), 0xba.toByte(), 0x69, 0x5a, 0x2e, 0x6f, 0x58
        )
        private val MAGIC = byteArrayOf(
            0x5a, 0xa5.toByte(), 0xaa.toByte(), 0x55,
            0x5a, 0xa5.toByte(), 0xaa.toByte(), 0x55
        )

        fun discoverBroadLinkDevices(): List<DiscoveredNetworkDevice> {
            val found = mutableListOf<DiscoveredNetworkDevice>()
            runCatching {
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    socket.soTimeout = 1800
                    val packet = buildDiscoveryPacket()
                    val broadcast = InetAddress.getByName("255.255.255.255")
                    socket.send(DatagramPacket(packet, packet.size, broadcast, 80))

                    val buffer = ByteArray(1024)
                    val seenIps = hashSetOf<String>()
                    while (true) {
                        val recv = DatagramPacket(buffer, buffer.size)
                        socket.receive(recv)
                        val ip = recv.address.hostAddress ?: continue
                        if (!seenIps.add(ip) || recv.length < 0x40) continue
                        val devType = (recv.data[0x34].toInt() and 0xFF) or
                            ((recv.data[0x35].toInt() and 0xFF) shl 8)
                        val macBytes = recv.data.copyOfRange(0x3a, 0x40).reversed()
                        val macStr = macBytes.joinToString(":") { "%02X".format(it) }
                        found.add(
                            DiscoveredNetworkDevice(
                                id = "broadlink_$ip",
                                friendlyName = "BroadLink RM (0x${devType.toString(16)})",
                                manufacturer = "BroadLink",
                                modelName = "RM IR/RF Blaster",
                                ipAddress = ip,
                                port = 80,
                                inferredProtocol = ControlProtocol.BROADLINK_IR,
                                discoveryMethod = "BroadLink UDP",
                                macAddress = macStr,
                                extraInfo = "DeviceType=0x${devType.toString(16)}"
                            )
                        )
                    }
                }
            }
            return found
        }

        private fun buildDiscoveryPacket(): ByteArray {
            val packet = ByteArray(48)
            val cal = Calendar.getInstance()
            val tzHours = (cal.timeZone.rawOffset / 3600000)
            packet[0x08] = (tzHours and 0xFF).toByte()
            packet[0x09] = ((tzHours shr 8) and 0xFF).toByte()
            packet[0x0a] = ((tzHours shr 16) and 0xFF).toByte()
            packet[0x0b] = ((tzHours shr 24) and 0xFF).toByte()
            val year = cal.get(Calendar.YEAR)
            packet[0x0c] = (year and 0xFF).toByte()
            packet[0x0d] = ((year shr 8) and 0xFF).toByte()
            packet[0x0e] = cal.get(Calendar.MINUTE).toByte()
            packet[0x0f] = cal.get(Calendar.HOUR_OF_DAY).toByte()
            packet[0x10] = (year % 100).toByte()
            packet[0x11] = cal.get(Calendar.DAY_OF_WEEK).toByte()
            packet[0x12] = cal.get(Calendar.DAY_OF_MONTH).toByte()
            packet[0x13] = (cal.get(Calendar.MONTH) + 1).toByte()
            packet[0x18] = 192.toByte()
            packet[0x19] = 168.toByte()
            packet[0x1a] = 1
            packet[0x1b] = 1
            packet[0x1c] = (80 and 0xFF).toByte()
            packet[0x1d] = 0
            packet[0x26] = 6
            val checksum = checksum(packet)
            packet[0x20] = (checksum and 0xFF).toByte()
            packet[0x21] = ((checksum shr 8) and 0xFF).toByte()
            return packet
        }

        private fun checksum(data: ByteArray): Int {
            var sum = 0xbeaf
            for (b in data) sum += (b.toInt() and 0xFF)
            return sum and 0xFFFF
        }
    }

    private data class AuthSession(
        val deviceId: ByteArray,
        val sessionKey: ByteArray,
        var packetCount: Int
    )

    suspend fun sendIrCode(
        controller: TvControllerProfile,
        source: HdmiSource
    ): SwitchResult = withContext(Dispatchers.IO) {
        val rawIr = source.switchConfig.broadlinkIrBase64.trim()
        if (rawIr.isBlank()) {
            return@withContext SwitchResult.Failure(
                error = "No BroadLink IR payload configured for ${source.name}",
                protocol = ControlProtocol.BROADLINK_IR,
                guidance = "Use 'Learn IR Code' in source settings or paste a Base64/Hex BroadLink IR packet."
            )
        }
        val irBytes = decodeIrPayload(rawIr) ?: return@withContext SwitchResult.Failure(
            error = "Invalid IR code format",
            protocol = ControlProtocol.BROADLINK_IR,
            guidance = "Provide valid Base64 or Hex bytes."
        )

        val session = authenticate(controller) ?: return@withContext SwitchResult.Failure(
            error = "BroadLink auth failed at ${controller.hostIp}:80",
            protocol = ControlProtocol.BROADLINK_IR,
            guidance = "Ensure 'Lock Device' is OFF in the BroadLink mobile app so local LAN control is permitted."
        )

        val isRm4 = isRm4Device(controller.broadlinkDeviceType)
        val payload = if (isRm4) {
            ByteArray(6 + irBytes.size).apply {
                this[0] = 0x04
                this[1] = 0x00
                this[2] = 0x02
                this[3] = 0x00
                this[4] = 0x00
                this[5] = 0x00
                System.arraycopy(irBytes, 0, this, 6, irBytes.size)
            }
        } else {
            ByteArray(4 + irBytes.size).apply {
                this[0] = 0x02
                System.arraycopy(irBytes, 0, this, 4, irBytes.size)
            }
        }

        session.packetCount++
        val packet = buildCommandPacket(
            command = 0x006a,
            deviceType = controller.broadlinkDeviceType,
            packetCount = session.packetCount,
            deviceId = session.deviceId,
            mac = parseMac(controller.macAddress),
            payload = payload,
            aesKey = session.sessionKey
        )

        val resp = sendUdp(controller.hostIp, packet)
        if (resp != null && resp.size >= 0x24) {
            val errCode = (resp[0x22].toInt() and 0xFF) or ((resp[0x23].toInt() and 0xFF) shl 8)
            if (errCode == 0) {
                SwitchResult.Success(
                    message = "Transmitted BroadLink IR command for ${source.name}",
                    protocol = ControlProtocol.BROADLINK_IR
                )
            } else {
                SwitchResult.Failure(
                    error = "BroadLink device returned error code $errCode",
                    protocol = ControlProtocol.BROADLINK_IR
                )
            }
        } else {
            SwitchResult.Failure(
                error = "No response from BroadLink RM at ${controller.hostIp}",
                protocol = ControlProtocol.BROADLINK_IR
            )
        }
    }

    suspend fun learnIrCode(
        controller: TvControllerProfile,
        timeoutMs: Long = 8000L
    ): Result<String> = withContext(Dispatchers.IO) {
        val session = authenticate(controller)
            ?: return@withContext Result.failure(IllegalStateException("Could not authenticate with BroadLink RM at ${controller.hostIp}"))

        val isRm4 = isRm4Device(controller.broadlinkDeviceType)
        val enterPayload = if (isRm4) {
            byteArrayOf(0x04, 0x00, 0x03, 0x00, 0x00, 0x00)
        } else {
            byteArrayOf(0x03, 0x00, 0x00, 0x00)
        }
        session.packetCount++
        sendUdp(
            controller.hostIp,
            buildCommandPacket(
                command = 0x006a,
                deviceType = controller.broadlinkDeviceType,
                packetCount = session.packetCount,
                deviceId = session.deviceId,
                mac = parseMac(controller.macAddress),
                payload = enterPayload,
                aesKey = session.sessionKey
            )
        )

        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            delay(500L)
            session.packetCount++
            val checkPayload = if (isRm4) {
                byteArrayOf(0x04, 0x00, 0x04, 0x00, 0x00, 0x00)
            } else {
                byteArrayOf(0x04, 0x00, 0x00, 0x00)
            }
            val resp = sendUdp(
                controller.hostIp,
                buildCommandPacket(
                    command = 0x006a,
                    deviceType = controller.broadlinkDeviceType,
                    packetCount = session.packetCount,
                    deviceId = session.deviceId,
                    mac = parseMac(controller.macAddress),
                    payload = checkPayload,
                    aesKey = session.sessionKey
                )
            )
            if (resp != null && resp.size > 0x38) {
                val errCode = (resp[0x22].toInt() and 0xFF) or ((resp[0x23].toInt() and 0xFF) shl 8)
                if (errCode == 0) {
                    val decrypted = decryptAesNoPadding(resp.copyOfRange(0x38, resp.size), session.sessionKey)
                    val offset = if (isRm4) 6 else 4
                    if (decrypted.size > offset) {
                        val ir = decrypted.copyOfRange(offset, decrypted.size)
                        return@withContext Result.success(Base64.encodeToString(ir, Base64.NO_WRAP))
                    }
                }
            }
        }
        Result.failure(IllegalStateException("Timed out waiting for remote IR press."))
    }

    private fun authenticate(controller: TvControllerProfile): AuthSession? {
        val payload = ByteArray(80)
        payload[0x04] = 0x31
        payload[0x13] = 0x01
        payload[0x2d] = 0x01
        val name = "NovaHDMI".toByteArray(Charsets.UTF_8)
        System.arraycopy(name, 0, payload, 0x30, name.size)

        val packet = buildCommandPacket(
            command = 0x0065,
            deviceType = controller.broadlinkDeviceType,
            packetCount = 1,
            deviceId = ByteArray(4),
            mac = parseMac(controller.macAddress),
            payload = payload,
            aesKey = INITIAL_AES_KEY
        )

        val resp = sendUdp(controller.hostIp, packet) ?: return null
        if (resp.size <= 0x38) return null
        val decrypted = runCatching {
            decryptAesNoPadding(resp.copyOfRange(0x38, resp.size), INITIAL_AES_KEY)
        }.getOrNull() ?: return null
        if (decrypted.size < 0x14) return null
        val devId = decrypted.copyOfRange(0x00, 0x04)
        val key = decrypted.copyOfRange(0x04, 0x14)
        return AuthSession(deviceId = devId, sessionKey = key, packetCount = 1)
    }

    private fun buildCommandPacket(
        command: Int,
        deviceType: Int,
        packetCount: Int,
        deviceId: ByteArray,
        mac: ByteArray,
        payload: ByteArray,
        aesKey: ByteArray
    ): ByteArray {
        val paddedLen = if (payload.isEmpty()) 0 else ((payload.size + 15) / 16) * 16
        val paddedPayload = ByteArray(paddedLen)
        System.arraycopy(payload, 0, paddedPayload, 0, payload.size)

        val encrypted = if (paddedPayload.isNotEmpty()) {
            encryptAesNoPadding(paddedPayload, aesKey)
        } else {
            ByteArray(0)
        }

        val packet = ByteArray(56 + encrypted.size)
        System.arraycopy(MAGIC, 0, packet, 0, MAGIC.size)
        packet[0x24] = (deviceType and 0xFF).toByte()
        packet[0x25] = ((deviceType shr 8) and 0xFF).toByte()
        packet[0x26] = (command and 0xFF).toByte()
        packet[0x27] = ((command shr 8) and 0xFF).toByte()
        packet[0x28] = (packetCount and 0xFF).toByte()
        packet[0x29] = ((packetCount shr 8) and 0xFF).toByte()
        System.arraycopy(mac, 0, packet, 0x2a, 6)
        System.arraycopy(deviceId, 0, packet, 0x30, 4)

        val payloadChecksum = checksum(paddedPayload)
        packet[0x34] = (payloadChecksum and 0xFF).toByte()
        packet[0x35] = ((payloadChecksum shr 8) and 0xFF).toByte()

        System.arraycopy(encrypted, 0, packet, 56, encrypted.size)

        val totalChecksum = checksum(packet)
        packet[0x20] = (totalChecksum and 0xFF).toByte()
        packet[0x21] = ((totalChecksum shr 8) and 0xFF).toByte()
        return packet
    }

    private fun encryptAesNoPadding(data: ByteArray, key: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(AES_IV))
        return cipher.doFinal(data)
    }

    private fun decryptAesNoPadding(data: ByteArray, key: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(AES_IV))
        return cipher.doFinal(data)
    }

    private fun sendUdp(ip: String, data: ByteArray): ByteArray? {
        return runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 2500
                val addr = InetAddress.getByName(ip)
                socket.send(DatagramPacket(data, data.size, addr, 80))
                val buf = ByteArray(1024)
                val recv = DatagramPacket(buf, buf.size)
                socket.receive(recv)
                recv.data.copyOfRange(0, recv.length)
            }
        }.getOrNull()
    }

    private fun parseMac(macStr: String): ByteArray {
        val clean = macStr.replace(":", "").replace("-", "").trim()
        if (clean.length != 12) return byteArrayOf(0x12, 0x34, 0x56, 0x78, 0x9a.toByte(), 0xbc.toByte())
        return ByteArray(6) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }.reversedArray()
    }

    private fun isRm4Device(deviceType: Int): Boolean {
        return deviceType in setOf(0x51da, 0x5f36, 0x6026, 0x610e, 0x610f, 0x62bc, 0x62be, 0x648d, 0x653a)
    }

    private fun decodeIrPayload(raw: String): ByteArray? {
        val trimmed = raw.trim()
        return runCatching {
            if (trimmed.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' || it == ' ' }) {
                val hex = trimmed.replace(" ", "")
                if (hex.length % 2 == 0) {
                    ByteArray(hex.length / 2) { i ->
                        hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                    }
                } else {
                    Base64.decode(trimmed, Base64.DEFAULT)
                }
            } else {
                Base64.decode(trimmed, Base64.DEFAULT)
            }
        }.getOrNull()
    }
}
