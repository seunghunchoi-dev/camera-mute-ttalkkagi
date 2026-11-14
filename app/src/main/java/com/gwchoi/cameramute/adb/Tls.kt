package com.gwchoi.cameramute.adb

import org.conscrypt.Conscrypt
import java.net.Socket
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLSocket
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

/** adbd 와 TLS 1.3 으로 통신하기 위한 도우미. 앱에 함께 넣은 Conscrypt 를 쓴다. */
internal object Tls {
    private val provider by lazy { Conscrypt.newProvider() }

    private fun context(key: AdbKey): SSLContext = SSLContext.getInstance("TLSv1.3", provider).apply {
        init(arrayOf(KeyManager(key)), arrayOf(TrustAll), null)
    }

    /** 이미 연결된 소켓 위에 TLS 를 얹고 핸드셰이크까지 마친다. */
    fun wrap(key: AdbKey, socket: Socket, host: String, port: Int): SSLSocket {
        val ssl = context(key).socketFactory.createSocket(socket, host, port, true) as SSLSocket
        ssl.useClientMode = true
        ssl.startHandshake()
        return ssl
    }

    fun exportKeyingMaterial(socket: SSLSocket, label: String, length: Int): ByteArray =
        Conscrypt.exportKeyingMaterial(socket, label, null, length)
            ?: throw IllegalStateException("TLS 키 자료를 얻지 못했습니다.")

    private class KeyManager(private val key: AdbKey) : X509ExtendedKeyManager() {
        private val alias = "adbkey"
        override fun chooseClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = alias
        override fun chooseEngineClientAlias(keyType: Array<out String>?, issuers: Array<out Principal>?, engine: SSLEngine?) = alias
        override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?) = arrayOf(alias)
        override fun getCertificateChain(alias: String?): Array<X509Certificate> = arrayOf(key.certificate)
        override fun getPrivateKey(alias: String?): PrivateKey = key.privateKey
        override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null
        override fun chooseServerAlias(keyType: String?, issuers: Array<out Principal>?, socket: Socket?): String? = null
    }

    // adbd 는 자체 서명 인증서를 쓴다. 상대 확인은 페어링(SPAKE2)과 adbd 쪽 키 검사로 이뤄진다.
    private object TrustAll : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
}
