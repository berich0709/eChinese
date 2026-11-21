package com.echinese.core.data.study

import com.echinese.core.data.db.withDatabase
import com.echinese.core.model.v2.AttemptSource
import com.echinese.core.model.v2.SectionKind
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * V-03：StudyStore 的数据库实现（内存 SQLite 驱动）。
 * 验证 attempt 表的列映射、待上传队列、同步标记，以及 LocalStudyRepository 在真实库上的读写。
 */
class DbStudyStoreTest {

    private val t = 1_000_000_000_000L

    @Test
    fun attempt按时间读回_待传与标记同步() = withDatabase { db ->
        val store = DbStudyStore(db)
        // 乱序写入，读回按 atMs 升序；重复写入同 id 被忽略。
        store.put(attempt("b", listOf("W-2"), t + 1, false))
        store.put(attempt("a", listOf("W-1", "G-1"), t, true))
        store.put(attempt("c", listOf("W-3"), t + 2, null))
        store.put(attempt("b", listOf("W-2"), t + 1, false))

        assertEquals(listOf("a", "b", "c"), store.all().map { it.id })
        val first = store.all().first()
        assertEquals(listOf("W-1", "G-1"), first.pointIds)
        assertEquals(true, first.correct)
        assertEquals(AttemptSource.LESSON, first.context.source)
        assertEquals("L-3-04", first.context.id)
        assertEquals("item-a", first.itemId)
        assertNull(store.all().last().correct)

        assertEquals(listOf("a", "b", "c"), store.pending(10).map { it.id })
        assertEquals(listOf("a", "b"), store.pending(2).map { it.id })
        store.markSynced(listOf("a", "b"))
        assertEquals(listOf("c"), store.pending(10).map { it.id })
        // 标记同步不影响全量读取。
        assertEquals(listOf("a", "b", "c"), store.all().map { it.id })
        // since 含边界。
        assertEquals(listOf("b", "c"), store.since(t + 1).map { it.id })
    }

    @Test
    fun kv写入读取() = withDatabase { db ->
        val store = DbStudyStore(db)
        assertNull(store.get("study.goal"))
        store.put("study.goal", "{}")
        assertEquals("{}", store.get("study.goal"))
    }

    @Test
    fun 仓库在真实数据库上记录作答和课进度() = runTest {
        withDatabase { db ->
            val store = DbStudyStore(db)
            val repo = LocalStudyRepository(
                store,
                FakeCourses(mapOf("course-hsk3" to testOutline("course-hsk3", listOf("L-3-04")))),
                testSyllabus(),
                FakeClock(t),
                TimeZone.UTC,
            )

            val states = repo.record(listOf(attempt("a", listOf("W-1", "G-1"), t, true)))
            assertEquals(listOf("W-1", "G-1"), states.map { it.pointId })
            assertEquals(1, store.all().size)

            repo.completeSection("L-3-04", SectionKind.QUIZ, 1.0)
            val progress = repo.lessonProgress("course-hsk3").first().single()
            assertEquals(3, progress.stars)
            assertEquals(listOf(SectionKind.QUIZ), progress.sectionsDone)
        }
    }
}
