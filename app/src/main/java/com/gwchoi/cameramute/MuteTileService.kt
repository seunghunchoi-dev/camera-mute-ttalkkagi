package com.gwchoi.cameramute

import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlin.concurrent.thread

/**
 * 빠른 설정 패널의 [무음딸깍이] 타일. 누를 때마다 무음 ↔ 셔터음을 바꾼다.
 * 실제 변경은 화면 없는 딸깍이 엔진이 한다(무선 디버깅 불필요).
 */
class MuteTileService : TileService() {
    private val main = Handler(Looper.getMainLooper())

    override fun onStartListening() {
        refresh()
    }

    override fun onClick() {
        if (!Engine.isInstalled(this)) {
            Toast.makeText(this, "먼저 '카메라 무음딸깍이' 앱에서 딸깍이 엔진을 설치하세요.", Toast.LENGTH_LONG).show()
            return
        }
        val mute = CameraMute.readValueDirect(this) != CameraMute.MUTE_VALUE
        thread(name = "tile") {
            val result = runCatching { Engine.setMute(this, mute) }
            main.post {
                val text = result.fold(
                    onSuccess = { if (mute) "카메라 셔터음: 무음" else "카메라 셔터음: 켜짐" },
                    onFailure = { it.message ?: "바꾸지 못했습니다." },
                )
                Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
                refresh()
            }
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        if (!Engine.isInstalled(this)) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = "엔진 설치 필요"
        } else {
            val muted = CameraMute.readValueDirect(this) == CameraMute.MUTE_VALUE
            tile.state = if (muted) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.subtitle = if (muted) "무음" else "셔터음 켜짐"
        }
        tile.updateTile()
    }
}
