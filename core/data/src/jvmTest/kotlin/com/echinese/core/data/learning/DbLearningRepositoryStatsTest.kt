package com.echinese.core.data.learning

import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.withDatabase
import com.echinese.core.data.mock.MockLearningRepository
import com.echinese.core.data.mock.MockSyncApi
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** DbLearningRepository 的统计流：事件落库后经 SQLDelight 查询通知刷新，同一课程复用同一条 StateFlow。 */
class DbLearningRepositoryStatsTest {
    private val now = 1_800_000_000_000L

    @Test
    fun 记一条complete后快照今日XP增加() = runTest {
        withDatabase { db ->
            val clock = FakeClock(now)
            val repo = repository(db, clock)

            // 普通 Mock 的 base 是原型快照（xpToday = 30），但今日数字只从本机事件算，初始为 0。
            assertEquals(0, repo.progress("hsk2").value.xpToday)

            repo.record(
                completeEvent(id = "e-1", atMs = now, xp = 30, durationMs = 60_000),
            )
            advanceTimeBy(500)
            runCurrent()

            val snapshot = repo.progress("hsk2").value
            assertEquals(30, snapshot.xpToday)
            assertEquals(2340 + 30, snapshot.xpTotal)
            assertEquals(1, snapshot.minutesToday)
            assertEquals(18 * 60 + 1, snapshot.studyMinutesTotal)
        }
    }

    @Test
    fun 同一课程复用同一条进度流() = runTest {
        withDatabase { db ->
            val repo = repository(db, FakeClock(now))

            assertSame(repo.progress("hsk2"), repo.progress("hsk2"))
            assertNotSame(repo.progress("hsk2"), repo.progress("hsk1"))
        }
    }

    @Test
    fun 别的课程的事件不影响本课程统计() = runTest {
        withDatabase { db ->
            val clock = FakeClock(now)
            val repo = repository(db, clock)
            val before = repo.progress("hsk2").value

            repo.record(completeEvent(id = "other", atMs = now, xp = 40, courseId = "hsk1"))
            advanceTimeBy(500)
            runCurrent()

            val after = repo.progress("hsk2").value
            assertEquals(before.xpTotal, after.xpTotal)
            assertEquals(0, after.xpToday)
        }
    }

    private fun TestScope.repository(db: EchineseDb, clock: FakeClock) = DbLearningRepository(
        db = db,
        api = MockSyncApi(),
        online = MutableStateFlow(false),
        scope = backgroundScope,
        delegate = MockLearningRepository(),
        clock = clock,
        zone = TimeZone.UTC,
    )

    private fun completeEvent(id: String, atMs: Long, xp: Int, durationMs: Long = 0, courseId: String = "hsk2") =
        LearningEvent(
            id = id,
            atMs = atMs,
            kind = "complete",
            context = EventContext("lesson", "ls-u3l3", courseId),
            durationMs = durationMs,
            extra = buildJsonObject { put("xp", xp.toString()) },
        )
}
