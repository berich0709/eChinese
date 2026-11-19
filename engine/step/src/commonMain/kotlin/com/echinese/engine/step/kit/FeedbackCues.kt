package com.echinese.engine.step.kit

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.platform.api.Haptics
import com.echinese.core.platform.api.Sfx
import com.echinese.core.platform.api.SoundEffects
import com.echinese.engine.step.api.HapticKind

/**
 * 步骤内可点组件的反馈（体感规范第 3 节）：音效 + 震动。
 *
 * 平台实现和用户开关（soundOn / hapticsOn）都由 App 根部提供：引擎只按「这一下是什么反馈」调用，
 * 不读设置；没有提供实现（截图测试、桌面预览）时全部静默。开关关闭时对应项不触发。
 */
@Immutable
class FeedbackCues(
    private val sounds: SoundEffects? = null,
    private val haptics: Haptics? = null,
    val soundOn: Boolean = true,
    val hapticsOn: Boolean = true,
) {
    /** 点选项、点词块：Tap + tap。 */
    fun tap() = play(Sfx.Tap, HapticKind.Tap)

    /** 播放一次反馈；[sfx] / [haptic] 为 null 表示这一项不触发。 */
    fun play(sfx: Sfx?, haptic: HapticKind?) {
        if (soundOn && sfx != null) sounds?.play(sfx)
        if (!hapticsOn) return
        when (haptic) {
            HapticKind.Tap -> haptics?.tap()
            HapticKind.Success -> haptics?.success()
            HapticKind.Error -> haptics?.error()
            null -> Unit
        }
    }
}

/** 由平台壳在 App 根部提供；测试 / 预览不提供时是静默实现。 */
val LocalFeedbackCues = staticCompositionLocalOf { FeedbackCues() }
