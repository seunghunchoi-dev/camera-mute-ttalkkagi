package com.gwchoi.cameramute.adb

import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * 안드로이드 adbd(BoringSSL spake25519)와 호환되는 SPAKE2 클라이언트(Alice) 구현.
 *
 * - M/N 점은 BoringSSL 이 쓰는 'edwards25519 point generation seed (M)/(N)' 에서 만든 점이다.
 * - 비밀번호 스칼라에는 BoringSSL 과 같은 '스칼라 보정(password scalar hack)'을 적용한다.
 */
internal class Spake2(private val myName: ByteArray, private val theirName: ByteArray) {

    // x25519_sc_reduce 후 left_shift_3 (보조인자 8 곱하기)
    private val privateKey: BigInteger =
        Ed25519.fromLe(ByteArray(64).also { SecureRandom().nextBytes(it) }).mod(Ed25519.L).shiftLeft(3)
    private var pwScalar: BigInteger = BigInteger.ZERO
    private lateinit var passwordHash: ByteArray
    private lateinit var myMsg: ByteArray

    fun generateMessage(password: ByteArray): ByteArray {
        passwordHash = MessageDigest.getInstance("SHA-512").digest(password)
        var w = Ed25519.fromLe(passwordHash).mod(Ed25519.L)
        var order = Ed25519.L
        for (bit in 0..2) {
            if (w.testBit(bit)) w = w.add(order)
            order = order.shiftLeft(1)
        }
        pwScalar = w
        val p = Ed25519.mul(Ed25519.BASE, privateKey)
        val mask = Ed25519.mul(POINT_M, w)
        myMsg = Ed25519.encode(Ed25519.add(p, mask))
        return myMsg
    }

    /** 상대 메시지로 공유 키(64바이트)를 만든다. 상대 점이 잘못됐으면 null. */
    fun processMessage(theirMsg: ByteArray): ByteArray? {
        val qStar = Ed25519.decode(theirMsg) ?: return null
        val peersMask = Ed25519.mul(POINT_N, pwScalar)
        val q = Ed25519.add(qStar, Ed25519.negate(peersMask))
        val shared = Ed25519.encode(Ed25519.mul(q, privateKey))

        val sha = MessageDigest.getInstance("SHA-512")
        fun update(data: ByteArray) {
            sha.update(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(data.size.toLong()).array())
            sha.update(data)
        }
        update(myName)
        update(theirName)
        update(myMsg)
        update(theirMsg)
        update(shared)
        update(passwordHash)
        return sha.digest()
    }

    companion object {
        private val POINT_M = Ed25519.decode(
            Ed25519.hex("5ada7e4bf6ddd9adb6626d32131c6b5c51a1e347a3478f53cfcf441b88eed12e")
        )!!
        private val POINT_N = Ed25519.decode(
            Ed25519.hex("10e3df0ae37d8e7a99b5fe74b44672103dbddcbd06af680d71329a11693bc778")
        )!!
    }
}
