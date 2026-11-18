package com.echinese.feature.exam.placement

import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.exam.api.SectionResult
import com.echinese.feature.exam.ExamStrings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * K-09 纯逻辑：分部得分率（含 max = 0）、结果文案键与参数、能力条顺序与百分比，
 * 以及接受推荐后写入 settings.currentCourseId。
 */
class PlacementLogicTest {
    private fun section(id: String, score: Int, max: Int) =
        SectionResult(sectionId = id, score = score, max = max, correct = 0, count = 0)

    @Test
    fun 分部得分率按得分除以满分计算() {
        val rates = sectionScoreRates(
            listOf(
                section("listening", 42, 100),
                section("reading", 0, 100),
                section("writing", 100, 100),
            ),
        )
        assertEquals(0.42f, rates["listening"])
        assertEquals(0f, rates["reading"])
        assertEquals(1f, rates["writing"])
    }

    @Test
    fun 满分为零时得分率为零() {
        val rates = sectionScoreRates(
            listOf(
                section("zero", 30, 0),
                section("negative", 30, -10),
            ),
        )
        assertEquals(0f, rates["zero"])
        assertEquals(0f, rates["negative"])
    }

    @Test
    fun 得分率收敛在零到一之间() {
        val rates = sectionScoreRates(
            listOf(
                section("over", 120, 100),
                section("under", -5, 100),
            ),
        )
        assertEquals(1f, rates["over"])
        assertEquals(0f, rates["under"])
    }

    @Test
    fun 有推荐单元时文案带上等级和单元号() {
        val copy = placementCopy(outcome(unitNo = 3))
        assertEquals("exam.placement.title", copy.title.key)
        assertEquals(listOf<Any>("HSK 2"), copy.title.args)
        assertEquals("exam.placement.sub", copy.subtitle.key)
        assertEquals(listOf<Any>("HSK 2", 3), copy.subtitle.args)
        assertEquals("exam.placement.start", copy.start.key)
        assertEquals(listOf<Any>("HSK 2", 3), copy.start.args)
    }

    @Test
    fun 没有推荐单元时文案只说等级() {
        val copy = placementCopy(outcome(unitNo = null))
        assertEquals("exam.placement.sub_level", copy.subtitle.key)
        assertEquals(listOf<Any>("HSK 2"), copy.subtitle.args)
        assertEquals("exam.placement.start_level", copy.start.key)
        assertEquals(listOf<Any>("HSK 2"), copy.start.args)
    }

    @Test
    fun 中文结果文案由键和参数渲染() {
        val copy = placementCopy(outcome(unitNo = 3))
        val strings = Strings(Langs.ZH, listOf(ExamStrings))
        assertEquals("你的水平大约是 HSK 2", copy.title.text(strings))
        assertEquals(
            "建议从 HSK 2 · 第 3 单元开始，前面的单元会标记为已完成",
            copy.subtitle.text(strings),
        )
        assertEquals("从 HSK 2 · 第 3 单元开始", copy.start.text(strings))
    }

    @Test
    fun 能力条固定按词汇听力阅读排列() {
        val rows = placementAbilities(
            PlacementOutcome(
                level = "HSK 2",
                courseId = "hsk2",
                abilities = mapOf(
                    "reading" to 0.64f,
                    "listening" to 0.58f,
                    "vocab" to 0.70f,
                    "writing" to 0.90f,
                ),
            ),
        )
        assertEquals(
            listOf("exam.placement.ability_vocab", "exam.placement.ability_listening", "exam.placement.ability_reading"),
            rows.map { it.labelKey },
        )
        assertEquals(listOf(70, 58, 64), rows.map { it.percent })
    }

    @Test
    fun 能力缺失按零算且越界值收敛() {
        val rows = placementAbilities(
            PlacementOutcome(
                level = "HSK 1",
                courseId = "hsk1",
                abilities = mapOf(
                    "vocab" to Float.NaN,
                    "listening" to 1.8f,
                    "reading" to -0.2f,
                ),
            ),
        )
        assertEquals(listOf(0, 100, 0), rows.map { it.percent })
        assertEquals(listOf(0f, 1f, 0f), rows.map { it.fraction })

        val missing = placementAbilities(PlacementOutcome(level = "HSK 1", courseId = "hsk1"))
        assertEquals(listOf(0, 0, 0), missing.map { it.percent })
    }

    @Test
    fun 接受推荐后写入当前课程() = runTest {
        val repos = mockRepositories(FakeClock(1_795_600_000_000L))
        assertEquals("hsk2", repos.settings.settings.value.currentCourseId)

        startRecommendedCourse(repos, PlacementOutcome(level = "HSK 3", courseId = "hsk3", unitNo = 1))

        assertEquals("hsk3", repos.settings.settings.value.currentCourseId)
    }

    private fun outcome(unitNo: Int?) = PlacementOutcome(
        level = "HSK 2",
        courseId = "hsk2",
        unitNo = unitNo,
        startNodeId = if (unitNo == null) null else "u${unitNo}l3",
        abilities = mapOf("vocab" to 0.70f, "listening" to 0.58f, "reading" to 0.64f),
    )
}
