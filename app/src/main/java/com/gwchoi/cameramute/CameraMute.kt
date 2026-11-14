package com.gwchoi.cameramute

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import com.gwchoi.cameramute.adb.AdbClient
import com.gwchoi.cameramute.adb.AdbDiscovery
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 셔터음 설정을 읽고 바꾸는 기능 모음 (UI 와 무관).
 * 핵심 명령은 PC 툴과 같다: settings put system csc_pref_camera_forced_shuttersound_key 0|1
 */
object CameraMute {
    const val SHUTTER_KEY = "csc_pref_camera_forced_shuttersound_key"
    const val MUTE_VALUE = "0"
    const val UNMUTE_VALUE = "1"

    private const val HOST = "127.0.0.1"
    private const val PREFS = "camera_mute"
    private const val PREF_PORT = "connect_port"
    private const val PREF_PAIRED = "paired"

    class WirelessDebuggingOffException : IOException("무선 디버깅이 꺼져 있거나 Wi-Fi에 연결되어 있지 않습니다.")

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isPaired(context: Context) = prefs(context).getBoolean(PREF_PAIRED, false)

    fun setPaired(context: Context, paired: Boolean) {
        prefs(context).edit().putBoolean(PREF_PAIRED, paired).apply()
    }

    /** ADB 없이 읽어 본다. 막혀 있거나 설정이 없으면 null. */
    fun readValueDirect(context: Context): String? = readDirect(context).getOrNull()

    /** 읽기 자체가 막힌 것(실패)과 설정이 없는 것(성공, null)을 구분해서 돌려준다. */
    fun readDirect(context: Context): Result<String?> = runCatching {
        Settings.System.getString(context.contentResolver, SHUTTER_KEY)
    }

    fun describe(value: String?): String = when (value) {
        null, "", "null" -> "설정 없음(기본값)"
        MUTE_VALUE -> "무음"
        UNMUTE_VALUE -> "셔터음 켜짐"
        else -> "알 수 없음($value)"
    }

    // ------------------------------------------------------------------ ADB 작업

    fun readValue(context: Context): String? = withAdb(context) { readValue(it) }

    fun setValue(context: Context, value: String): String? = withAdb(context) { adb ->
        adb.shell("settings put system $SHUTTER_KEY $value")
        val applied = readValue(adb)
        if (applied != value) throw IOException("값이 반영되지 않았습니다(현재 값: ${describe(applied)}).")
        applied
    }

    /** 작업을 마친 뒤 무선 디버깅을 끈다. 끄는 순간 연결이 끊기므로 응답은 기다리지 않는다. */
    fun turnOffWirelessDebugging(context: Context) {
        withAdb(context) { adb ->
            runCatching { adb.shell("settings put global adb_wifi_enabled 0") }
        }
    }

    private fun readValue(adb: AdbClient): String? {
        val out = adb.shell("settings get system $SHUTTER_KEY").trim()
        return if (out.isEmpty() || out == "null") null else out
    }

