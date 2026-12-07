package com.echinese.core.data.study

import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * AU-4：本机学习数据按 owner 分开。
 *
 * 覆盖内存存储 + 学习仓库的读层：A 的作答 / 目标 B 看不到，切回 A 还在；游客数据不受账号影响；
 * 换 owner 后 AttemptRecorder 的内存播放统计作废，不会把 A 的环节完成写到 B 头上。
 */
class StudyStoreOwnerTest {

    private val t = 1_000_000_000_000L

    @Test
    fun 切换账号后看不到另一个账号的作答与目标() = runTest {
        var owner = "u-a"
        val store = MemoryStudyStore(owner = { owner })
        val repo = repository(store)

        val goalA = Goal(level = 3, purposes = listOf(Purpose.EXAM), dailyMinutes = 15)
        repo.setGoal(goalA)
        repo.record(listOf(attempt("a", listOf("W-1"), t, true)))

        assertEquals(goalA, repo.goal().value)
        assertEquals(listOf("a"), store.all().map { it.id })
        assertEquals(1, repo.knowledgeStates().first().size)

        owner = "u-b"
        store.notifyChanged()
        assertNull(repo.goal().value, "B 看不到 A 的目标")
        assertTrue(store.all().isEmpty(), "B 看不到 A 的作答")
        assertTrue(repo.knowledgeStates().first().isEmpty())
        assertFalse(repo.hasAttempts().first())

        val goalB = Goal(level = 1, purposes = listOf(Purpose.DAILY))
        repo.setGoal(goalB)
        repo.record(listOf(attempt("b", listOf("W-2"), t + 1, true)))

        owner = "u-a"
        store.notifyChanged()
        assertEquals(goalA, repo.goal().value, "切回 A 目标还在")
        assertEquals(listOf("a"), store.all().map { it.id }, "切回 A 作答还在")
        assertEquals(listOf("a"), store.pending(10).map { it.id })
        assertEquals(1, repo.knowledgeStates().first().size)

        owner = "u-b"
        store.notifyChanged()
        assertEquals(goalB, repo.goal().value, "B 的目标也没被 A 覆盖")
        assertEquals(listOf("b"), store.all().map { it.id })
    }

    @Test
    fun 游客数据不受账号影响() = runTest {
        var owner = LocalOwner.GUEST
        val store = MemoryStudyStore(owner = { owner })
        val repo = repository(store)
        repo.record(listOf(attempt("g", listOf("W-9"), t, true)))
        repo.setGoal(Goal(level = 2))

        owner = "u-a"
        store.notifyChanged()
        assertTrue(store.all().isEmpty(), "登录账号看不到游客作答")
        assertNull(repo.goal().value, "登录账号看不到游客目标")

        owner = LocalOwner.GUEST
        store.notifyChanged()
        assertEquals(listOf("g"), store.all().map { it.id }, "退出后游客进度还在")
        assertEquals(Goal(level = 2), repo.goal().value)
    }

    @Test
    fun 清空只清当前账号() = runTest {
        var owner = "u-a"
        val store = MemoryStudyStore(owner = { owner })
        val repo = repository(store)
        repo.setGoal(Goal(level = 3))
        repo.record(listOf(attempt("a", listOf("W-1"), t, true)))

        owner = "u-b"
        store.notifyChanged()
        repo.setGoal(Goal(level = 1))
        repo.record(listOf(attempt("b", listOf("W-2"), t + 1, true)))

        owner = "u-a"
        store.notifyChanged()
        store.clear()
        assertTrue(store.all().isEmpty())
        assertNull(store.get(KEY_GOAL))

        owner = "u-b"
        store.notifyChanged()
        assertEquals(listOf("b"), store.all().map { it.id }, "清空 A 不删 B")
        assertEquals(Goal(level = 1), repo.goal().value)
    }

    @Test
    fun 换账号后播放统计不作废到新账号() = runTest {
        var owner = "u-a"
        val store = MemoryStudyStore(owner = { owner })
        val repo = repository(store)
        val recorder = AttemptRecorder(repo, FakeClock(t), owner = { owner })

        recorder.record(
            LearningEvent(
                id = "ev-a",
                atMs = t,
                kind = "answer",
                context = EventContext("lesson", PlayIds.lesson("L-3-04")),
                itemId = "item-1",
                knowledge = listOf("W-1"),
                result = ScoreResult.Graded(score = 1.0),
                extra = buildJsonObject { put("section", "quiz") },
            ),
        )
        assertEquals(listOf("ev-a"), store.all().map { it.id })

        // A 的播放还没结束就换了账号：B 收到 complete，不能把 A 的环节正确率结算到 B。
        owner = "u-b"
        store.notifyChanged()
        recorder.record(
            LearningEvent(
                id = "ev-b-complete",
                atMs = t + 1,
                kind = "complete",
                context = EventContext("lesson", PlayIds.lesson("L-3-04")),
            ),
        )
        assertTrue(store.all().isEmpty(), "B 没有作答")
        assertNull(store.get(lessonProgressKey("L-3-04")), "A 的播放统计不能结算到 B")

        owner = "u-a"
        store.notifyChanged()
        assertEquals(listOf("ev-a"), store.all().map { it.id }, "A 的作答还在")
    }

    private fun repository(store: StudyStore): LocalStudyRepository = LocalStudyRepository(
        store,
        FakeCourses(mapOf(TEST_COURSE_ID to testOutline(TEST_COURSE_ID, listOf("L-3-04")))),
        testSyllabus(),
        FakeClock(t),
        TimeZone.UTC,
    )
}
