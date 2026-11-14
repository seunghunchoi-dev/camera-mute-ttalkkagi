package com.gwchoi.cameramute.toggle

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * 휴대폰이 켜질 때(펌웨어 업데이트 후 재부팅 포함), 잠금을 풀 때, 이 앱이 업데이트될 때 실행된다.
 * 업데이트 뒤 삼성 시스템이 셔터음을 언제 되돌리는지 알 수 없어서(부팅 뒤 늦게 되돌릴 수도 있음)
 * 잠금 해제 때도 확인한다. 확인은 설정값 하나를 읽는 것뿐이라 부담이 거의 없다.
 * 셔터음이 되살아나 있으면 다시 무음으로 돌리고 알림으로 알려 준다.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_USER_PRESENT,
            ACTION_QUICKBOOT,
            -> if (Shutter.restoreIfNeeded(context)) notifyRestored(context)
        }
    }

    private fun notifyRestored(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "자동 무음 유지", NotificationManager.IMPORTANCE_LOW),
            )
            Notification.Builder(context, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }
        // 알림을 누르면 '카메라 무음딸깍이' 앱을 연다(엔진에는 화면이 없다)
        val main = context.packageManager.getLaunchIntentForPackage(MAIN_PACKAGE)
        val open = main?.let { PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("카메라 셔터음을 다시 무음으로 바꿨습니다")
            .setContentText("업데이트나 재시작으로 셔터음이 켜져 있었습니다.")
            .setContentIntent(open)
            .setAutoCancel(true)
        // 상단바에 계속 남지 않도록 잠깐 보였다가 저절로 사라지게 한다
        if (Build.VERSION.SDK_INT >= 26) builder.setTimeoutAfter(NOTIFICATION_LIFETIME_MS)
        // 같은 번호로 알리므로 여러 번 고쳐도 알림은 하나만 남는다
        runCatching { nm.notify(1, builder.build()) }
    }

    private companion object {
        const val CHANNEL = "auto_keep"
        const val MAIN_PACKAGE = "com.gwchoi.cameramute"
        const val NOTIFICATION_LIFETIME_MS = 8_000L
        // 일부 기기의 빠른 부팅
        const val ACTION_QUICKBOOT = "android.intent.action.QUICKBOOT_POWERON"
    }
}
