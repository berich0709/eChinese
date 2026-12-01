package com.echinese.feature.practice.discover

import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.data.api.SyllabusRepository
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.ai.AiTextQuestion
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.syllabus.PointKind
import com.echinese.core.model.syllabus.pointKindOf
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/*
 * AI 课文页（docs/sop/19 第 06 节第 3 张图）的状态与取数。
 *
 * 进入页面时从 repos 取「学过的词」（knowledgeStates 里 reps > 0 的 word 考点 → 考纲里的汉字），
 * 交给 AiService.readingText 按目标级别生成一篇；返回 null 时退到 AiService.curatedTexts 的第一篇精选课文。
 * 页面只读 AiTextUiState：朗读 / 跟读 / 拼音 / 句子展开 / 读后题都通过回调改状态，判分在本地完成。
 */

/** TTS 走平台音频的统一约定（core:data 的 Mock 音频与 Android 实现都认 `tts:` 前缀）。 */
internal const val TTS_URL_PREFIX = "tts:"

/** 页面阶段：先读课文，再做读后题，最后看结果。 */
internal enum class AiTextStage { Reading, Quiz, Result }

/** 读后练习的当前进度；[answers] 保留每题的选择，便于以后回顾。 */
internal data class AiTextQuizState(
    val index: Int = 0,
    val selected: Int? = null,
    val revealed: Boolean = false,
    val correctCount: Int = 0,
    val answers: List<Int?> = emptyList(),
)

/**
 * AI 课文页的不可变状态。
 * [text] 为 null 时只有离线提示；[featured] 是内置精选课文（Mock 第一篇），点入口后放进 [text]。
 */
internal data class AiTextUiState(
    val loaded: Boolean = false,
    val generating: Boolean = false,
    val needsNetwork: Boolean = false,
    val text: AiText? = null,
    val featured: AiText? = null,
    val fromFeatured: Boolean = false,
    val level: Int = 1,
    val lang: LangCode = Langs.ID,
    val knownWords: List<String> = emptyList(),
    val showPinyin: Boolean = false,
    val followRead: Boolean = false,
    val expandedSentence: Int? = null,
    val ttsAvailable: Boolean = true,
    val playingAll: Boolean = false,
    val stage: AiTextStage = AiTextStage.Reading,
    val quiz: AiTextQuizState? = null,
) {
    val questions: List<AiTextQuestion> get() = text?.questions.orEmpty()
}

/**
 * AI 课文页的 Model：取学过的词 → 生成课文；「换一篇」重新请求；读后题在本地判分。
 * 取数失败不崩溃：没有课文时显示「需要联网」与精选课文入口，发音失败时隐藏朗读按钮。
 */
