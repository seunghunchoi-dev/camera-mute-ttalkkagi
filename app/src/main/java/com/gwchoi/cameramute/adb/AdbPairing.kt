package com.gwchoi.cameramute.adb

import android.content.Context
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 무선 디버깅 '페어링 코드로 기기 페어링' 클라이언트.
 * AOSP adb 의 pairing_connection / pairing_auth 와 같은 절차를 따른다.
 */
object AdbPairing {
    private const val EXPORTED_KEY_LABEL = "adb-label\u0000"
    private const val EXPORTED_KEY_SIZE = 64
    private val CLIENT_NAME = "adb pair client\u0000".toByteArray()
    private val SERVER_NAME = "adb pair server\u0000".toByteArray()
    private val HKDF_INFO = "adb pairing_auth aes-128-gcm key".toByteArray()

    private const val HEADER_VERSION: Byte = 1
    private const val TYPE_SPAKE2_MSG: Byte = 0
    private const val TYPE_PEER_INFO: Byte = 1
    private const val PEER_INFO_SIZE = 8192
    private const val MAX_PAYLOAD = 2 * PEER_INFO_SIZE

    class WrongCodeException : IOException("페어링 코드가 맞지 않습니다.")

    fun pair(context: Context, host: String, port: Int, code: String) {
        val key = AdbKey.get(context)
        Socket().use { raw ->
            raw.connect(InetSocketAddress(host, port), 5000)
            raw.tcpNoDelay = true
            raw.soTimeout = 15000
            val ssl = Tls.wrap(key, raw, host, port)
            val input = DataInputStream(ssl.inputStream)
            val output = DataOutputStream(ssl.outputStream)

            // 연결을 가로채지 못하도록 TLS 키 자료를 비밀번호 뒤에 붙인다
            val ekm = Tls.exportKeyingMaterial(ssl, EXPORTED_KEY_LABEL, EXPORTED_KEY_SIZE)
            val spake = Spake2(CLIENT_NAME, SERVER_NAME)
            val myMsg = spake.generateMessage(code.trim().toByteArray() + ekm)

            writePacket(output, TYPE_SPAKE2_MSG, myMsg)
            val theirMsg = try {
                readPacket(input, TYPE_SPAKE2_MSG)
            } catch (e: IOException) {
                throw IOException("휴대폰이 페어링을 거부했습니다. 페어링 코드 창이 열려 있는지 확인하세요.", e)
            }
            val sharedKey = spake.processMessage(theirMsg) ?: throw WrongCodeException()
            val aesKey = hkdfSha256(sharedKey, HKDF_INFO, 16)

            val peerInfo = ByteArray(PEER_INFO_SIZE)
            peerInfo[0] = 0 // ADB_RSA_PUB_KEY
            val pub = key.adbPublicKeyWithName()
            System.arraycopy(pub, 0, peerInfo, 1, minOf(pub.size, PEER_INFO_SIZE - 1))
            writePacket(output, TYPE_PEER_INFO, gcm(Cipher.ENCRYPT_MODE, aesKey, peerInfo))

            // 코드가 틀리면 휴대폰이 우리 메시지를 풀지 못해 연결을 끊는다
            val theirInfo = try {
                readPacket(input, TYPE_PEER_INFO)
            } catch (e: IOException) {
                throw WrongCodeException()
            }
            runCatching { gcm(Cipher.DECRYPT_MODE, aesKey, theirInfo) }
                .getOrElse { throw WrongCodeException() }
            runCatching { ssl.close() }
        }
    }

    private fun writePacket(out: DataOutputStream, type: Byte, payload: ByteArray) {
        val header = ByteBuffer.allocate(6).order(ByteOrder.BIG_ENDIAN)
            .put(HEADER_VERSION).put(type).putInt(payload.size).array()
        out.write(header)
        out.write(payload)
        out.flush()
    }

    private fun readPacket(input: DataInputStream, expected: Byte): ByteArray {
        val version = input.readByte()
        val type = input.readByte()
        val size = input.readInt()
        if (version != HEADER_VERSION || type != expected || size <= 0 || size > MAX_PAYLOAD) {
            throw IOException("페어링 응답 형식이 올바르지 않습니다.")
        }
        return ByteArray(size).also { input.readFully(it) }
    }

    // 암호화·복호화 모두 첫 메시지이므로 순번(nonce)은 0이다
    private fun gcm(mode: Int, key: ByteArray, data: ByteArray): ByteArray =
        Cipher.getInstance("AES/GCM/NoPadding").run {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, ByteArray(12)))
            doFinal(data)
        }

    private fun hkdfSha256(ikm: ByteArray, info: ByteArray, length: Int): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(ByteArray(32), "HmacSHA256"))
        val prk = mac.doFinal(ikm)
        mac.init(SecretKeySpec(prk, "HmacSHA256"))
        mac.update(info)
        mac.update(1.toByte())
        return mac.doFinal().copyOf(length)
    }
}
