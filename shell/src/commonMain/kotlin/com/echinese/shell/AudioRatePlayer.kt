package com.echinese.shell

import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import kotlinx.coroutines.flow.StateFlow

/**
 * P1-11 ①：播放语速默认取用户设置（UserSettings.audioRate）。
 *
 * 调用方按普通速度播放（`play(ref)` 或 `play(ref, 1f)`）时用设置里的语速；
 * 慢速按钮显式传 0.6 时保持 0.6。AudioPlayer 接口在只读的 core:platform 里，
 * 所以在装配层包一层，不改接口、也不改各插件 / 题干块的调用点。
 */
internal class RateAudioPlayer(
    private val delegate: AudioPlayer,
    private val rate: () -> Float,
) : AudioPlayer {
    override val state: StateFlow<AudioState> = delegate.state

    override fun play(ref: MediaRef, speed: Float) {
        delegate.play(ref, if (speed == 1f) rate() else speed)
    }

    override fun pause() = delegate.pause()

    override fun stop() = delegate.stop()
}
