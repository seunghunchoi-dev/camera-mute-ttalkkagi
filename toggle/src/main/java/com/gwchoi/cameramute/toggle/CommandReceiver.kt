package com.gwchoi.cameramute.toggle

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * '카메라 무음딸깍이' 앱이 보내는 명령을 받는다(순서 있는 브로드캐스트, 결과를 돌려준다).
 * - SET: extra "mute"(무음 여부), "auto_keep"(자동 무음 유지) 중 들어온 것을 적용
 * - STATUS: 상태만 돌려준다
 * 결과: resultCode = RESULT_OK/실패, resultData = 오류 문구, resultExtras = value·auto_keep
 * 같은 서명 키의 앱만 보낼 수 있다(매니페스트의 signature 권한).
 */
class CommandReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        var error: String? = null
        if (intent.action == ACTION_SET) {
            if (intent.hasExtra(EXTRA_AUTO_KEEP)) {
                Shutter.setAutoKeep(context, intent.getBooleanExtra(EXTRA_AUTO_KEEP, true))
            }
            if (intent.hasExtra(EXTRA_MUTE)) {
                error = Shutter.set(context, intent.getBooleanExtra(EXTRA_MUTE, true))
            }
        }
        resultCode = if (error == null) Activity.RESULT_OK else Activity.RESULT_CANCELED
        resultData = error
        getResultExtras(true).apply {
            putString(EXTRA_VALUE, Shutter.read(context))
            putBoolean(EXTRA_AUTO_KEEP, Shutter.isAutoKeep(context))
        }
    }

    private companion object {
        const val ACTION_SET = "com.gwchoi.cameramute.engine.SET"
        const val EXTRA_MUTE = "mute"
        const val EXTRA_AUTO_KEEP = "auto_keep"
        const val EXTRA_VALUE = "value"
    }
}
