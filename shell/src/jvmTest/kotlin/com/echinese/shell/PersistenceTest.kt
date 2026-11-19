package com.echinese.shell

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 「重启」= 用同一个数据库再建一个 AppGraph：设置和学习事件都还在。 */
class PersistenceTest {
    @Test
    fun settingsAndEventsSurviveRestart() = runBlocking {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)

        val first = AppGraph(fakePlatform(), driver = driver)
        first.repos.settings.update { it.copy(uiLang = "zh", skinId = "sky") }
        first.repos.learning.record(LearningEvent("ev-1", 1_000, "answer", EventContext("lesson", "ls-u3l3")))

        val second = AppGraph(fakePlatform(), driver = driver)
        assertEquals("zh", second.repos.settings.settings.value.uiLang)
        assertEquals("sky", second.repos.settings.settings.value.skinId)
        assertTrue(second.db!!.learningEventQueries.get("ev-1").executeAsOneOrNull() != null, "学习事件已落库")
    }

    /** 内容缓存：第一次打开课时后写入缓存，「重启」后仍能读到。 */
    @Test
    fun lessonCachedAfterFirstOpen() = runBlocking {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val first = AppGraph(fakePlatform(), driver = driver)
        val lesson = first.repos.courses.lesson("ls-u3l3")
        val second = AppGraph(fakePlatform(), driver = driver)
        assertTrue(second.db!!.contentBlobQueries.byKind("lesson").executeAsList().isNotEmpty(), "课时已写入缓存")
        assertEquals(lesson.steps.size, second.repos.courses.lesson("ls-u3l3").steps.size)
    }
}
