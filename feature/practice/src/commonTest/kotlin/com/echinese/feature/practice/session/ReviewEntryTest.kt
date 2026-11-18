package com.echinese.feature.practice.session

import com.echinese.core.data.api.LearningRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.content.Lesson
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReviewEntryTest {
    @Test
    fun 服务端返回空课时时走空态() = runTest {
        val base = mockRepositories(FakeClock())
        val empty = object : LearningRepository by base.learning {
            override suspend fun practiceLesson(source: String): Lesson = Lesson("practice-$source")
        }

        val lesson = loadReviewLesson(base.copy(learning = empty), "due")

        assertTrue(lesson != null && reviewIsEmpty(lesson))
    }

    @Test
    fun 取课时失败时返回空而不是崩溃() = runTest {
        val base = mockRepositories(FakeClock())
        val failing = object : LearningRepository by base.learning {
            override suspend fun practiceLesson(source: String): Lesson = error("network")
        }

        assertNull(loadReviewLesson(base.copy(learning = failing), "wrong"))
    }
}
