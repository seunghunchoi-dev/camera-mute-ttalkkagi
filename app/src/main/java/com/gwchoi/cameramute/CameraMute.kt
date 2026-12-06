package com.gwchoi.cameramute

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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

    const val LEGACY_ENGINE_PACKAGE = "com.gwchoi.cameramute.toggle"

    private const val HOST = "127.0.0.1"
    private const val PREFS = "camera_mute"
    private const val PREF_PORT = "connect_port"
    private const val PREF_PAIRED = "paired"
    private const val PREF_ENGINE_REMOVAL_PROMPT_SHOWN = "engine_removal_prompt_shown"
    private const val PREF_BEFORE_ENGINE_REMOVAL = "before_engine_removal"

    class WirelessDebuggingOffException : IOException("무선 디버깅이 꺼져 있거나 Wi-Fi에 연결되어 있지 않습니다.")

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasLegacyEngine(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(LEGACY_ENGINE_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun shouldShowLegacyEngineRemovalPrompt(context: Context): Boolean {
        val prefs = prefs(context)
        if (prefs.getBoolean(PREF_ENGINE_REMOVAL_PROMPT_SHOWN, false)) return false
        prefs.edit().putBoolean(PREF_ENGINE_REMOVAL_PROMPT_SHOWN, true).apply()
        return true
    }

    fun rememberValueBeforeEngineRemoval(context: Context) {
        val value = readDirect(context).getOrNull()
        val edit = prefs(context).edit()
        if (value == MUTE_VALUE || value == UNMUTE_VALUE) {
            edit.putString(PREF_BEFORE_ENGINE_REMOVAL, value)
        } else {
            edit.remove(PREF_BEFORE_ENGINE_REMOVAL)
        }
        edit.apply()
    }

    fun valueBeforeEngineRemoval(context: Context): String? =
        prefs(context).getString(PREF_BEFORE_ENGINE_REMOVAL, null)

    fun isPaired(context: Context) = prefs(context).getBoolean(PREF_PAIRED, false)

    fun setPaired(context: Context, paired: Boolean) {
        prefs(context).edit().putBoolean(PREF_PAIRED, paired).apply()
    }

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

    @Synchronized
    fun setValue(context: Context, value: String): String = changeValue(context) { value }

    @Synchronized
    fun toggleValue(context: Context): String = changeValue(context) { adb ->
        if (readValue(adb) == MUTE_VALUE) UNMUTE_VALUE else MUTE_VALUE
    }

    private fun changeValue(context: Context, desiredValue: (AdbClient) -> String): String {
        val applied = withAdb(context) { adb ->
            val value = desiredValue(adb)
            adb.shell("settings put system $SHUTTER_KEY $value")
            val current = readValue(adb)
            if (current != value) throw IOException("값이 반영되지 않았습니다(현재 값: ${describe(current)}).")
            value
        }
        if (!hasLegacyEngine(context)) {
            prefs(context).edit().remove(PREF_BEFORE_ENGINE_REMOVAL).apply()
        }
        return applied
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
