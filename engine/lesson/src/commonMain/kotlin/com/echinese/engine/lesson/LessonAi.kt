package com.echinese.engine.lesson

import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.data.api.AiService
import kotlinx.coroutines.flow.StateFlow

/**
 * 课时内 AI 讲解（AI-04）需要的依赖：AI 服务与联网状态。由 [LessonRuntime.Player] 提供，
 * 反馈条等界面通过 [LocalLessonAi] 读取；为 null 时（没有 AI 服务、考试模式）不显示「问 AI」。
 */
class LessonAi(
    val service: AiService,
    val online: StateFlow<Boolean>,
)

val LocalLessonAi = staticCompositionLocalOf<LessonAi?> { null }
