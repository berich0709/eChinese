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
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.feature.learn.catalog.catalogOutline
import com.echinese.feature.learn.catalog.catalogPoints
import com.echinese.feature.learn.catalog.catalogRepositories
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * V-12 截图 course_lesson：第 4 课《在饭馆》，课文 / 生词已完成，主按钮「继续：语法」。
 * Q-10 截图 course_lesson_dedup：同一课的真实考点同时含 W-杯 与 C-杯，验证词 / 汉字分行且「杯」不重复。
 * 数据用 V-11 的 repos 测试仓库（同一课），只把 5 个环节的 summary 补成 P08 原型的内容。
 */
@OptIn(ExperimentalTestApi::class)
class CourseLessonShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    private fun localized(id: String, en: String, zh: String) =
        LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)

    private val summaries = mapOf(
        SectionKind.DIALOGUE to localized(
            "Dialog 5 kalimat · pahami isinya",
            "5-line dialogue · comprehension",
            "情景对话 5 句 · 理解判断",
        ),
        SectionKind.WORDS to localized(
            "菜单、碗、杯 · pelajari lalu latihan · mencocokkan",
            "Menu, bowl, cup · learn then practice · matching",
            "菜单、碗、杯 · 先学后练 · 配对",
        ),
        SectionKind.GRAMMAR to localized(
            "一 + 量词 + 名词 · 3 soal",
            "One + measure word + noun · 3 questions",
            "一 + 量词 + 名词 · 3 题",
        ),
        SectionKind.PRACTICE to localized(
            "Pilihan ganda · susun aksara · komponen · jiplak · ikuti ucapan",
            "Multiple choice · build characters · components · tracing · speaking",
            "多选 · 组字 · 部件 · 描红 · 跟读",
        ),
        SectionKind.QUIZ to localized(
            "4 soal · masuk skor perkiraan",
            "4 questions · counts toward your estimated score",
            "4 题 · 计入预计分数",
        ),
    )

    private fun outline() = catalogOutline.copy(
        units = catalogOutline.units.map { unit ->
            unit.copy(
                lessons = unit.lessons.map { lesson ->
                    if (lesson.id == "L-3-04") {
                        lesson.copy(
                            sections = SectionKind.ALL.map { kind ->
                                SectionOutline(
                                    kind = kind,
                                    summary = summaries.getValue(kind),
                                    itemCount = 3,
                                    estMinutes = 4,
                                )
                            },
                        )
                    } else {
                        lesson
                    }
                },
            )
        },
    )

    /** 演示内容 L-3-04 的真实新考点：同时有 W-杯 与 C-杯，另有四个独立的字。 */
    private val dedupPointIds = listOf(
        "W-菜单", "W-米饭", "W-面条", "W-杯", "W-碗", "W-服务员", "W-想", "W-要", "W-一共",
        "C-口", "C-喝", "C-吃", "C-茶", "C-杯",
        "G-3-量词-01",
    )

    private val dedupChars = listOf(
        KnowledgePoint.Char(id = "C-口", level = 3, char = "口", pinyin = listOf("kǒu")),
        KnowledgePoint.Char(id = "C-喝", level = 3, char = "喝", pinyin = listOf("hē")),
        KnowledgePoint.Char(id = "C-吃", level = 3, char = "吃", pinyin = listOf("chī")),
        KnowledgePoint.Char(id = "C-茶", level = 3, char = "茶", pinyin = listOf("chá")),
        KnowledgePoint.Char(id = "C-杯", level = 3, char = "杯", pinyin = listOf("bēi")),
    )

    private fun dedupOutline() = outline().let { base ->
        base.copy(
            units = base.units.map { unit ->
                unit.copy(
                    lessons = unit.lessons.map { lesson ->
                        if (lesson.id == "L-3-04") lesson.copy(newPointIds = dedupPointIds) else lesson
                    },
                )
            },
        )
    }

    @Test
    fun courseLesson() {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = catalogRepositories(outline = outline())
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val entry = remember(repos) { CourseLessonEntry(repos) }
                            entry.Content(Route.CourseLessonRoute("hsk3", "L-3-04"), SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText("Dikuasai 2 / 4", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/course_lesson.png")
        }
    }

    @Test
    fun courseLessonDedup() {
        System.setProperty("skiko.data.path", "build/skiko")
        val repos = catalogRepositories(outline = dedupOutline(), points = catalogPoints + dedupChars)
        val strings = Strings(Langs.ID, listOf(LessonPageStrings, DesignStrings))
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            val entry = remember(repos) { CourseLessonEntry(repos) }
                            entry.Content(Route.CourseLessonRoute("hsk3", "L-3-04"), SilentNavigator)
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText("Hanzi", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/course_lesson_dedup.png")
        }
    }
}
