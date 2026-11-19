package com.echinese.feature.learn.lesson

import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LessonEntryTest {
    @Test
    fun 副标题取父单元与节点的中文标题() = runTest {
        val repos = mockRepositories(FakeClock())

        val data = loadLessonEntry(repos, Route.LessonRoute(courseId = "hsk2", nodeId = "u3l3", lessonId = "ls-u3l3"))

        assertEquals("在饭馆 · 点菜", data?.subtitle)
    }

    @Test
    fun 学到的词来自完整课时的词卡() = runTest {
        val repos = mockRepositories(FakeClock())

        val data = loadLessonEntry(repos, Route.LessonRoute(courseId = "hsk2", nodeId = "u3l3", lessonId = "ls-u3l3"))

        assertEquals(listOf("菜单"), data?.learnedWords?.map { it.hanzi })
        assertEquals("càidān", data?.learnedWords?.single()?.pinyin)
    }

    @Test
    fun 节点取不到时不显示副标题() = runTest {
        val repos = mockRepositories(FakeClock())

        val data = loadLessonEntry(repos, Route.LessonRoute(courseId = "hsk2", nodeId = "missing", lessonId = "ls-u3l3"))

        assertNull(data?.subtitle)
    }
}
