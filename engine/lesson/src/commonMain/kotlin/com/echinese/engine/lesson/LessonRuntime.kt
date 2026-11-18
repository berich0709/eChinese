package com.echinese.engine.lesson

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.learning.EventContext
import com.echinese.core.platform.api.PlatformServices
import com.echinese.engine.lesson.ui.LessonScreen
import com.echinese.engine.scoring.api.PendingScoreService
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode

/**
 * 课时播放器的组装入口：学习、复习、班级作业都通过它打开一节课，不各自拼 [LessonSession] 和 [LessonHost]。
 * shell 在 AppGraph 里建一个，传给需要播放课时的板块。
 */
class LessonRuntime(
    val catalog: StepCatalog,
    val scoring: ScoringEngine,
    private val repos: Repositories,
    private val platform: PlatformServices,
    private val pending: PendingScoreService?,
) {
    /**
     * 播放一节课。[onClose] 是用户中途点关闭；[onFinished] 是走完最后一步。
     * [key] 变化时重新开始（例如「再来一次」）。
     */
    @Composable
    fun Player(
        lesson: Lesson,
        onClose: (LessonState) -> Unit,
        onFinished: (LessonState) -> Unit,
        mode: StepMode = StepMode.Learn,
        context: EventContext = EventContext("lesson", lesson.id),
        key: Any? = null,
    ) {
        val settings by repos.settings.settings.collectAsState()
        val motion = LocalMotion.current
        val scope = rememberCoroutineScope()
        val session = remember(lesson, mode, key) {
            LessonSession(lesson, catalog, scoring, repos.learning, platform.clock, scope, mode, context, pending = pending)
        }
        val host = remember(session, settings.explainLang, settings.pinyinDisplay, motion) {
            LessonHost(session, catalog, repos.dictionary, settings.explainLang, motion, platform.audio, platform.recorder, settings.pinyinDisplay)
        }
        LessonScreen(session, catalog, host, onClose = { onClose(session.state.value) }, onFinished = onFinished)
    }
}
