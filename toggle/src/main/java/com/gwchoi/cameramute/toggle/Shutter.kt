package com.gwchoi.cameramute.toggle

import android.content.Context
import android.provider.Settings

/**
 * 셔터음 강제 설정 읽기·쓰기.
 * 이 앱은 targetSdk 22 라서 안드로이드가 숨은 시스템 설정 쓰기를 허용한다(디버깅 불필요).
 */
object Shutter {
    private const val KEY = "csc_pref_camera_forced_shuttersound_key"
    private const val MUTE = "0"
    private const val SOUND = "1"

    private const val PREFS = "switch"
    private const val PREF_AUTO = "auto_keep"
    private const val PREF_WANT_MUTE = "want_mute"

    fun isMuted(context: Context): Boolean = read(context) == MUTE

    fun read(context: Context): String? = try {
        Settings.System.getString(context.contentResolver, KEY)
    } catch (e: Exception) {
        null
    }

    /**
     * 사용자가 버튼·타일로 바꿀 때 쓴다. 고른 상태를 기억해 두었다가 자동 유지에 쓴다.
     * 성공하면 null, 실패하면 사용자에게 보여줄 이유를 돌려준다.
     */
    fun set(context: Context, mute: Boolean): String? {
        val error = write(context, mute)
        if (error == null) prefs(context).edit().putBoolean(PREF_WANT_MUTE, mute).apply()
        return error
    }

    private fun write(context: Context, mute: Boolean): String? {
        val value = if (mute) MUTE else SOUND
        return try {
            Settings.System.putString(context.contentResolver, KEY, value)
            if (read(context) == value) null
            else "설정이 반영되지 않았습니다. 이 기기에서는 원터치 방식이 막혀 있을 수 있습니다."
        } catch (e: SecurityException) {
            "이 기기에서는 원터치 방식이 막혀 있습니다. '카메라 무음딸깍이' 앱의 무선 디버깅 방식을 써주세요."
        } catch (e: Exception) {
            e.message ?: e.javaClass.simpleName
        }
    }

    // ------------------------------------------------------------ 자동 무음 유지

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isAutoKeep(context: Context) = prefs(context).getBoolean(PREF_AUTO, true)

    fun setAutoKeep(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean(PREF_AUTO, on).apply()
    }

    /**
     * 사용자가 마지막으로 무음을 골랐는데 지금 셔터음이 켜져 있으면 다시 무음으로 돌린다.
     * (펌웨어 업데이트·초기화 뒤 값이 되돌아가는 경우) 실제로 바꿨으면 true.
     */
    fun restoreIfNeeded(context: Context): Boolean {
        if (!isAutoKeep(context)) return false
        val p = prefs(context)
        // 이 앱으로 한 번도 바꾼 적이 없으면, 이미 무음인 상태에서 설치한 경우만 무음을 원하는 것으로 본다
        val wantMute = if (p.contains(PREF_WANT_MUTE)) p.getBoolean(PREF_WANT_MUTE, false) else isMuted(context)
        if (!p.contains(PREF_WANT_MUTE)) p.edit().putBoolean(PREF_WANT_MUTE, wantMute).apply()
        if (!wantMute || isMuted(context)) return false
        return write(context, true) == null
    }
}
