package com.gwchoi.cameramute

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gwchoi.cameramute.adb.AdbClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val paired: Boolean = false,
    val engineInstalled: Boolean = false,
    val engineOutdated: Boolean = false,
    val autoKeep: Boolean = true,
    val value: String? = null,
    val valueKnown: Boolean = false,
    val busy: String? = null,
    val showBusy: Boolean = false,
    val message: String? = null,
    val error: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val context get() = getApplication<Application>()

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui

    init {
        refreshLocal()
    }

    /** 무선 디버깅 없이 알 수 있는 것만 갱신한다 (앱으로 돌아올 때마다). */
    fun refreshLocal() {
        val direct = CameraMute.readDirect(context)
        val installed = Engine.isInstalled(context)
        _ui.update {
            it.copy(
                paired = CameraMute.isPaired(context),
                engineInstalled = installed,
                engineOutdated = installed && Engine.isOutdated(context),
                // 읽기에 성공했으면 값이 없어도(null = 설정 없음) 아는 상태다
                value = if (direct.isSuccess) direct.getOrNull() else it.value,
                valueKnown = it.valueKnown || direct.isSuccess,
            )
        }
        if (installed) {
            viewModelScope.launch {
                val status = runCatching { withContext(Dispatchers.IO) { Engine.status(context) } }.getOrNull()
                if (status != null) _ui.update { it.copy(autoKeep = status.autoKeep, value = status.value, valueKnown = true) }
            }
        }
    }

    fun readValue() = run("현재 상태를 읽는 중…") {
        val value = if (_ui.value.engineInstalled) Engine.status(context).value else CameraMute.readValue(context)
        _ui.update { it.copy(value = value, valueKnown = true) }
        "현재 셔터음 설정: ${CameraMute.describe(value)}"
    }

    fun mute() = setMute(true)

    fun unmute() = setMute(false)

    /** 엔진이 있으면 엔진으로(디버깅 불필요), 없으면 무선 디버깅으로 바꾼다. */
    private fun setMute(mute: Boolean) = run(if (mute) "무음으로 바꾸는 중…" else "셔터음을 되돌리는 중…") {
        val value = if (_ui.value.engineInstalled) {
            Engine.setMute(context, mute).value
        } else {
            CameraMute.setValue(context, if (mute) CameraMute.MUTE_VALUE else CameraMute.UNMUTE_VALUE)
        }
        _ui.update { it.copy(value = value, valueKnown = true) }
        if (mute) "무음으로 바꿨습니다. 카메라 앱을 껐다 켜면 적용됩니다." else "셔터음을 원래대로 되돌렸습니다."
    }

    fun setAutoKeep(on: Boolean) {
        _ui.update { it.copy(autoKeep = on) }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { Engine.setAutoKeep(context, on) } }
                .onFailure { e -> show(explain(e), error = true) }
        }
    }

    fun turnOffWirelessDebugging() = run("무선 디버깅을 끄는 중…") {
        CameraMute.turnOffWirelessDebugging(context)
        "무선 디버깅을 껐습니다. 다음에 다시 쓸 때는 무선 디버깅만 켜면 됩니다(페어링은 유지)."
    }

    fun installEngine() = run("딸깍이 엔진을 설치하는 중…\nPlay 프로텍트 경고가 뜨면 [세부정보 더보기 → 무시하고 설치하기]") {
        CameraMute.installEngine(context)
        _ui.update { it.copy(engineInstalled = true, engineOutdated = false) }
        // 엔진을 한 번 불러 둔다. 처음에는 안드로이드가 '권한 검토' 화면을 띄우므로 지금 흐름 안에서 끝내게 한다.
        runCatching { Engine.status(context) }
        "딸깍이 엔진을 설치했습니다. '권한 검토' 화면이 뜨면 [계속]을 누르세요(처음 한 번). " +
            "이제 무선 디버깅 없이 [무음 적용] 버튼이나 빠른 설정의 [무음딸깍이] 버튼으로 바꿀 수 있고, 무선 디버깅은 꺼도 됩니다."
    }

    fun addRoutine() {
        try {
            CameraMute.openRoutineImport(context)
            show("휴대폰 화면의 루틴 가져오기 창에서 [저장]을 누르면 끝납니다.")
        } catch (e: Exception) {
            show(e.message ?: "루틴을 열지 못했습니다.", error = true)
        }
    }

    fun onPaired() {
        _ui.update { it.copy(paired = true) }
        show("페어링이 끝났습니다. 이제 [딸깍이 엔진 설치]를 누르세요.")
    }

    fun show(message: String, error: Boolean = false) {
        _ui.update { it.copy(message = message, error = error) }
    }

    /**
     * 작업을 백그라운드에서 실행한다. 진행 중에는 다른 작업을 받지 않는다.
     * '처리 중' 창은 0.4초 넘게 걸릴 때만 보인다(엔진은 즉시 끝나 창이 깜빡이지 않도록).
     * 이전 안내 문구는 결과가 나올 때까지 그대로 둔다(지웠다 다시 그리면 화면이 들썩인다).
     */
    private fun run(busy: String, block: suspend () -> String) {
        if (_ui.value.busy != null) return
        _ui.update { it.copy(busy = busy, showBusy = false) }
        viewModelScope.launch {
            val reveal = launch {
                delay(400)
                _ui.update { if (it.busy != null) it.copy(showBusy = true) else it }
            }
            val result = runCatching { withContext(Dispatchers.IO) { block() } }
            reveal.cancel()
            _ui.update { state ->
                result.fold(
                    onSuccess = { state.copy(busy = null, showBusy = false, message = it, error = false, paired = CameraMute.isPaired(context)) },
                    onFailure = { e -> state.copy(busy = null, showBusy = false, message = explain(e), error = true, paired = CameraMute.isPaired(context)) },
                )
            }
        }
    }

    private fun explain(e: Throwable): String = when (e) {
        is AdbClient.NotPairedException ->
            "이 앱이 페어링되지 않았습니다. 아래 '처음 한 번 준비'의 페어링을 먼저 해주세요."
        is CameraMute.WirelessDebuggingOffException ->
            "무선 디버깅에 연결하지 못했습니다. Wi-Fi에 연결한 뒤 개발자 옵션에서 [무선 디버깅]을 켜주세요."
        else -> e.message ?: e.javaClass.simpleName
    }
}
