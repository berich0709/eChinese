package com.echinese.shell

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.course.PlayIds
import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 「重启」= 用同一个数据库再建一个 AppGraph：设置、学习记录、内容缓存都还在。 */
class PersistenceTest {
    private val graphs = GraphScope()

    @AfterTest
    fun closeGraphs() = graphs.closeAll()

    @Test
    fun settingsAndStudyRecordsSurviveRestart() = runBlocking {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)

        val first = graphs.track(AppGraph(fakePlatform(), driver = driver))
        first.repos.settings.update { it.copy(uiLang = "zh", skinId = "sky") }
        // 引擎事件 → AttemptRecorder → attempt 表（W-05 起学习记录是唯一落点）。
        first.repos.events.record(
            LearningEvent(
                id = "ev-1",
                atMs = 1_000,
                kind = "answer",
                context = EventContext("lesson", PlayIds.lesson("L-3-04")),
                itemId = "it-3-04-01",
                knowledge = listOf("W-1"),
                result = ScoreResult.Graded(score = 1.0),
            ),
        )

        val second = graphs.track(AppGraph(fakePlatform(), driver = driver))
        assertEquals("zh", second.repos.settings.settings.value.uiLang)
        assertEquals("sky", second.repos.settings.settings.value.skinId)
        val attempt = assertNotNull(second.db?.attemptQueries?.all("guest")?.executeAsList()?.singleOrNull(), "作答已落库")
        assertEquals("ev-1", attempt.id)
        assertEquals("it-3-04-01", attempt.itemId)
    }

    /** 内容缓存：第一次打开课时后写入 content_blob，「重启」后仍能读到同一份内容。 */
    @Test
    fun lessonCachedAfterFirstOpen() = runBlocking {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val first = graphs.track(AppGraph(fakePlatform(), driver = driver))
        val playId = PlayIds.lesson("L-3-04")
        val lesson = assertNotNull(first.repos.play.lesson(playId))
        val second = graphs.track(AppGraph(fakePlatform(), driver = driver))
        assertTrue(
            second.db!!.contentBlobQueries.byKind("v2_lesson").executeAsList().isNotEmpty(),
            "课时已写入内容缓存",
        )
        assertEquals(lesson.steps.size, assertNotNull(second.repos.play.lesson(playId)).steps.size)
    }
}
