package com.echinese.feature.learn.lessonpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.feature.learn.catalog.catalogRepositories
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * 12-18 真机回归 ② 截图 course_lesson_backend_points：后端课《我是学生》的 6 个生词由内容层
 * 从课程字词快照按大纲 entries（newPointIds）组出来，课页只认考纲返回的考点：
 * 列出「是、学生、老师、中国、汉语、学习」6 个词，不再出现「掌握 0 / 6」与「本课暂无考点」同时显示。
 */
@OptIn(ExperimentalTestApi::class)
class CourseLessonBackendPointsShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    private fun text(zh: String) = LocalizedText.of(Langs.ID to zh, Langs.EN to zh, Langs.ZH to zh)

    /** 后端 HSK 1 第 4 课《我是学生》的 6 个生词（义项 id + 汉字 + 拼音）。 */
    private val words = listOf(
        Triple("kp_shi000000001", "是", "shì"),
        Triple("kp_xuesheng0001", "学生", "xuésheng"),
        Triple("kp_laoshi000001", "老师", "lǎoshī"),
        Triple("kp_zhongguo0001", "中国", "Zhōngguó"),
        Triple("kp_hanyu0000001", "汉语", "Hànyǔ"),
        Triple("kp_xuexi0000001", "学习", "xuéxí"),
    )

    private fun outline(): CourseOutline = CourseOutline(
        id = "cr_h1",
        level = 1,
        units = listOf(
            CourseUnit(
                id = "un_h1u200000000",
                order = 1,
                title = text("第二单元 · 自我介绍"),
                lessons = listOf(
                    LessonOutline(
                        id = "ls_h1l400000000",
                        order = 4,
                        title = text("我是学生"),
                        scene = text("在教室里介绍自己。"),
                        estMinutes = 12,
                        newPointIds = words.map { it.first },
                        sections = listOf(
                            SectionOutline(
                                kind = "se_h1l4s1000000",
                                summary = text("学一学"),
                                itemCount = 2,
                                estMinutes = 4,
                            ),
                            SectionOutline(
                                kind = "se_h1l4s2000000",
                                summary = text("练一练"),
                                itemCount = 2,
                                estMinutes = 8,
                            ),
                        ),
                    ),
                ),
            ),
        ),
    )

    /** 内容层从字词快照组出来的 6 个考点（syllabus.pointsByIds 的返回）。 */
    private fun points(): List<KnowledgePoint> = words.map { (id, hanzi, pinyin) ->
        KnowledgePoint.Word(id = id, level = 1, hanzi = hanzi, pinyin = pinyin)
    }

    @Test
    fun courseLessonBackendPoints() {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = catalogRepositories(
            course = CourseSummary(id = "cr_h1", level = 1, title = text("HSK 1 · 问候与自我介绍")),
            outline = outline(),
            progress = emptyList(),
            states = emptyMap(),
            points = points(),
        )
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))
        val wordsMeta = strings.format("learn.lessonpage.meta_words", 12, 6)
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val entry = remember(repos) { CourseLessonEntry(repos) }
                            entry.Content(Route.CourseLessonRoute("cr_h1", "ls_h1l400000000"), SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(wordsMeta, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(
                onAllNodesWithText("Dikuasai", substring = true).fetchSemanticsNodes().isEmpty(),
                "后端课查不到任何掌握状态时不再显示「掌握 x / y」",
            )
            for (label in listOf("是 shì", "学生 xuésheng", "老师 lǎoshī", "中国 Zhōngguó", "汉语 Hànyǔ", "学习 xuéxí")) {
                assertTrue(
                    onAllNodesWithText(label, substring = true).fetchSemanticsNodes().isNotEmpty(),
                    "本课学什么应列出「$label」",
                )
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/course_lesson_backend_points.png")
        }
    }
}
