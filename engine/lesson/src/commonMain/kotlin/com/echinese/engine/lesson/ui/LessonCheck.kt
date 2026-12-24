package com.echinese.engine.lesson.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.ButtonTone
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepPhase

/**
 * 「检查」按钮的文案（CC-6）：还差 [remaining] 项才能检查时（多选未选满）显示「还要选 N 项」，
 * 其余情况是普通的「检查」。[remaining] 为 null / 0 表示可以检查。
 */
internal fun checkButtonLabel(strings: Strings, remaining: Int? = null): String =
    if (remaining != null && remaining > 0) {
        strings.format("lesson.check_remaining", remaining)
    } else {
        strings["ds.check"]
    }

/**
 * 课时播放器底部操作区：作答前「检查」，检查后「继续 / 知道了」；
 * 定级测试（REQ-014）作答前提供轻量次级按钮「还不认识」，避免零基础用户瞎蒙虚高定级。
 */
@Composable
internal fun LessonBottomBar(state: LessonState, session: LessonSession) {
    val s = LocalStrings.current
    val t = LocalTokens.current
    val checked = state.phase == StepPhase.Checked || !state.answerable
    val tone = when ((state.result as? ScoreResult.Graded)?.correct) {
        true -> ButtonTone.Ok
        false -> ButtonTone.Bad
        null -> ButtonTone.Brand
    }
    // 点选即交的题：选完由引擎自动判分，等待期间不显示「检查」按钮；还没有作答时保留禁用的按钮（原型同款）。
    val autoSubmitting = state.response != null && selectToSubmitDelayMs(
        (state.resolution as? Resolution.Playable)?.plugin,
        session.mode,
        state.phase,
        LocalMotion.current,
    ) != null
    Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)) {
        when {
            checked -> PrimaryButton(s[if (tone == ButtonTone.Bad) "ds.got_it" else "ds.continue"], onClick = session::next, tone = tone)
            autoSubmitting -> Spacer(Modifier.height(t.buttonHeight + t.buttonDepth))
            else -> Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrimaryButton(
                    checkButtonLabel(s, state.pendingCheckCount),
                    onClick = session::check,
                    enabled = state.canCheck,
                )
                if (state.isPlacement && state.answerable) {
                    GhostButton(
                        text = s["lesson.dont_know"],
                        onClick = session::dontKnow,
                        color = t.colors.muted,
                    )
                }
            }
        }
    }
}
