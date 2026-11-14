package com.gwchoi.cameramute.adb

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 휴대폰 자신의 adbd(무선 디버깅)에 붙어 셸 명령을 실행하는 최소한의 ADB 클라이언트.
 * 연결 → STLS(TLS 1.3) → CNXN → OPEN("shell:...") 순서로 진행한다.
 */
class AdbClient private constructor(private val socket: Socket) : Closeable {
    private lateinit var input: DataInputStream
    private lateinit var output: OutputStream
    private var maxData = 4096
    private var nextLocalId = 1
    private var active: Socket = socket  // TLS 를 얹은 뒤에는 SSLSocket

    class NotPairedException : IOException("이 앱이 아직 페어링되지 않았습니다.")

    private data class Message(val command: Int, val arg0: Int, val arg1: Int, val data: ByteArray)

    private fun handshake(key: AdbKey, host: String, port: Int) {
        input = DataInputStream(socket.getInputStream())
        output = socket.getOutputStream()
        send(A_CNXN, A_VERSION, MAX_DATA, "host::\u0000".toByteArray())

        val first = read()
        when (first.command) {
            A_STLS -> {
                send(A_STLS, A_STLS_VERSION, 0, ByteArray(0))
                val ssl = try {
                    Tls.wrap(key, socket, host, port)
                } catch (e: IOException) {
                    // 페어링하지 않은 키는 adbd 가 TLS 단계에서 거절한다
                    throw NotPairedException()
                }
                input = DataInputStream(ssl.inputStream)
                output = ssl.outputStream
                active = ssl
                val cnxn = try {
                    read()
                } catch (e: IOException) {
                    throw NotPairedException()
                }
                if (cnxn.command != A_CNXN) throw IOException("예상하지 못한 응답입니다.")
                maxData = cnxn.arg1
            }
            A_CNXN -> maxData = first.arg1
            A_AUTH -> throw NotPairedException()
            else -> throw IOException("예상하지 못한 응답입니다.")
        }
    }

    /** 셸 명령을 실행하고 출력 전체를 돌려준다. */
    fun shell(command: String, timeoutMs: Int = 15000): String {
        active.soTimeout = timeoutMs
        val localId = nextLocalId++
        send(A_OPEN, localId, 0, "shell:$command\u0000".toByteArray())
        val out = ByteArrayOutputStream()
        var remoteId = 0
        while (true) {
            val msg = read()
            if (msg.arg1 != localId) continue
            when (msg.command) {
                A_OKAY -> remoteId = msg.arg0
                A_WRTE -> {
                    remoteId = msg.arg0
                    out.write(msg.data)
                    send(A_OKAY, localId, remoteId, ByteArray(0))
                }
                A_CLSE -> {
                    if (remoteId != 0) send(A_CLSE, localId, remoteId, ByteArray(0))
                    return out.toString("UTF-8")
                }
            }
        }
    }

    private fun send(command: Int, arg0: Int, arg1: Int, data: ByteArray) {
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(command)
            putInt(arg0)
            putInt(arg1)
            putInt(data.size)
            putInt(data.fold(0) { sum, b -> sum + (b.toInt() and 0xff) })
            putInt(command.inv())
        }.array()
        output.write(header + data)
        output.flush()
    }

    private fun read(): Message {
        val header = ByteArray(24)
        input.readFully(header)
        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val command = buf.int
        val arg0 = buf.int
        val arg1 = buf.int
        val length = buf.int
        buf.int // checksum (버전 0x01000001 이후 무시)
        val magic = buf.int
        if (magic != command.inv() || length < 0 || length > maxOf(maxData, MAX_DATA)) {
            throw IOException("ADB 메시지 형식이 올바르지 않습니다.")
        }
        val data = ByteArray(length).also { input.readFully(it) }
        return Message(command, arg0, arg1, data)
    }

    override fun close() {
        runCatching { socket.close() }
    }

    companion object {
        private const val A_CNXN = 0x4e584e43
        private const val A_AUTH = 0x48545541
        private const val A_OPEN = 0x4e45504f
        private const val A_OKAY = 0x59414b4f
        private const val A_CLSE = 0x45534c43
        private const val A_WRTE = 0x45545257
        private const val A_STLS = 0x534c5453
        private const val A_VERSION = 0x01000001
        private const val A_STLS_VERSION = 0x01000000
        private const val MAX_DATA = 256 * 1024

        fun connect(context: Context, host: String, port: Int): AdbClient {
            val socket = Socket()
            try {
                socket.connect(InetSocketAddress(host, port), 4000)
                socket.tcpNoDelay = true
                socket.soTimeout = 15000
                return AdbClient(socket).also { it.handshake(AdbKey.get(context), host, port) }
            } catch (e: Exception) {
                runCatching { socket.close() }
                throw e
            }
        }
    }
}
