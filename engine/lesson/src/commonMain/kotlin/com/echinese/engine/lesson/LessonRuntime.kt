package com.echinese.engine.lesson

import com.echinese.core.data.api.AiService
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.api.LearningEvents
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.model.play.Lesson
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
    /** 学习事件出口、点字查词、设置（讲解语言、拼音显示）：只收需要的三项，不收整个仓库容器。 */
    private val events: LearningEvents,
    private val lookup: DictionaryRepository,
    private val settings: SettingsRepository,
    private val platform: PlatformServices,
    private val pending: PendingScoreService?,
    /** AI 老师（课时内讲解，AI-04）；为 null 时不显示「问 AI」。 */
    private val ai: AiService? = null,
    /** 跟读评测仓库（申诉落库，B-5）；为 null 时申诉只记学习事件。 */
    private val speech: SpeechRepository? = null,
) {
    private val lessonAi = ai?.let { LessonAi(it, platform.device.online) }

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
        /** 整课的环节；续播 / 重做的 [lesson] 只含部分步骤时由宿主传，null 时按 [lesson] 的步骤算（B-2）。 */
        sections: List<String>? = null,
        /** 本会话之前已完成的步数（续播 = 断点前步数，重做 = 首轮整课步数），见 [LessonState.progressBefore]（B-3）。 */
        progressBefore: Int = 0,
        /** 错题重做：不计连对，见 [LessonState.retry]（B-3）。 */
        retry: Boolean = false,
        /** 定级测试模式：显示「还不认识」防瞎蒙按钮（REQ-014）。 */
        isPlacement: Boolean = false,
    ) {
        val settings by settings.settings.collectAsState()
        val motion = LocalMotion.current
        val scope = rememberCoroutineScope()
        val session = remember(lesson, mode, key, sections, progressBefore, retry, isPlacement) {
            LessonSession(
                lesson, catalog, scoring, events, platform.clock, scope, mode, context,
                pending = pending,
                sections = sections ?: lessonSections(lesson.steps),
                progressBefore = progressBefore,
                retry = retry,
                speech = speech,
                isPlacement = isPlacement,
            )
        }
        val effectiveExplain = settings.effectiveExplainLang
        val host = remember(session, effectiveExplain, settings.pinyinDisplay, motion) {
            LessonHost(session, catalog, lookup, effectiveExplain, motion, platform.audio, platform.recorder, settings.pinyinDisplay)
        }
        val lessonAi = if (mode == StepMode.Exam) null else lessonAi
        CompositionLocalProvider(LocalLessonAi provides lessonAi) {
            LessonScreen(session, catalog, host, onClose = { onClose(session.state.value) }, onFinished = onFinished)
        }
    }
}
