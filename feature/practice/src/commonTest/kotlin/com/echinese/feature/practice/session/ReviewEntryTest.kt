package com.echinese.feature.practice.session

import com.echinese.core.data.api.PlayRepository
import com.echinese.core.data.study.ReviewItemSource
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Paper
import com.echinese.core.model.course.PlayIds
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewEntryTest {
    @Test
    fun 没有可复习的题时走空态() = runTest {
        val play = RecordingPlay()

        val lesson = loadReviewLesson(play, FixedReviewItems(emptyList()), "due")

        assertTrue(lesson != null && reviewIsEmpty(lesson))
        assertNull(play.requested)
    }

    @Test
    fun 先算题再按题组播放id取课时() = runTest {
        val play = RecordingPlay(Lesson(id = "played"))
        val ids = listOf("it-1", "it-2")

        val lesson = loadReviewLesson(play, FixedReviewItems(ids), "wrong")

        assertEquals("played", lesson?.id)
        assertEquals(PlayIds.items("review:wrong", ids), play.requested)
    }

    @Test
    fun 取题失败时返回空而不是崩溃() = runTest {
        val play = RecordingPlay()

        assertNull(loadReviewLesson(play, FixedReviewItems(emptyList(), fail = true), "due"))
        assertNull(play.requested)
    }

    @Test
    fun 取课时失败或取不到时返回空() = runTest {
        val failing = RecordingPlay(fail = true)
        assertNull(loadReviewLesson(failing, FixedReviewItems(listOf("it-1")), "due"))

        val missing = RecordingPlay(lesson = null)
        assertNull(loadReviewLesson(missing, FixedReviewItems(listOf("it-1")), "due"))
    }
}

private class FixedReviewItems(
    private val ids: List<String>,
    private val fail: Boolean = false,
) : ReviewItemSource {
    override suspend fun itemIds(source: String): List<String> {
        if (fail) error("review items failed")
        return ids
    }
}

private class RecordingPlay(
    private val lesson: Lesson? = Lesson(id = "unused"),
    private val fail: Boolean = false,
) : PlayRepository {
    var requested: String? = null
        private set

    override suspend fun lesson(playId: String): Lesson? {
        requested = playId
        if (fail) error("play failed")
        return lesson
    }

    override suspend fun paper(paperId: String): Paper? = null
}
