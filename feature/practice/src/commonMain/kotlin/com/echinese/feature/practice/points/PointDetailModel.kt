package com.echinese.feature.practice.points

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.calendarDaysBetween
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.syllabus.PointKind
import com.echinese.core.model.syllabus.Sentence
import com.echinese.core.model.syllabus.StrokeShape
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt

/*
 * P19 词条 / 字 / 语法点详情的数据与状态。
 *
 * 数据只来自 Repositories：syllabus.point(考点) 取内容，syllabus.pointsByIds 取构成的字 / 部件，
 * courses.outline 找所属课（newPointIds 含该考点的一课），study.knowledgeStates / favorites 给出
 * 掌握度、「已熟悉」、下次复习与收藏。词、字、语法共用一套状态，界面按 kind 渲染对应区块。
 * 「下次复习 x 天后」按设备时区算日历日（Dates.kt），不自己折算日期。
 */

/** 例句里的一格字：[highlight] 为 true 时用金色强调当前考点（原型 P19 的「一**碗**米饭」）。 */
internal data class PointCharUi(val c: String, val pinyin: String = "", val highlight: Boolean = false)

/** 一句例句：逐字（含拼音）、翻译与可播放的音频。 */
internal data class PointExampleUi(
    val text: String = "",
    val pinyin: String = "",
    val translation: LocalizedText = LocalizedText.Empty,
    val audio: MediaRef? = null,
    val chars: List<PointCharUi> = emptyList(),
)

/** 相关考点（构成的字 / 部件）：点一下去它的词条页。 */
internal data class RelatedPointUi(val id: String, val label: String, val pinyin: String = "")

/** 语法的常错：错误说法、正确说法与说明。 */
internal data class PointPitfallUi(
    val wrong: String,
    val right: String,
    val note: LocalizedText = LocalizedText.Empty,
)

/** 词条详情的不可变状态；[loaded] 为 false 时只显示顶栏，[missing] 时一句提示。 */
internal data class PointDetailUiState(
    val loaded: Boolean = false,
    val missing: Boolean = false,
    val id: String = "",
    /** [PointKind] 之一；不认识的考点为 unknown。 */
    val kind: String = "",
    val level: Int = 0,
    val courseId: String = "",
    val lessonId: String? = null,
    val lessonOrder: Int = 0,
    // 词 / 字共用：大字与拼音（字的多个读音用 PINYIN_SEPARATOR 连接）
    val hanzi: String = "",
    val pinyin: String = "",
    // 词
    val meaning: LocalizedText = LocalizedText.Empty,
    val pos: List<String> = emptyList(),
    val audio: MediaRef? = null,
    val collocations: List<String> = emptyList(),
    val chars: List<RelatedPointUi> = emptyList(),
    // 字
    val readLevel: Int? = null,
    val writeLevel: Int? = null,
    /** 笔顺（与描红题型同构）；空表示没有笔顺数据，字详情不显示笔顺卡。 */
    val strokes: List<StrokeShape> = emptyList(),
    val components: List<RelatedPointUi> = emptyList(),
    // 语法
    val pattern: String = "",
    val title: LocalizedText = LocalizedText.Empty,
    val explain: LocalizedText = LocalizedText.Empty,
    val contrast: LocalizedText = LocalizedText.Empty,
    val pitfalls: List<PointPitfallUi> = emptyList(),
    // 例句（词 / 语法）
    val examples: List<PointExampleUi> = emptyList(),
    // 掌握度、收藏、复习
    val status: PointStatus = PointStatus.New,
    val mastery: Double = 0.0,
    val mastered: Boolean = false,
    val familiar: Boolean = false,
    val favorite: Boolean = false,
    /** 距离下次复习的日历日数；[KnowledgeState.due] 为空时为 null。 */
    val dueDays: Int? = null,
    val reps: Int = 0,
    val lastWrong: Boolean = false,
) {
    val percent: Int get() = (mastery * 100).roundToInt()
    val word: Boolean get() = kind == PointKind.WORD
    val char: Boolean get() = kind == PointKind.CHAR
    val grammar: Boolean get() = kind == PointKind.GRAMMAR
}

/**
 * 取考点 → 所属课 → 相关考点，再订阅掌握度与收藏；练完题回来掌握度立刻刷新。
 * 考点不存在或类别不认识时整页一句「找不到」（不崩溃）。
 */
