package com.echinese.core.data.study

import com.echinese.core.data.db.withDatabase
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.study.AttemptSource
import com.echinese.core.model.course.SectionKind
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-03：StudyStore 的数据库实现（内存 SQLite 驱动）。
 * 验证 attempt 表的列映射、待上传队列、同步标记、学习数据按 owner 隔离，
 * 以及 LocalStudyRepository 在真实库上的读写。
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
    fun clear只清学习记录_保留设置与断点() = withDatabase { db ->
        val store = DbStudyStore(db)
        store.put(attempt("a", listOf("W-1"), t, true))
        store.put(KEY_GOAL, "{}")
        store.put(scoreKey("2026-11-22"), "{}")
        store.put(KEY_FAVORITES, "[]")
        store.put("settings", "keep")
        store.put("resume:L-3-01", "3")

        store.clear()

        assertTrue(store.all().isEmpty())
        assertNull(store.get(KEY_GOAL))
        assertNull(store.get(scoreKey("2026-11-22")))
        assertNull(store.get(KEY_FAVORITES))
        assertEquals("keep", store.get("settings"))
        assertEquals("3", store.get("resume:L-3-01"))
    }

    /** AU-4：A 的作答 / 目标 / 上传队列，B 看不到；切回 A 还在；清空 A 不删 B。 */
    @Test
    fun 作答与学习kv按账号分开() = withDatabase { db ->
        var owner = "u-a"
        val store = DbStudyStore(db, owner = { owner })
        store.put(attempt("a", listOf("W-1"), t, true))
        store.put(KEY_GOAL, "goal-a")
        assertEquals(listOf("a"), store.all().map { it.id })
        assertEquals("goal-a", store.get(KEY_GOAL))
        // 非游客的学习键落库时带 u/<owner>/ 前缀；attempt 行的 owner 也写账号。
        assertEquals("goal-a", db.kvQueries.get("u/u-a/study.goal").executeAsOneOrNull())
        assertEquals("u-a", db.attemptQueries.all("u-a").executeAsList().single().owner)

        owner = "u-b"
        store.notifyChanged()
        assertTrue(store.all().isEmpty())
        assertTrue(store.pending(10).isEmpty())
        assertNull(store.get(KEY_GOAL))
        store.put(attempt("b", listOf("W-2"), t + 1, false))
        store.put(KEY_GOAL, "goal-b")
        store.markSynced(listOf("b"))
        assertTrue(store.pending(10).isEmpty(), "B 的作答按 B 自己的队列标记")

        owner = "u-a"
        store.notifyChanged()
        assertEquals(listOf("a"), store.all().map { it.id })
        assertEquals("goal-a", store.get(KEY_GOAL))
        assertEquals(listOf("a"), store.pending(10).map { it.id }, "A 的待上传队列不受 B 的标记影响")
        assertEquals("goal-b", db.kvQueries.get("u/u-b/study.goal").executeAsOneOrNull())

        store.clear()
        assertTrue(store.all().isEmpty())
        assertNull(store.get(KEY_GOAL))
        assertEquals("goal-b", db.kvQueries.get("u/u-b/study.goal").executeAsOneOrNull(), "清空 A 不删 B")
        assertEquals(1, db.attemptQueries.count("u-b").executeAsOne())
    }

    /** 游客（未登录 / guest 会话）的数据归 guest，登录账号看不到，退出后仍归游客。 */
    @Test
    fun 游客数据不受账号影响() = withDatabase { db ->
        var owner = LocalOwner.GUEST
        val store = DbStudyStore(db, owner = { owner })
        store.put(attempt("g", listOf("W-9"), t, true))
        store.put(KEY_GOAL, "goal-guest")
        assertEquals("goal-guest", db.kvQueries.get("study.goal").executeAsOneOrNull(), "游客沿用不带前缀的老键")

        owner = "u-a"
        store.notifyChanged()
        assertTrue(store.all().isEmpty())
        assertNull(store.get(KEY_GOAL))

        owner = LocalOwner.GUEST
        store.notifyChanged()
        assertEquals(listOf("g"), store.all().map { it.id })
        assertEquals("goal-guest", store.get(KEY_GOAL))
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

    @Test
    fun P1_13_只有学习键写入才通知_视频位置与设置不通知() = withDatabase { db ->
        val store = DbStudyStore(db)
        var notifications = 0
        store.observe { notifications++ }

        store.put("video.position/video_a", "12000")
        store.put("app.config", "{}")
        store.put("ui.strings.id", "{}")
        store.put(scoreKey("2026-11-21"), "{}")
        assertEquals(0, notifications, "非学习键不通知学习仓库")

        store.put(KEY_GOAL, "{}")
        store.put(KEY_FAVORITES, "[]")
        store.put(KEY_FAMILIAR, "[]")
        store.put(KEY_SECTION_LOG, "[]")
        assertEquals(4, notifications)
    }

    @Test
    fun P1_13_同一事务的多条写入只通知一次() = withDatabase { db ->
        val store = DbStudyStore(db)
        var notifications = 0
        store.observe { notifications++ }

        store.transaction {
            store.put(attempt("a", listOf("W-1"), t, true))
            store.put(attempt("b", listOf("W-2"), t + 1, true))
            store.put(KEY_GOAL, "{}")
            store.put(KEY_FAVORITES, "[]")
        }

        assertEquals(1, notifications, "同一事务的多条写入合并成一次通知")
        assertEquals(2, store.all().size, "事务里的作答都已写入")
        assertEquals("{}", store.get(KEY_GOAL))
    }

    @Test
    fun `REQ-015 DbStudyStore的hasAttempts按owner走count查询`() = withDatabase { db ->
        var owner = LocalOwner.GUEST
        val store = DbStudyStore(db, owner = { owner })

        assertFalse(store.hasAttempts())
        store.put(attempt("g1", listOf("W-1"), t, true))
        assertTrue(store.hasAttempts())

        // 切换 owner：新账号还没有作答，hasAttempts 必须返回 false。
        owner = "u-new"
        assertFalse(store.hasAttempts())
        store.put(attempt("u1", listOf("W-2"), t + 1, false))
        assertTrue(store.hasAttempts())

        // 清空当前账号后回落 false，不影响 guest。
        store.clear()
        assertFalse(store.hasAttempts())
        owner = LocalOwner.GUEST
        assertTrue(store.hasAttempts())
    }
}
