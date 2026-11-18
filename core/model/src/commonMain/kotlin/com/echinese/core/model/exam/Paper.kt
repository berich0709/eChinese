package com.echinese.core.model.exam

import com.echinese.core.model.LenientListSerializer
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.StemBlock
import com.echinese.core.model.content.Step
import kotlinx.serialization.Serializable

/**
 * 试卷。[timing] 和 [navigation] 是开放集合，对应 TimingPolicy / NavigationPolicy：
 * - timing：paper_total（整卷计时）/ per_section（分部计时）/ untimed
 * - navigation：free / forward_only / section_locked（分部交卷后锁定）
 * 同一套卷子可以用练习模式或考试模式播放。
 */
@Serializable
data class Paper(
    val id: String,
    val version: Int = 1,
    val subjectId: String,
    val level: String? = null,
    /** mock（全真模考）/ section（分部练）/ placement（定级）/ diagnostic …… */
    val kind: String = "mock",
    val title: LocalizedText,
    val timing: String = "paper_total",
    val navigation: String = "free",
    /** 整卷时长（秒），timing = paper_total 时使用。 */
    val durationSec: Int? = null,
    @Serializable(with = SectionListSerializer::class)
    val sections: List<Section> = emptyList(),
    val scoring: PaperScoring = PaperScoring(),
)

/** 分部：听力 / 阅读 / 书写…… */
@Serializable
data class Section(
    val id: String,
    val title: LocalizedText,
    /** 分部时长（秒），timing = per_section 时使用。 */
    val durationSec: Int? = null,
    @Serializable(with = GroupListSerializer::class)
    val groups: List<Group> = emptyList(),
)

/** 题组：共用一段材料（一段录音、一篇短文、一组图片）的若干道题。 */
@Serializable
data class Group(
    val id: String,
    val material: List<StemBlock> = emptyList(),
    /** 材料音频允许播放的次数；null 表示不限。 */
    val audioPlays: Int? = null,
    @Serializable(with = com.echinese.core.model.content.StepListSerializer::class)
    val items: List<Step> = emptyList(),
)

/** 计分与换算：每部分满分、总分满分、及格线。 */
@Serializable
data class PaperScoring(
    val sectionMax: Map<String, Int> = emptyMap(),
    val totalMax: Int = 100,
    val passLine: Int? = null,
)

/** 试卷列表项（考试 Tab 使用）。 */
@Serializable
data class PaperSummary(
    val id: String,
    val title: LocalizedText,
    val level: String? = null,
    val kind: String = "mock",
    val questionCount: Int = 0,
    val durationSec: Int? = null,
    /** 免费，或需要的权益 offer。 */
    val free: Boolean = false,
    val offerIds: List<String> = emptyList(),
    /** 最近一次成绩（成绩回写）。 */
    val lastScore: Int? = null,
    val lastPassed: Boolean? = null,
    val lastAtMs: Long? = null,
)

object SectionListSerializer : LenientListSerializer<Section>(Section.serializer())
object GroupListSerializer : LenientListSerializer<Group>(Group.serializer())

/**
 * 定级结果（服务端按定级卷各部分得分计算）：建议等级、建议起始课程与单元，以及能力条。
 * [abilities] 键为能力类别（vocab / listening / reading / writing …），值 0..1。
 */
@Serializable
data class PlacementOutcome(
    val level: String,
    val courseId: String,
    val unitNo: Int? = null,
    val startNodeId: String? = null,
    val abilities: Map<String, Float> = emptyMap(),
)
