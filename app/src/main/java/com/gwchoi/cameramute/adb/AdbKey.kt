package com.gwchoi.cameramute.adb

import android.content.Context
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 이 앱이 adbd 에 자신을 증명할 때 쓰는 RSA 키와 자체 서명 인증서.
 * 처음 한 번 만들어 앱 전용 폴더에 저장한다. (PC의 ~/.android/adbkey 에 해당)
 */
class AdbKey private constructor(
    val privateKey: PrivateKey,
    val certificate: X509Certificate,
) {
    private val publicKey: RSAPublicKey get() = certificate.publicKey as RSAPublicKey

    /** 페어링 때 보내는 'base64(안드로이드 RSA 공개키) 이름\0' 문자열. */
    fun adbPublicKeyWithName(): ByteArray {
        val encoded = Base64.encodeToString(androidPubkey(publicKey), Base64.NO_WRAP)
        return "$encoded $DEVICE_NAME\u0000".toByteArray(Charsets.UTF_8)
    }

    companion object {
        /** 휴대폰의 [무선 디버깅 → 페어링된 기기] 목록에 보이는 이름. */
        const val DEVICE_NAME = "CameraMuteTtalkkagi"
        private const val KEY_FILE = "adbkey.pk8"
        private const val CERT_FILE = "adbkey.crt"

        @Volatile private var cached: AdbKey? = null

        fun get(context: Context): AdbKey = cached ?: synchronized(this) {
            cached ?: loadOrCreate(context.filesDir).also { cached = it }
        }

        private fun loadOrCreate(dir: File): AdbKey {
            val keyFile = File(dir, KEY_FILE)
            val certFile = File(dir, CERT_FILE)
            if (keyFile.isFile && certFile.isFile) {
                val loaded = runCatching {
                    val key = KeyFactory.getInstance("RSA")
                        .generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
                    val cert = certFile.inputStream().use {
                        CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate
                    }
                    AdbKey(key, cert)
                }.getOrNull()
                if (loaded != null) return loaded
            }
            val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
            val certDer = selfSignedCertificate(pair.public as RSAPublicKey, pair.private)
            val cert = CertificateFactory.getInstance("X.509")
                .generateCertificate(certDer.inputStream()) as X509Certificate
            keyFile.writeBytes(pair.private.encoded)
            certFile.writeBytes(certDer)
            return AdbKey(pair.private, cert)
        }

        /** adb 의 RSAPublicKey 구조체(524바이트, 리틀엔디언). */
        private fun androidPubkey(key: RSAPublicKey): ByteArray {
            val n = key.modulus
            val r32 = BigInteger.ONE.shiftLeft(32)
            val n0inv = n.mod(r32).modInverse(r32).negate().mod(r32)
            val rr = BigInteger.ONE.shiftLeft(2048).modPow(BigInteger.valueOf(2), n)
            return ByteBuffer.allocate(4 + 4 + 256 + 256 + 4).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(2048 / 32)
                putInt(n0inv.toInt())
                put(Ed25519.toLe(n, 256))
                put(Ed25519.toLe(rr, 256))
                putInt(key.publicExponent.toInt())
            }.array()
        }

        // ------------------------------------------------- 최소한의 X.509 DER 생성기

        private fun selfSignedCertificate(publicKey: RSAPublicKey, privateKey: PrivateKey): ByteArray {
            val sha256WithRsa = seq(
                tlv(0x06, bytes(0x2a, 0x86, 0x48, 0x86, 0xf7, 0x0d, 0x01, 0x01, 0x0b)),
                bytes(0x05, 0x00),
            )
            val commonName = tlv(0x06, bytes(0x55, 0x04, 0x03))
            val name = seq(set(seq(commonName, tlv(0x0c, DEVICE_NAME.toByteArray()))))
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            val validity = seq(utcTime(Date(now - day)), utcTime(Date(now + 30L * 365 * day)))
            val tbs = seq(
                tlv(0xa0, integer(BigInteger.valueOf(2))),   // v3
                integer(BigInteger.valueOf(now)),             // 일련번호
                sha256WithRsa,
                name,
                validity,
                name,
                publicKey.encoded,                            // SubjectPublicKeyInfo
            )
            val signature = Signature.getInstance("SHA256withRSA").run {
                initSign(privateKey)
                update(tbs)
                sign()
            }
            return seq(tbs, sha256WithRsa, tlv(0x03, byteArrayOf(0) + signature))
        }

        private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

        private fun tlv(tag: Int, value: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(tag)
            val len = value.size
            when {
                len < 0x80 -> out.write(len)
                len < 0x100 -> { out.write(0x81); out.write(len) }
                else -> { out.write(0x82); out.write(len shr 8); out.write(len and 0xff) }
            }
            out.write(value)
            return out.toByteArray()
        }

        private fun concat(parts: Array<out ByteArray>) = parts.fold(ByteArray(0)) { a, b -> a + b }
        private fun seq(vararg parts: ByteArray) = tlv(0x30, concat(parts))
        private fun set(vararg parts: ByteArray) = tlv(0x31, concat(parts))
        private fun integer(v: BigInteger) = tlv(0x02, v.toByteArray())
        private fun utcTime(date: Date): ByteArray {
            val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return tlv(0x17, fmt.format(date).toByteArray())
        }
    }
}