internal class AiTextModel(
    private val ai: AiService,
    private val study: StudyRepository,
    private val syllabus: SyllabusRepository,
    private val goal: StateFlow<Goal?>,
    private val settings: StateFlow<UserSettings>,
    private val audio: AudioPlayer,
) {
    private val _state = MutableStateFlow(AiTextUiState())
    val state: StateFlow<AiTextUiState> = _state.asStateFlow()

    /** 打开页面：读级别 / 语言 / 学过的词，生成一篇；失败时准备精选课文入口。 */
    suspend fun load() {
        val currentSettings = settings.value
        val level = goal.value?.level?.coerceIn(MIN_LEVEL, MAX_LEVEL) ?: MIN_LEVEL
        val lang = currentSettings.explainLang
        _state.value = AiTextUiState(level = level, lang = lang, generating = true)
        val known = knownWords()
        val text = loadAiTextOrNull { ai.readingText(context(level, lang), known) }
        _state.value = if (text == null) {
            val featured = loadAiTextOrNull { ai.curatedTexts(context(level, lang)) }.orEmpty().firstOrNull()
            AiTextUiState(
                loaded = true,
                needsNetwork = true,
                featured = featured,
                level = level,
                lang = lang,
                knownWords = known,
                ttsAvailable = ttsAvailableNow(),
            )
        } else {
            AiTextUiState(
                loaded = true,
                text = text,
                level = level,
                lang = lang,
                knownWords = known,
                ttsAvailable = ttsAvailableNow(),
            )
        }
    }

    /**
     * 观察平台音频状态：TTS 失败（初始化失败 / 没有中文语音 / 播放失败）时隐藏朗读按钮；
     * 朗读全文播完后把按钮恢复成「朗读全文」。
     */
    suspend fun observeAudio() {
        audio.state.collect { current ->
            when {
                current is AudioState.Failed && current.url.startsWith(TTS_URL_PREFIX) -> {
                    _state.value = _state.value.copy(
                        ttsAvailable = false,
                        playingAll = false,
                        followRead = false,
                    )
                }

                current == AudioState.Idle && _state.value.playingAll -> {
                    _state.value = _state.value.copy(playingAll = false)
                }
            }
        }
    }

    /** 换一篇：重新请求；失败时保留当前这篇，不清空屏幕。 */
    suspend fun swap() {
        val before = _state.value
        if (!before.loaded || before.generating) return
        audio.stop()
        _state.value = before.copy(generating = true, playingAll = false)
        val text = loadAiTextOrNull { ai.readingText(context(before.level, before.lang), before.knownWords) }
        _state.value = if (text == null) {
            // 离线时保留当前课文；如果进来时就没有课文，仍然显示联网提示。
            before.copy(generating = false, needsNetwork = before.text == null)
        } else {
            before.copy(
                generating = false,
                needsNetwork = false,
                text = text,
                fromFeatured = false,
                expandedSentence = null,
                stage = AiTextStage.Reading,
                quiz = null,
            )
        }
    }

    /** 使用内置精选课文（离线时的入口，用 Mock 的第一篇）。 */
    fun useFeatured() {
        val before = _state.value
        val featured = before.featured ?: return
        _state.value = before.copy(
            needsNetwork = false,
            text = featured,
            fromFeatured = true,
            expandedSentence = null,
            stage = AiTextStage.Reading,
            quiz = null,
        )
    }

    /** 朗读全文；再点一次停止。 */
    fun playAll() {
        val before = _state.value
        if (!before.ttsAvailable) return
        if (before.playingAll) {
            audio.stop()
            _state.value = before.copy(playingAll = false)
            return
        }
        val body = before.text?.sentences?.joinToString(separator = "") { it.zh }.orEmpty().trim()
        if (body.isBlank()) return
        audio.play(MediaRef(TTS_URL_PREFIX + body))
        _state.value = before.copy(playingAll = true)
    }

    /** 显示 / 隐藏全篇拼音。 */
    fun togglePinyin() {
        _state.value = _state.value.copy(showPinyin = !_state.value.showPinyin)
    }

    /** 逐句跟读模式：打开后点句子会朗读该句；关闭时停止当前发音。 */
    fun toggleFollow() {
        val before = _state.value
        if (!before.ttsAvailable) return
        if (before.followRead) audio.stop()
        _state.value = before.copy(followRead = !before.followRead, playingAll = false)
    }

    /** 点句子：展开 / 收起拼音和翻译；跟读模式下同时朗读这一句。 */
    fun toggleSentence(index: Int) {
        val before = _state.value
        val sentence = before.text?.sentences?.getOrNull(index) ?: return
        if (before.followRead && before.ttsAvailable) {
            audio.play(MediaRef(TTS_URL_PREFIX + sentence.zh))
            _state.value = before.copy(playingAll = false)
        }
        _state.value = _state.value.copy(
            expandedSentence = if (before.expandedSentence == index) null else index,
        )
    }

    /** 开始读后练习。 */
    fun startQuiz() {
        val questions = _state.value.questions
        if (questions.isEmpty()) return
        audio.stop()
        _state.value = _state.value.copy(
            stage = AiTextStage.Quiz,
            quiz = AiTextQuizState(
                answers = List(questions.size) { null },
            ),
            expandedSentence = null,
            playingAll = false,
            followRead = false,
        )
    }

    /** 选一个选项并立刻判分；同一题只能判一次。 */
    fun selectAnswer(index: Int) {
        val before = _state.value
        val quiz = before.quiz ?: return
        if (quiz.revealed) return
        val question = before.questions.getOrNull(quiz.index) ?: return
        if (index !in question.options.indices) return
        val correct = gradeAiTextQuestion(question, index)
        val answers = quiz.answers.toMutableList().also { list ->
            if (quiz.index in list.indices) list[quiz.index] = index
        }
        _state.value = before.copy(
            quiz = quiz.copy(
                selected = index,
                revealed = true,
                correctCount = quiz.correctCount + if (correct) 1 else 0,
                answers = answers,
            ),
        )
    }

    /** 下一题；最后一题后进入结果页。 */
    fun nextQuestion() {
        val before = _state.value
        val quiz = before.quiz ?: return
        if (!quiz.revealed) return
        if (quiz.index + 1 >= before.questions.size) {
            _state.value = before.copy(stage = AiTextStage.Result)
        } else {
            _state.value = before.copy(
                quiz = quiz.copy(index = quiz.index + 1, selected = null, revealed = false),
            )
        }
    }

    /** 从结果页 / 练习页回到课文。 */
    fun backToReading() {
        _state.value = _state.value.copy(
            stage = AiTextStage.Reading,
            quiz = null,
            expandedSentence = null,
        )
    }

    /** 学过的词：reps > 0 的 word 考点 → 考纲里的汉字；任何一步失败都按「没有学过的词」处理。 */
    private suspend fun knownWords(): List<String> {
        val states: Map<String, KnowledgeState> =
            loadAiTextOrNull { study.knowledgeStates().first() }.orEmpty()
        val ids = states.values
            .filter { it.reps > 0 && pointKindOf(it.pointId) == PointKind.WORD }
            .map { it.pointId }
        if (ids.isEmpty()) return emptyList()
        val points = loadAiTextOrNull { syllabus.pointsByIds(ids) }.orEmpty()
        return points
            .mapNotNull { (it as? KnowledgePoint.Word)?.hanzi?.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun context(level: Int, lang: LangCode): AiContext = AiContext(
        lang = lang,
        hskLevel = "HSK $level",
        courseId = settings.value.currentCourseId,
    )

    private fun ttsAvailableNow(): Boolean {
        val current = audio.state.value
        return !(current is AudioState.Failed && current.url.startsWith(TTS_URL_PREFIX))
    }

    private companion object {
        const val MIN_LEVEL = 1
        const val MAX_LEVEL = 9
    }
}

/** 读后题判分：选中的下标等于答案下标才算对。纯函数，单测直接调用。 */
internal fun gradeAiTextQuestion(question: AiTextQuestion, selected: Int?): Boolean =
    selected != null && selected == question.answerIndex

/** 一题的正确答案文字；题目数据不完整时为空。 */
internal fun aiTextAnswerText(question: AiTextQuestion): String =
    question.options.getOrNull(question.answerIndex).orEmpty()

/** 整份读后题的得分（答对题数），供结果页与单测使用。 */
internal fun aiTextScore(questions: List<AiTextQuestion>, answers: List<Int?>): Int =
    questions.indices.count { gradeAiTextQuestion(questions[it], answers.getOrNull(it)) }

/** 取数失败返回 null；协程取消照常抛出（与探索首页的降级方式一致）。 */
internal suspend fun <T> loadAiTextOrNull(block: suspend () -> T): T? = try {
    block()
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    null
}
