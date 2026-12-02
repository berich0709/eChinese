package com.echinese.feature.learn.catalog

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.syllabus.Sentence
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow

/*
 * P07 单元指南的状态与计算。
 *
 * 数据只来自 Repositories：outline() 找单元与 guide.keySentences / guide.pointIds，
 * syllabus.pointsByIds() 把考点 id 换成词 / 语法（话题也从 topicIds 取），
 * knowledgeStates() 给出每个考点的小圈掌握度，favorites() 给出星标（可收藏）。
 * 「本单元考点」只收 word / grammar 两类：其余类别（字、话题、题型）不在本页展示。
 */

/** 单元指南的不可变状态；[loaded] 为 false 表示还在取数据。 */
internal data class UnitGuideUiState(
    val loaded: Boolean = false,
    val missing: Boolean = false,
    val unitOrder: Int = 0,
    val unitTitle: LocalizedText = LocalizedText.Empty,
    /** 单元话题（topicIds → Topic.title），没有时为空。 */
    val topics: List<LocalizedText> = emptyList(),
    val keySentences: List<GuideSentenceUi> = emptyList(),
    val groups: List<GuidePointGroup> = emptyList(),
    /** 已收藏的考点 id（repos.study.favorites）；考点 chip 旁的星标据此点亮。 */
    val favoriteIds: Set<String> = emptySet(),
    /** 单元跳过测试的试卷；为空时不显示底部入口。 */
    val testOutPaperId: String? = null,
)

/** 一张关键句卡：汉字、逐字拼音、翻译与可点读的音频。 */
internal data class GuideSentenceUi(
    val text: String,
    val pinyin: String,
    val translation: LocalizedText,
    val audio: MediaRef?,
)

/** 考点分组类别（P07 只展示词与语法）。 */
internal enum class GuideGroupKind { Word, Grammar }

/** 一个考点：原始考点（取显示文字）+ 掌握度小圈的两个数值。 */
internal data class GuidePointUi(
    val point: KnowledgePoint,
    val mastery: Double,
    val mastered: Boolean,
)

internal data class GuidePointGroup(
    val kind: GuideGroupKind,
    val points: List<GuidePointUi>,
)

/**
 * 取大纲 → 找单元 → 取考点与话题，再订阅掌握度流；掌握度变化只重算考点分组，不重新请求内容。
 * 单元找不到（链接失效 / 大纲变化）时整页一句提示。
 */
internal class UnitGuideModel(
    private val repos: Repositories,
    private val courseId: String,
    private val unitId: String,
) {
    val state: Flow<UnitGuideUiState> = flow {
        val outline = loadOrNull { repos.courses.outline(courseId) }
        val unit = outline?.units?.firstOrNull { it.id == unitId }
        if (unit == null) {
            emit(UnitGuideUiState(loaded = true, missing = true))
            return@flow
        }
        val guide = unit.guide
        val points = guide?.pointIds.orEmpty()
            .takeIf { it.isNotEmpty() }
            ?.let { ids -> loadOrNull { repos.syllabus.pointsByIds(ids) } }
            .orEmpty()
        val topics = unit.topicIds
            .takeIf { it.isNotEmpty() }
            ?.let { ids -> loadOrNull { repos.syllabus.pointsByIds(ids) } }
            .orEmpty()
            .filterIsInstance<KnowledgePoint.Topic>()
            .map { it.title }
            .filter { title -> title.values.values.any { it.isNotBlank() } }
        val base = UnitGuideUiState(
            loaded = true,
            unitOrder = unit.order,
            unitTitle = unit.title,
            topics = topics,
            keySentences = guide?.keySentences.orEmpty().map(::guideSentenceUi),
            testOutPaperId = unit.testOutPaperId?.takeIf { it.isNotBlank() },
        )
        combine(
            safeFlow { repos.study.knowledgeStates() },
            safeFlow { repos.study.favorites() },
        ) { states, favorites -> states to favorites }
            .collect { (states, favorites) ->
                emit(
                    base.copy(
                        groups = buildGuideGroups(points, states),
                        favoriteIds = favorites,
                    ),
                )
            }
    }

    /**
     * 收藏 / 取消收藏一个考点（要点页的星标）。写失败不冒泡到界面：星标保持原状，下次订阅重试即可。
     * 协程取消照常抛出，不吞掉。
     */
    suspend fun setFavorite(pointId: String, on: Boolean) {
        try {
            repos.study.setFavorite(pointId, on)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 收藏写失败不影响阅读要点；界面下一帧仍显示仓库里的状态
        }
    }
}

/** 关键句 → 卡片数据；拼音逐字取自 Sentence.chars，标点没有拼音时跳过。 */
internal fun guideSentenceUi(sentence: Sentence): GuideSentenceUi = GuideSentenceUi(
    text = sentence.text,
    pinyin = sentencePinyin(sentence),
    translation = sentence.translation,
    audio = sentence.audio,
)

internal fun sentencePinyin(sentence: Sentence): String =
    sentence.chars.map { it.pinyin.trim() }.filter { it.isNotEmpty() }.joinToString(" ")

/**
 * 把本单元考点按 word / grammar 分组，组内顺序与 guide.pointIds 一致（pointsByIds 保留顺序）。
 * 同一考点 id 只展示一次；没有掌握记录的考点按 0 处理。
 */
internal fun buildGuideGroups(
    points: List<KnowledgePoint>,
    states: Map<String, KnowledgeState>,
): List<GuidePointGroup> {
    val unique = points.distinctBy { it.id }
    val words = unique.filterIsInstance<KnowledgePoint.Word>().map { it.withState(states) }
    val grammar = unique.filterIsInstance<KnowledgePoint.Grammar>().map { it.withState(states) }
    return listOfNotNull(
        words.takeIf { it.isNotEmpty() }?.let { GuidePointGroup(GuideGroupKind.Word, it) },
        grammar.takeIf { it.isNotEmpty() }?.let { GuidePointGroup(GuideGroupKind.Grammar, it) },
    )
}

/** 考点 chip 的文字：词用汉字，语法用句型（没有句型时退到当前语言标题，再退到 id）。 */
internal fun guidePointLabel(point: KnowledgePoint, lang: LangCode): String = when (point) {
    is KnowledgePoint.Word -> point.hanzi
    is KnowledgePoint.Grammar -> point.pattern.ifBlank { point.title[lang] }.ifBlank { point.id }
    else -> point.id
}

/** 分组标题「词汇 15 / 语法 3」。 */
internal fun guideGroupTitle(kind: GuideGroupKind, count: Int, strings: Strings): String = when (kind) {
    GuideGroupKind.Word -> strings.format("learn.catalog.guide.words", count)
    GuideGroupKind.Grammar -> strings.format("learn.catalog.guide.grammar", count)
}

private fun KnowledgePoint.withState(states: Map<String, KnowledgeState>) = GuidePointUi(
    point = this,
    mastery = (states[id]?.mastery ?: 0.0).coerceIn(0.0, 1.0),
    mastered = states[id]?.mastered == true,
)
