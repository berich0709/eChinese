package com.echinese.feature.learn.lessonpage

import com.echinese.core.data.api.LessonResume
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.course.SectionOutline
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.data.mock.MockResumeStore
import com.echinese.feature.learn.catalog.catalogRepositories
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 12-18 真机回归 ③：课时详情页用 repos.resume 读整课断点；
 * 有断点时主按钮「从第 N 题继续」+ 次按钮「从头再上一遍」，从头再上要先清断点再进课。
 */
class CourseLessonResumeTest {
    private fun text(zh: String) = LocalizedText.of(Langs.ID to zh, Langs.EN to zh, Langs.ZH to zh)

    private val lesson = LessonOutline(
        id = "L-3-04",
        order = 4,
        title = text("在饭馆"),
        estMinutes = 20,
        sections = SectionKind.ALL.map { kind ->
            SectionOutline(kind = kind, summary = text("summary-$kind"), itemCount = 3, estMinutes = 4)
        },
    )

    private fun strings(lang: LangCode) = Strings(lang, listOf(LessonPageStrings, DesignStrings))

    @Test
    fun 有断点的已学完课主按钮从第N题继续() {
        val state = courseLessonState(
            lesson = lesson,
            progress = LessonProgress(lessonId = lesson.id, sectionsDone = SectionKind.ALL, state = LessonStatus.DONE),
            states = emptyMap(),
            points = emptyList(),
            resumeStep = 4,
        )

        assertEquals(CourseLessonAction(CourseLessonActionKind.Resume, step = 5), state.action)
        assertEquals("Lanjut dari soal 5", primaryLabel(state.action, strings(Langs.ID)))
        assertEquals("从第 5 题继续", primaryLabel(state.action, strings(Langs.ZH)))
    }

    @Test
    fun 没有断点的已学完课仍是从头再上一遍() {
        val state = courseLessonState(
            lesson = lesson,
            progress = LessonProgress(lessonId = lesson.id, sectionsDone = SectionKind.ALL, state = LessonStatus.DONE),
            states = emptyMap(),
            points = emptyList(),
        )

        assertEquals(CourseLessonAction(CourseLessonActionKind.Replay), state.action)
    }

    @Test
    fun 断点在第0题时按开始上课而不是从第1题继续() {
        val state = courseLessonState(
            lesson = lesson,
            progress = null,
            states = emptyMap(),
            points = emptyList(),
            resumeStep = 0,
        )

        assertEquals(CourseLessonAction(CourseLessonActionKind.Start), state.action)
        assertEquals("Mulai belajar", primaryLabel(state.action, strings(Langs.ID)))
        assertEquals("开始学习", primaryLabel(state.action, strings(Langs.ZH)))
    }

    @Test
    fun 已学完课断点在第0题时按从头再上一遍() {
        val state = courseLessonState(
            lesson = lesson,
            progress = LessonProgress(lessonId = lesson.id, sectionsDone = SectionKind.ALL, state = LessonStatus.DONE),
            states = emptyMap(),
            points = emptyList(),
            resumeStep = 0,
        )

        assertEquals(CourseLessonAction(CourseLessonActionKind.Replay), state.action)
    }

    @Test
    fun 详情页用reposresume读出整课断点() = runTest {
        val store = MockResumeStore().apply { save(PlayIds.lesson("L-3-04"), 4, "{}") }
        val repos = catalogRepositories(
            progress = listOf(
                LessonProgress(lessonId = "L-3-04", sectionsDone = SectionKind.ALL, state = LessonStatus.DONE),
            ),
        ).copy(resume = store)

        val state = CourseLessonModel(repos, "hsk3", "L-3-04").state.first()

        assertEquals(CourseLessonAction(CourseLessonActionKind.Resume, step = 5), state.action)
    }

    @Test
    fun 从头再上一遍先清整课断点再进课() = runTest {
        val events = mutableListOf<String>()
        var clearedId: String? = null
        val store = object : LessonResumeStore {
            override suspend fun save(lessonId: String, stepIndex: Int, statsJson: String) = Unit
            override suspend fun load(lessonId: String): LessonResume? = LessonResume(lessonId, 4, "{}")
            override suspend fun clear(lessonId: String) {
                events += "clear"
                clearedId = lessonId
            }
        }
        var entered: Route? = null
        val nav = object : Navigator {
            override fun go(route: Route) {
                events += "go"
                entered = route
            }

            override fun back() = Unit
            override fun switchTab(tab: String) = Unit
        }
        val repos = catalogRepositories().copy(resume = store)

        enterLessonFromHead(repos, "hsk3", "L-3-04", nav)

        assertEquals(listOf("clear", "go"), events)
        assertEquals(PlayIds.lesson("L-3-04"), clearedId)
        assertEquals(Route.LessonRoute("hsk3", PlayIds.NODE, PlayIds.lesson("L-3-04")), entered)
    }
}
