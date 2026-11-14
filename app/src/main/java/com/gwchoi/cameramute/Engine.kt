package com.gwchoi.cameramute

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 화면 없는 '딸깍이 엔진'(targetSdk 22, 패키지 com.gwchoi.cameramute.toggle)에 명령을 보낸다.
 * 엔진이 설치돼 있으면 무선 디버깅 없이 셔터음을 바꿀 수 있다.
 * 엔진에는 자기 화면이 없어서 '이전 버전용 앱' 경고가 뜨지 않는다.
 */
object Engine {
    const val PACKAGE = "com.gwchoi.cameramute.toggle"
    private const val RECEIVER = "$PACKAGE.CommandReceiver"
    private const val ACTION_SET = "com.gwchoi.cameramute.engine.SET"
    private const val ACTION_STATUS = "com.gwchoi.cameramute.engine.STATUS"

    data class Status(val value: String?, val autoKeep: Boolean)

    private val thread by lazy { HandlerThread("engine").apply { start() } }

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    } catch (e: Exception) {
        false
    }

    /** 설치된 엔진이 이 앱에 들어 있는 것보다 오래된 버전인지. */
    @Suppress("DEPRECATION")
    fun isOutdated(context: Context): Boolean = try {
        val installed = context.packageManager.getPackageInfo(PACKAGE, 0).longVersionCode
        val apk = java.io.File(context.cacheDir, "engine-check.apk")
        context.assets.open("toggle.apk").use { input -> apk.outputStream().use { input.copyTo(it) } }
        val bundled = context.packageManager.getPackageArchiveInfo(apk.absolutePath, 0)?.longVersionCode ?: 0
        apk.delete()
        bundled > installed
    } catch (e: Exception) {
        false
    }

    // 아래 함수들은 결과를 기다리므로 메인 스레드에서 부르지 않는다.

    fun setMute(context: Context, mute: Boolean): Status = call(context, ACTION_SET) { putExtra("mute", mute) }

    fun setAutoKeep(context: Context, on: Boolean): Status = call(context, ACTION_SET) { putExtra("auto_keep", on) }

    fun status(context: Context): Status = call(context, ACTION_STATUS) {}

    private fun call(context: Context, action: String, extras: Intent.() -> Unit): Status {
        val done = CountDownLatch(1)
        var result: Status? = null
        var error: String? = null
        val intent = Intent(action)
            .setClassName(PACKAGE, RECEIVER)
            .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES or Intent.FLAG_RECEIVER_FOREGROUND)
            .apply(extras)
        val collector = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val extrasOut = getResultExtras(false)
                if (resultCode == Activity.RESULT_OK) {
                    result = Status(extrasOut?.getString("value"), extrasOut?.getBoolean("auto_keep", true) ?: true)
                } else {
                    error = resultData ?: "엔진이 응답하지 않습니다. '권한 검토' 화면이 떴다면 [계속]을 누른 뒤 다시 시도하세요."
                }
                done.countDown()
            }
        }
        // 엔진이 받지 못하면 초기 결과(RESULT_CANCELED)가 그대로 돌아온다
        // 받는 쪽(엔진 CommandReceiver)이 보내는 앱에게 CONTROL 권한을 요구한다
        context.sendOrderedBroadcast(intent, null, collector, Handler(thread.looper), Activity.RESULT_CANCELED, null, null)
        if (!done.await(10, TimeUnit.SECONDS)) {
            throw IOException("엔진이 응답하지 않습니다. '권한 검토' 화면이 떴다면 [계속]을 누른 뒤 다시 시도하세요.")
        }
        return result ?: throw IOException(error)
    }
}