    private fun <T> withAdb(context: Context, block: (AdbClient) -> T): T {
        val cached = prefs(context).getInt(PREF_PORT, 0)
        if (cached > 0) {
            val client = runCatching { AdbClient.connect(context, HOST, cached) }
                .onFailure { if (it is AdbClient.NotPairedException) { setPaired(context, false); throw it } }
                .getOrNull()
            if (client != null) return client.use(block)
        }
        val ports = findPorts(context, AdbDiscovery.CONNECT, 8000)
        if (ports.isEmpty()) throw WirelessDebuggingOffException()
        var last: Exception? = null
        for (port in ports) {
            try {
                val client = AdbClient.connect(context, HOST, port)
                prefs(context).edit().putInt(PREF_PORT, port).apply()
                setPaired(context, true)
                return client.use(block)
            } catch (e: AdbClient.NotPairedException) {
                setPaired(context, false)
                throw e
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: WirelessDebuggingOffException()
    }

    /** mDNS 로 포트를 찾는다. 처음 찾은 뒤 잠깐 더 기다려 함께 모은다. */
    private fun findPorts(context: Context, type: String, timeoutMs: Long): List<Int> {
        val found = LinkedHashSet<Int>()
        val first = CountDownLatch(1)
        val discovery = AdbDiscovery(context, type) { port ->
            synchronized(found) { found += port }
            first.countDown()
        }
        discovery.start()
        try {
            if (first.await(timeoutMs, TimeUnit.MILLISECONDS)) Thread.sleep(500)
        } finally {
            discovery.stop()
        }
        return synchronized(found) { found.toList() }
    }

    // ------------------------------------------------------------- 딸깍이 엔진

    /**
     * 함께 넣어 둔 '딸깍이 엔진' APK(targetSdk 22, 화면 없음)를 무선 디버깅 셸로 설치한다.
     * 안드로이드 14부터는 이런 앱을 일반 방법으로 설치할 수 없어 셸의 우회 옵션이 필요하다.
     * 설치 중 Play 프로텍트 경고가 뜨면 사용자가 [무시하고 설치하기]를 눌러야 하므로 넉넉히 기다린다.
     */
    fun installEngine(context: Context) {
        val dir = context.getExternalFilesDir(null) ?: throw IOException("임시 폴더를 만들 수 없습니다.")
        val apk = File(dir, "engine.apk")
        context.assets.open("toggle.apk").use { input -> apk.outputStream().use { input.copyTo(it) } }
        try {
            val bypass = if (android.os.Build.VERSION.SDK_INT >= 34) "--bypass-low-target-sdk-block " else ""
            // 시스템은 앱 외부 폴더(fuse)를 직접 못 읽으므로 셸 임시 폴더로 옮겨서 설치한다
            val tmp = "/data/local/tmp/gcm-engine.apk"
            // pm install 은 기본으로 모든 사용자 공간(듀얼 앱·보안 폴더 등)에 설치한다. 지금 사용자에게만 설치한다.
            val user = android.os.Process.myUid() / 100_000
            val out = withAdb(context) { adb ->
                adb.shell(
                    "cp '${apk.absolutePath}' $tmp && pm install -r --user $user $bypass$tmp; rm -f $tmp",
                    timeoutMs = 180_000,
                )
            }.trim()
            if (!out.contains("Success")) {
                val reason = when {
                    out.contains("VERIFICATION", ignoreCase = true) || out.contains("rejected", ignoreCase = true) ->
                        "Play 프로텍트가 설치를 막았습니다. 다시 시도해 경고 창에서 [세부정보 더보기 → 무시하고 설치하기]를 누르세요."
                    out.contains("DEPRECATED_SDK", ignoreCase = true) ->
                        "이 휴대폰은 딸깍이 엔진의 설치를 허용하지 않습니다."
                    else -> "설치하지 못했습니다: ${out.lineSequence().lastOrNull { it.isNotBlank() } ?: "응답 없음"}"
                }
                throw IOException(reason)
            }
        } finally {
            apk.delete()
        }
    }

    // ------------------------------------------------------------- 빅스비 루틴

    private const val ROUTINES_PACKAGE = "com.samsung.android.app.routines"
    private const val ROUTINE_ACTIVITY = "$ROUTINES_PACKAGE.ui.share.RoutineFileHandleActivity"
    private const val ROUTINE_MIME = "application/vnd.samsung.routines"

    /**
     * "카메라 실행 중 소리 모드 무음" 루틴 파일을 '모드 및 루틴' 앱의 가져오기 화면으로 연다.
     * 저장은 사용자가 화면에서 [저장]을 눌러야 끝난다.
     */
    fun openRoutineImport(context: Context) {
        val dir = File(context.cacheDir, "routine").apply { mkdirs() }
        val file = File(dir, "CameraMuteTtalkkagi.rtn")
        context.resources.openRawResource(R.raw.camera_mute).use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, ROUTINE_MIME)
            .setClassName(ROUTINES_PACKAGE, ROUTINE_ACTIVITY)
            .addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK,
            )
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            throw IOException("'모드 및 루틴' 앱이 없는 기기입니다.")
        } catch (e: SecurityException) {
            throw IOException("'모드 및 루틴' 앱을 열 수 없습니다.")
        }
    }
}
