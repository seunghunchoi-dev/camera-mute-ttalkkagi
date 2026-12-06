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
    val legacyEngineInstalled: Boolean = false,
    val valueBeforeEngineRemoval: String? = null,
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
        _ui.update {
            it.copy(
                paired = CameraMute.isPaired(context),
                legacyEngineInstalled = CameraMute.hasLegacyEngine(context),
                valueBeforeEngineRemoval = CameraMute.valueBeforeEngineRemoval(context),
                // 읽기에 성공했으면 값이 없어도(null = 설정 없음) 아는 상태다
                value = if (direct.isSuccess) direct.getOrNull() else it.value,
                valueKnown = it.valueKnown || direct.isSuccess,
            )
        }
    }

    fun readValue() = run("현재 상태를 읽는 중…") {
        val value = CameraMute.readValue(context)
        _ui.update { it.copy(value = value, valueKnown = true) }
        "현재 셔터음 설정: ${CameraMute.describe(value)}"
    }

    fun mute() = setMute(true)

    fun unmute() = setMute(false)

    fun reapplyPreviousValue() {
        val value = _ui.value.valueBeforeEngineRemoval ?: return
        setMute(value == CameraMute.MUTE_VALUE)
    }

    private fun setMute(mute: Boolean) = run(if (mute) "무음으로 바꾸는 중…" else "셔터음을 되돌리는 중…") {
        val value = CameraMute.setValue(context, if (mute) CameraMute.MUTE_VALUE else CameraMute.UNMUTE_VALUE)
        _ui.update {
            it.copy(value = value, valueKnown = true, valueBeforeEngineRemoval = CameraMute.valueBeforeEngineRemoval(context))
        }
        if (mute) "무음으로 바꿨습니다. 카메라 앱을 껐다 켜면 적용됩니다." else "셔터음을 원래대로 되돌렸습니다."
    }

    fun turnOffWirelessDebugging() = run("무선 디버깅을 끄는 중…") {
        CameraMute.turnOffWirelessDebugging(context)
        "무선 디버깅을 껐습니다. 다음에 다시 쓸 때는 무선 디버깅만 켜면 됩니다(페어링은 유지)."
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
        show("페어링이 끝났습니다. 이제 [무음 적용]을 누르세요.")
    }

    fun show(message: String, error: Boolean = false) {
        _ui.update { it.copy(message = message, error = error) }
    }

    /**
     * 작업을 백그라운드에서 실행한다. 진행 중에는 다른 작업을 받지 않는다.
     * '처리 중' 창은 0.4초 넘게 걸릴 때만 보인다.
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
            "이 앱이 페어링되지 않았습니다. [처음 연결하기]에서 다시 페어링해 주세요."
        is CameraMute.WirelessDebuggingOffException ->
            "무선 디버깅에 연결하지 못했습니다. Wi-Fi에 연결한 뒤 개발자 옵션에서 [무선 디버깅]을 켜주세요."
        else -> e.message ?: e.javaClass.simpleName
    }
}
