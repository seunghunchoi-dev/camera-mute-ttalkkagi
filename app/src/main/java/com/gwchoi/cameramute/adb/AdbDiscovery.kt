package com.gwchoi.cameramute.adb

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.Executors

/**
 * 무선 디버깅이 mDNS 로 알리는 포트를 찾는다.
 * - 페어링: _adb-tls-pairing._tcp (페어링 코드 창이 열려 있는 동안만)
 * - 연결:   _adb-tls-connect._tcp (무선 디버깅이 켜져 있는 동안)
 * 같은 Wi-Fi 의 다른 기기 광고도 보이므로 이 휴대폰 자신의 주소인 것만 고른다.
 */
class AdbDiscovery(
    context: Context,
    private val serviceType: String,
    private val onPort: (Int) -> Unit,
) {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val resolver = Executors.newSingleThreadExecutor()
    private var listener: NsdManager.DiscoveryListener? = null
    @Volatile private var stopped = false

    fun start() {
        val l = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(info: NsdServiceInfo) {
                if (!stopped) resolver.execute { resolve(info) }
            }
            override fun onServiceLost(info: NsdServiceInfo) {}
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        listener = l
        nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, l)
    }

    fun stop() {
        stopped = true
        listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        listener = null
        resolver.shutdownNow()
    }

    /** resolveService 는 한 번에 하나만 가능해서 전용 스레드에서 차례로 기다린다. */
    @Suppress("DEPRECATION")
    private fun resolve(info: NsdServiceInfo) {
        val lock = Object()
        var done = false
        nsd.resolveService(info, object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                synchronized(lock) { done = true; lock.notifyAll() }
            }
            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                val host = serviceInfo.host
                if (!stopped && host != null && isLocal(host) && serviceInfo.port > 0) {
                    main.post { if (!stopped) onPort(serviceInfo.port) }
                }
                synchronized(lock) { done = true; lock.notifyAll() }
            }
        })
        synchronized(lock) {
            val until = System.currentTimeMillis() + 5000
            while (!done) {
                val left = until - System.currentTimeMillis()
                if (left <= 0) break
                lock.wait(left)
            }
        }
    }

    private fun isLocal(address: InetAddress): Boolean {
        if (address.isLoopbackAddress) return true
        return runCatching {
            NetworkInterface.getNetworkInterfaces().toList().any { nic ->
                nic.inetAddresses.toList().any { it == address || (it is Inet4Address && it.hostAddress == address.hostAddress) }
            }
        }.getOrDefault(false)
    }

    companion object {
        const val PAIRING = "_adb-tls-pairing._tcp"
        const val CONNECT = "_adb-tls-connect._tcp"
    }
}
