package com.gwchoi.cameramute

import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlin.concurrent.thread

/**
 * 빠른 설정 패널의 [무음딸깍이] 타일. 누를 때마다 무음 ↔ 셔터음을 바꾼다.
 * 앱에서 페어링을 마치고 무선 디버깅을 켠 상태에서 동작한다.
 */
class MuteTileService : TileService() {
    private val main = Handler(Looper.getMainLooper())
    private var changing = false

    override fun onStartListening() {
        refresh()
    }

    override fun onClick() {
        if (changing) return
        if (!CameraMute.isPaired(this)) {
            Toast.makeText(this, "먼저 카메라 무음딸깍이 앱에서 페어링하세요.", Toast.LENGTH_LONG).show()
            return
        }
        changing = true
        thread(name = "tile") {
            val result = runCatching { CameraMute.toggleValue(this) }
            main.post {
                changing = false
                val text = result.fold(
                    onSuccess = { "카메라 셔터음: ${CameraMute.describe(it)}" },
                    onFailure = { it.message ?: "바꾸지 못했습니다." },
                )
                Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
                refresh()
            }
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        if (!CameraMute.isPaired(this)) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = "앱에서 페어링 필요"
        } else {
            val result = CameraMute.readDirect(this)
            val value = result.getOrNull()
            tile.state = if (value == CameraMute.MUTE_VALUE) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.subtitle = if (result.isSuccess) CameraMute.describe(value) else "상태 확인 전"
        }
        tile.updateTile()
    }
}
