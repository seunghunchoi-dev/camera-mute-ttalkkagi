package com.gwchoi.cameramute.adb

import java.math.BigInteger

/**
 * SPAKE2 계산에 필요한 만큼만 구현한 Ed25519 곡선 연산 (아핀 좌표, BigInteger).
 * 페어링 때 한 번만 쓰이므로 속도보다 단순함을 택했다.
 */
internal object Ed25519 {
    val Q: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    val L: BigInteger = BigInteger.ONE.shiftLeft(252).add(BigInteger("27742317777372353535851937790883648493"))
    private val D: BigInteger = BigInteger.valueOf(-121665)
        .multiply(BigInteger.valueOf(121666).modInverse(Q)).mod(Q)
    private val SQRT_M1: BigInteger = BigInteger.valueOf(2).modPow(Q.subtract(BigInteger.ONE).shiftRight(2), Q)

    data class Point(val x: BigInteger, val y: BigInteger)

    val IDENTITY = Point(BigInteger.ZERO, BigInteger.ONE)
    val BASE: Point = decode(hex("5866666666666666666666666666666666666666666666666666666666666666"))!!

    fun add(p: Point, r: Point): Point {
        val x1x2 = p.x.multiply(r.x).mod(Q)
        val y1y2 = p.y.multiply(r.y).mod(Q)
        val dxy = D.multiply(x1x2).multiply(y1y2).mod(Q)
        val x3 = p.x.multiply(r.y).add(p.y.multiply(r.x))
            .multiply(BigInteger.ONE.add(dxy).modInverse(Q)).mod(Q)
        val y3 = y1y2.add(x1x2)
            .multiply(BigInteger.ONE.subtract(dxy).mod(Q).modInverse(Q)).mod(Q)
        return Point(x3, y3)
    }

    fun negate(p: Point) = Point(Q.subtract(p.x).mod(Q), p.y)

    fun mul(p: Point, k: BigInteger): Point {
        var result = IDENTITY
        for (i in k.bitLength() - 1 downTo 0) {
            result = add(result, result)
            if (k.testBit(i)) result = add(result, p)
        }
        return result
    }

    fun encode(p: Point): ByteArray {
        val v = if (p.x.testBit(0)) p.y.setBit(255) else p.y
        return toLe(v, 32)
    }

    /** 32바이트 압축 표현을 점으로 푼다. 곡선 위의 점이 아니면 null. */
    fun decode(s: ByteArray): Point? {
        if (s.size != 32) return null
        val v = fromLe(s)
        val sign = v.testBit(255)
        val y = v.clearBit(255)
        if (y >= Q) return null
        val yy = y.multiply(y).mod(Q)
        val u = yy.subtract(BigInteger.ONE).mod(Q)
        val w = D.multiply(yy).add(BigInteger.ONE).mod(Q)
        val xx = u.multiply(w.modInverse(Q)).mod(Q)
        var x = xx.modPow(Q.add(BigInteger.valueOf(3)).shiftRight(3), Q)
        if (x.multiply(x).subtract(xx).mod(Q).signum() != 0) x = x.multiply(SQRT_M1).mod(Q)
        if (x.multiply(x).subtract(xx).mod(Q).signum() != 0) return null
        if (x.testBit(0) != sign) x = Q.subtract(x).mod(Q)
        return Point(x, y)
    }

    fun fromLe(b: ByteArray): BigInteger = BigInteger(1, b.reversedArray())

    fun toLe(v: BigInteger, size: Int): ByteArray {
        val be = v.toByteArray()
        val out = ByteArray(size)
        for (i in be.indices) {
            val pos = be.size - 1 - i
            if (i < size) out[i] = be[pos]
        }
        return out
    }

    fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
