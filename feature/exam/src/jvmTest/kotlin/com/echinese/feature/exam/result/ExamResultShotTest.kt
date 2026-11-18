package com.echinese.feature.exam.result

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.ext.Position
import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.exam.api.ExamResult
import com.echinese.engine.exam.api.ItemMark
import com.echinese.engine.exam.api.SectionResult
import com.echinese.engine.exam.api.SheetCell
import com.echinese.feature.exam.ExamStrings
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * K-07 截图：
 * - exam_result：总分 214 / 300，书写分部有题在等老师评分（分数 64*、金色斜纹进度条）；
 * - exam_result_failed：总分 150 / 300，未通过（红色胶囊）。
 * 示例试卷按原型的 45 / 45 / 10 题补齐题号，成绩数据直接构造，不联网。
 */
@OptIn(ExperimentalTestApi::class)
class ExamResultShotTest {
    private val paper: Paper = runBlocking {
        expand(mockRepositories(FakeClock()).papers.paper("pp-hsk4-m1"))
    }

    @Test
    fun examResult() = shot(
        name = "exam_result",
        scores = listOf(78, 72, 64),
        passed = true,
        pendingLast = true,
    )

    @Test
    fun examResultFailed() = shot(
        name = "exam_result_failed",
        scores = listOf(60, 50, 40),
        passed = false,
        pendingLast = false,
    )

    private fun shot(name: String, scores: List<Int>, passed: Boolean, pendingLast: Boolean) {
        val cells = sheet(paper)
        val result = result(paper, scores, passed, pendingLast, cells)
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("jade"),
                        strings = Strings(Langs.ID, listOf(ExamStrings, DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        ExamResultScreen(
                            result = result,
                            paper = paper,
                            sheet = cells,
                            onBack = {},
                        )
                    }
                }
            }
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }

    /** 示例试卷只有 5 题；按原型的 45 / 45 / 10 补齐题号，保留原题内容和 id 规律。 */
    private fun expand(base: Paper): Paper {
        val counts = listOf(45, 45, 10)
        var next = 1
        return base.copy(
            sections = base.sections.mapIndexed { sectionIndex, section ->
                val template = section.groups.first().items
                val count = counts.getOrElse(sectionIndex) { template.size }
                val items = List(count) { template[it % template.size].copy(id = "pq${next++}") }
                section.copy(groups = listOf(section.groups.first().copy(id = "g$sectionIndex", items = items)))
            },
        )
    }

    private fun sheet(paper: Paper): List<SheetCell> {
        var number = 1
        return paper.sections.flatMapIndexed { sectionIndex, section ->
            section.groups.flatMapIndexed { groupIndex, group ->
                group.items.mapIndexed { itemIndex, item ->
                    SheetCell(
                        itemId = item.id,
                        number = number++,
                        position = Position(sectionIndex, groupIndex, itemIndex),
                        mark = ItemMark.Answered,
                    )
                }
            }
        }
    }

    private fun result(
        paper: Paper,
        scores: List<Int>,
        passed: Boolean,
        pendingLast: Boolean,
        cells: List<SheetCell>,
    ): ExamResult {
        val pendingIds = if (pendingLast) {
            cells.filter { it.position.section == paper.sections.lastIndex }.map { it.itemId }
        } else {
            emptyList()
        }
        val pending = pendingIds.toSet()
        val wrong = setOf(3, 8, 14, 22, 27, 31, 40, 52, 61, 73)
        val items = cells.associate { cell ->
            cell.itemId to when {
                cell.itemId in pending -> ScoreResult.Pending(Grader.Teacher)
                cell.number in wrong -> ScoreResult.Graded(0.0)
                else -> ScoreResult.Graded(1.0)
            }
        }
        val sections = paper.sections.mapIndexed { index, section ->
            SectionResult(
                sectionId = section.id,
                score = scores[index],
                max = paper.scoring.sectionMax[section.id] ?: 0,
                correct = 0,
                count = cells.count { it.position.section == index },
            )
        }
        return ExamResult(
            paperId = paper.id,
            total = scores.sum(),
            totalMax = paper.scoring.totalMax,
            passed = passed,
            sections = sections,
            items = items,
            pendingItemIds = pendingIds,
            durationSec = 98 * 60,
        )
    }
}
