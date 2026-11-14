package com.gwchoi.cameramute

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.gwchoi.cameramute.adb.AdbDiscovery
import com.gwchoi.cameramute.adb.AdbPairing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.thread

/**
 * 무선 디버깅 페어링 도우미.
 *
 * 설정 앱의 '페어링 코드' 창은 다른 앱으로 넘어가면 닫혀 버린다. 그래서 설정 화면을 띄운 채
 * 알림의 [페어링 코드 입력] 칸에 6자리 코드를 넣을 수 있도록 포그라운드 서비스로 동작한다.
 */
class PairingService : Service() {

    sealed interface State {
        data object Idle : State
        data object Searching : State
        data class Ready(val port: Int) : State
        data object Pairing : State
        data object Success : State
        data class Failed(val message: String) : State
    }

    private val main = Handler(Looper.getMainLooper())
    private var discovery: AdbDiscovery? = null
    private var pairingPort = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopPairing()
            ACTION_REPLY -> {
                val code = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_CODE)?.toString()
                if (code.isNullOrBlank()) showReady() else pair(code)
            }
            else -> startPairing()
        }
        return START_NOT_STICKY
    }

    private fun startPairing() {
        createChannel()
        _state.value = State.Searching
        pairingPort = 0
        startInForeground(
            baseNotification()
                .setContentTitle("페어링 코드 창을 찾는 중")
                .setContentText("무선 디버깅 → [페어링 코드로 기기 페어링]을 누르세요.")
                .addAction(0, "취소", stopIntent())
                .build(),
        )
        discovery?.stop()
        discovery = AdbDiscovery(this, AdbDiscovery.PAIRING) { port ->
            pairingPort = port
            if (_state.value is State.Searching || _state.value is State.Failed) {
                _state.value = State.Ready(port)
                showReady()
            }
        }.also { it.start() }
        // shortService 는 3분 제한이 있으므로 그 전에 스스로 정리한다
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ fail("시간이 지나 페어링을 멈췄습니다. 다시 시작하세요.") }, 170_000)
    }

    private fun showReady(error: String? = null) {
        val input = RemoteInput.Builder(KEY_CODE).setLabel("6자리 페어링 코드").build()
        val reply = PendingIntent.getService(
            this, 1,
            Intent(this, PairingService::class.java).setAction(ACTION_REPLY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        val action = NotificationCompat.Action.Builder(0, "페어링 코드 입력", reply)
            .addRemoteInput(input)
            .build()
        notify(
            baseNotification()
                .setContentTitle(error ?: "페어링 코드 창을 찾았습니다")
                .setContentText(READY_TEXT)
                .setStyle(NotificationCompat.BigTextStyle().bigText(READY_TEXT))
                .addAction(action)
                .addAction(0, "취소", stopIntent())
                .build(),
        )
    }

    private fun pair(code: String) {
        val port = pairingPort
        if (port <= 0) {
            notify(
                baseNotification()
                    .setContentTitle("페어링 코드 창이 아직 안 보입니다")
                    .setContentText("[페어링 코드로 기기 페어링]을 눌러 코드 창을 연 채로 기다려 주세요.")
                    .addAction(0, "취소", stopIntent())
                    .build(),
            )
            return
        }
        _state.value = State.Pairing
        notify(baseNotification().setContentTitle("페어링 중…").setProgress(0, 0, true).build())
        thread(name = "adb-pair") {
            val result = runCatching { AdbPairing.pair(this, "127.0.0.1", port, code) }
            main.post {
                result.onSuccess { succeed() }.onFailure { e ->
                    val message = if (e is AdbPairing.WrongCodeException) "코드가 맞지 않습니다. 다시 입력하세요."
                    else "페어링 실패: ${e.message ?: e.javaClass.simpleName}"
                    _state.value = State.Failed(message)
                    showReady(message)
                }
            }
        }
    }

    private fun succeed() {
        CameraMute.setPaired(this, true)
        _state.value = State.Success
        discovery?.stop()
        discovery = null
        main.removeCallbacksAndMessages(null)
        val open = PendingIntent.getActivity(
            this, 2,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        stopForeground(STOP_FOREGROUND_DETACH)
        notify(
            baseNotification()
                .setContentTitle("페어링 완료")
                .setContentText("눌러서 앱으로 돌아가 [딸깍이 엔진 설치]를 누르세요.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .setOngoing(false)
                .build(),
        )
        stopSelf()
    }

    private fun fail(message: String) {
        _state.value = State.Failed(message)
        discovery?.stop()
        discovery = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopPairing() {
        discovery?.stop()
        discovery = null
        main.removeCallbacksAndMessages(null)
        if (_state.value !is State.Success) _state.value = State.Idle
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        discovery?.stop()
        main.removeCallbacksAndMessages(null)
        if (_state.value is State.Searching || _state.value is State.Ready || _state.value is State.Pairing) {
            _state.value = State.Idle
        }
        super.onDestroy()
    }

    override fun onTimeout(startId: Int) {
        fail("시간이 지나 페어링을 멈췄습니다. 다시 시작하세요.")
    }

    // ------------------------------------------------------------------ 알림

    private fun baseNotification() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)

    private fun stopIntent() = PendingIntent.getService(
        this, 3,
        Intent(this, PairingService::class.java).setAction(ACTION_STOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun notify(notification: Notification) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    private fun createChannel() {
        val channel = NotificationChannel(CHANNEL, "무선 디버깅 페어링", NotificationManager.IMPORTANCE_HIGH)
        channel.description = "페어링 코드를 알림에서 입력할 때 사용합니다."
        channel.setSound(null, null)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL = "pairing"
        private const val NOTIFICATION_ID = 1
        private const val KEY_CODE = "code"
        private const val READY_TEXT =
            "이 알림을 펼쳐 [페어링 코드 입력]을 누르고, 화면의 6자리 숫자를 넣은 뒤 [전송]을 누르세요."
        private const val ACTION_REPLY = "com.gwchoi.cameramute.PAIR_REPLY"
        private const val ACTION_STOP = "com.gwchoi.cameramute.PAIR_STOP"

        private val _state = MutableStateFlow<State>(State.Idle)
        val state: StateFlow<State> = _state

        fun start(context: Context) {
            context.startForegroundService(Intent(context, PairingService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, PairingService::class.java).setAction(ACTION_STOP))
        }

        /** 앱 화면에서 직접 포트·코드를 넣는 경우(화면 분할 등). */
        fun pairManually(context: Context, port: Int, code: String, onDone: (Throwable?) -> Unit) {
            val main = Handler(Looper.getMainLooper())
            thread(name = "adb-pair-manual") {
                val result = runCatching { AdbPairing.pair(context, "127.0.0.1", port, code) }
                if (result.isSuccess) CameraMute.setPaired(context, true)
                main.post { onDone(result.exceptionOrNull()) }
            }
        }
    }
}
