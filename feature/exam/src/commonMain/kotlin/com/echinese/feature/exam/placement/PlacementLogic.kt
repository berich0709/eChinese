package com.echinese.feature.exam.placement

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.engine.exam.api.SectionResult
import kotlin.math.roundToInt

/*
 * 定级测试的纯逻辑：交卷后的分部得分率、结果页文案键与参数、能力条数值。
 * 不读 Compose，也不直接读仓库流，方便在 commonTest 里覆盖边界情况。
 */

/** 结果页主按钮接受推荐后切到的 Tab（与 shell 的学习 Tab type 一致）。 */
internal const val PLACEMENT_LEARN_TAB = "learn"

/**
 * 分部得分率 = 得分 / 满分，收敛到 0..1；满分为 0（或负数）时按 0 处理，
 * 避免除零把 NaN / Infinity 传给服务端。
 */
internal fun sectionScoreRates(sections: List<SectionResult>): Map<String, Float> =
    sections.associate { section ->
        val rate = if (section.max <= 0) 0f else section.score.toFloat() / section.max
        section.sectionId to rate.coerceIn(0f, 1f)
    }

/** 能力值收敛：NaN、负数、超过 1 的脏数据都不会画到进度条上。 */
internal fun abilityFraction(value: Float): Float = if (value.isNaN()) 0f else value.coerceIn(0f, 1f)

/** 能力百分比（四舍五入）。 */
internal fun abilityPercent(value: Float): Int = (abilityFraction(value) * 100f).roundToInt()

/** 一条本地化文案：键 + 参数；渲染统一走 [Strings.format]，页面里不拼字符串。 */
internal data class PlacementMessage(val key: String, val args: List<Any> = emptyList()) {
    fun text(strings: Strings): String =
        if (args.isEmpty()) strings[key] else strings.format(key, *args.toTypedArray())
}

/** 结果页三段文案：标题、说明、底部主按钮；unitNo 为空时退到只说等级的版本。 */
internal data class PlacementCopy(
    val title: PlacementMessage,
    val subtitle: PlacementMessage,
    val start: PlacementMessage,
)

internal fun placementCopy(outcome: PlacementOutcome): PlacementCopy {
    val level = outcome.level.trim()
    val unit = outcome.unitNo
    return PlacementCopy(
        title = PlacementMessage("exam.placement.title", listOf(level)),
        subtitle = if (unit == null) {
            PlacementMessage("exam.placement.sub_level", listOf(level))
        } else {
            PlacementMessage("exam.placement.sub", listOf(level, unit))
        },
        start = if (unit == null) {
            PlacementMessage("exam.placement.start_level", listOf(level))
        } else {
            PlacementMessage("exam.placement.start", listOf(level, unit))
        },
    )
}

/** 能力条的一行：文案键、0..1 的进度、四舍五入后的百分比。 */
internal data class PlacementAbility(
    val labelKey: String,
    val fraction: Float,
    val percent: Int,
)

/** 能力条的固定顺序与键映射：词汇 / 听力 / 阅读；服务端多给的类别不渲染。 */
private val ABILITY_ROWS = listOf(
    "vocab" to "exam.placement.ability_vocab",
    "listening" to "exam.placement.ability_listening",
    "reading" to "exam.placement.ability_reading",
)

internal fun placementAbilities(outcome: PlacementOutcome): List<PlacementAbility> =
    ABILITY_ROWS.map { (key, labelKey) ->
        val fraction = abilityFraction(outcome.abilities[key] ?: 0f)
        PlacementAbility(labelKey = labelKey, fraction = fraction, percent = abilityPercent(fraction))
    }

/** 接受推荐：把当前课程写成定级结果里的课程。学习 Tab 随设置流自动刷新。 */
internal suspend fun startRecommendedCourse(repos: Repositories, outcome: PlacementOutcome) {
    repos.settings.update { it.copy(currentCourseId = outcome.courseId) }
}
