package com.echinese.engine.step.stem

import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.api.AudioPlayer

/*
 * P1-11 ②：自动播放发音（UserSettings.autoplayAudio）。
 *
 * 两个 CompositionLocal 分工：
 * - LocalAutoplayAudioSetting 是用户设置，由 App 根部从 SettingsRepository 读出来提供；
 * - LocalAutoplayAudio 是「当前是真正的课时步骤，可以自动播一次」的标记，由课时页提供。
 *   课时完成时的静态快照（同一个步骤再画一遍）不在课时页里，因此不会重播。
 * 都没有提供（预览 / 单独渲染插件 / 截图）时默认 false，不自动播放。
 * StepHost 是只读契约，所以开关走环境而不是改接口。
 */
val LocalAutoplayAudioSetting = staticCompositionLocalOf { false }

val LocalAutoplayAudio = staticCompositionLocalOf { false }

/**
 * 步骤出现时自动播放一次：开关关闭或没有音频时不播放，返回是否播了。
 * 播放速度由宿主注入的 [AudioPlayer] 决定（play(ref, 1f) 会按设置里的语速播放）。
 */
fun autoplayAudioOnce(enabled: Boolean, audio: AudioPlayer, ref: MediaRef?): Boolean {
    if (!enabled || ref == null) return false
    audio.play(ref, 1f)
    return true
}