internal class PointDetailModel(
    private val repos: Repositories,
    private val pointId: String,
    private val clock: Clock,
    private val zone: TimeZone = TimeZone.currentSystemDefault(),
) {
    val state: Flow<PointDetailUiState> = flow {
        val point = loadPointsOrNull { repos.syllabus.point(pointId) }
        if (point == null || point is KnowledgePoint.Unknown) {
            emit(PointDetailUiState(loaded = true, missing = true, id = pointId))
            return@flow
        }
        val purpose = repos.study.goal().value?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM
        val course = loadPointsOrNull { repos.courses.courseForLevel(point.level, purpose) }
        val outline = course?.let { loadPointsOrNull { repos.courses.outline(it.id) } }
        val lesson = pointLessons(outline)[pointId]
        val relatedIds = relatedPointIds(point)
        val related = if (relatedIds.isEmpty()) {
            emptyList()
        } else {
            loadPointsOrNull { repos.syllabus.pointsByIds(relatedIds) }.orEmpty()
        }
        val base = pointDetailBase(point, related, lesson, course?.id.orEmpty())
        combine(
            pointsFlowOf { repos.study.knowledgeStates() },
            pointsFlowOf { repos.study.favorites() },
        ) { states, favorites ->
            pointDetailState(
                base = base,
                state = states[pointId],
                favorite = pointId in favorites,
                nowMs = clock.nowMs(),
                zone = zone,
            )
        }
            .distinctUntilChanged()
            .collect { emit(it) }
    }

    suspend fun setFavorite(on: Boolean) {
        repos.study.setFavorite(pointId, on)
    }

    suspend fun setFamiliar(on: Boolean) {
        repos.study.setFamiliar(pointId, on)
    }
}

/** 知识点的基础状态（内容部分）；掌握度部分由 [pointDetailState] 叠加。 */
internal fun pointDetailBase(
    point: KnowledgePoint,
    related: List<KnowledgePoint>,
    lesson: PointLesson?,
    courseId: String,
): PointDetailUiState {
    val common = PointDetailUiState(
        loaded = true,
        id = point.id,
        level = point.level,
        courseId = courseId,
        lessonId = lesson?.id,
        lessonOrder = lesson?.order ?: 0,
    )
    return when (point) {
        is KnowledgePoint.Word -> common.copy(
            kind = PointKind.WORD,
            hanzi = point.hanzi,
            pinyin = point.pinyin,
            meaning = point.meaning,
            pos = point.pos.map { it.pos }.filter { it.isNotBlank() },
            audio = point.audio,
            collocations = point.collocations.filter { it.isNotBlank() },
            chars = relatedPoints(related),
            examples = point.examples.map { example -> pointExample(example, point.id, point.hanzi) },
        )

        is KnowledgePoint.Char -> common.copy(
            kind = PointKind.CHAR,
            hanzi = point.char,
            pinyin = point.pinyin.filter { it.isNotBlank() }.joinToString(PINYIN_SEPARATOR),
            readLevel = point.readLevel,
            writeLevel = point.writeLevel,
            strokes = point.strokeOrder,
            components = relatedPoints(related),
        )

        is KnowledgePoint.Grammar -> common.copy(
            kind = PointKind.GRAMMAR,
            pattern = point.pattern,
            title = point.title,
            explain = point.explain,
            contrast = point.localContrast,
            pitfalls = point.pitfalls.map { pitfall -> PointPitfallUi(pitfall.wrong, pitfall.right, pitfall.note) },
            examples = point.examples.map { example -> pointExample(example, point.id, highlightText = "") },
        )

        else -> PointDetailUiState(loaded = true, missing = true, id = point.id)
    }
}

/** 叠加掌握度、收藏与复习：没学过的考点按 0 / 未学处理。 */
internal fun pointDetailState(
    base: PointDetailUiState,
    state: KnowledgeState?,
    favorite: Boolean,
    nowMs: Long,
    zone: TimeZone,
): PointDetailUiState = base.copy(
    status = pointStatus(state),
    mastery = (state?.mastery ?: 0.0).coerceIn(0.0, 1.0),
    mastered = state?.mastered == true,
    familiar = state?.familiar == true,
    favorite = favorite,
    dueDays = state?.due?.let { due -> calendarDaysBetween(nowMs, due, zone) },
    reps = state?.reps ?: 0,
    lastWrong = state?.lastWrongItemId != null,
)

/** 构成的字（词）与部件（字）的 id。 */
internal fun relatedPointIds(point: KnowledgePoint): List<String> = when (point) {
    is KnowledgePoint.Word -> point.charIds
    is KnowledgePoint.Char -> point.componentIds
    else -> emptyList()
}

/** 相关考点只展示汉字（字的部件 / 词的字）；顺序与 ids 一致。 */
internal fun relatedPoints(points: List<KnowledgePoint>): List<RelatedPointUi> =
    points.filterIsInstance<KnowledgePoint.Char>().map { char ->
        RelatedPointUi(
            id = char.id,
            label = char.char,
            pinyin = char.pinyin.filter { it.isNotBlank() }.joinToString(PINYIN_SEPARATOR),
        )
    }

/**
 * 一句例句 → 显示数据：逐字拼音、翻译、音频；[pointId] 对应的字（或 [highlightText] 里的字）
 * 在例句里标成高亮。
 */
internal fun pointExample(sentence: Sentence, pointId: String, highlightText: String): PointExampleUi {
    val highlightSentence = pointId in sentence.highlight
    val chars = sentence.chars.filter { it.c.isNotBlank() }.map { char ->
        PointCharUi(
            c = char.c,
            pinyin = char.pinyin,
            highlight = char.pointId == pointId ||
                (highlightSentence && highlightText.isNotEmpty() && highlightText.contains(char.c)),
        )
    }
    return PointExampleUi(
        text = sentence.text,
        pinyin = chars.map { it.pinyin }.filter { it.isNotBlank() }.joinToString(" "),
        translation = sentence.translation,
        audio = sentence.audio,
        chars = chars,
    )
}
