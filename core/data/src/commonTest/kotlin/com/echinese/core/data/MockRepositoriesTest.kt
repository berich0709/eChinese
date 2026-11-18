package com.echinese.core.data

import com.echinese.core.data.api.JoinResult
import com.echinese.core.data.api.RedeemResult
import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MockRepositoriesTest {
    private val repos = mockRepositories(FakeClock())

    @Test fun 课程与课时() = runTest {
        assertEquals(7, repos.courses.courses("hsk").first().count { it.kind == "main" })
        assertEquals(14, repos.courses.lesson("ls-u3l3").steps.size)
        assertEquals(4, repos.courses.lesson("ls-u3l1").steps.size)
        val tree = repos.courses.tree("hsk2").first()
        assertEquals(NodeState.Available, tree.stateOf("u3l3"))
    }

    @Test fun 完成课时后乐观解锁下一节() = runTest {
        val courses = repos.courses
        courses.completeNode("hsk2", "u3l3", 3)
        val tree = courses.tree("hsk2").first()
        assertEquals(NodeState.Done(3), tree.stateOf("u3l3"))
        assertEquals(NodeState.Available, tree.stateOf("u3l4"))
        // 星级只升不降
        courses.completeNode("hsk2", "u3l1", 1)
        assertEquals(NodeState.Done(3), courses.tree("hsk2").first().stateOf("u3l1"))
    }

    @Test fun 点字查词() = runTest {
        val e = assertNotNull(repos.dictionary.lookup("茶"))
        assertEquals("chá", e.pinyin)
        assertEquals(3, e.words.size)
        assertNull(repos.dictionary.lookup("龘"))
    }

    @Test fun 成绩回写试卷列表() = runTest {
        repos.papers.recordResult("pp-hsk4-m2", 190, true)
        val p = repos.papers.papers("hsk", "HSK 4").first().first { it.id == "pp-hsk4-m2" }
        assertEquals(190, p.lastScore)
        assertEquals(3, repos.papers.paper("pp-hsk4-m1").sections.size)
    }

    @Test fun 兑换码与加入班级() = runTest {
        assertIs<RedeemResult.Success>(repos.entitlements.redeem("hsk4-mock-2026"))
        assertIs<RedeemResult.Failed>(repos.entitlements.redeem("NOPE"))
        assertEquals(1, repos.entitlements.entitlements.value.size)
        assertIs<JoinResult.Joined>(repos.classes.join("JAYA-HSK4-2711"))
        assertEquals(3, repos.classes.assignments("c-jaya-hsk4").first().size)
    }

    @Test fun 学习事件累计XP与错题() = runTest {
        val before = repos.learning.progress("hsk2").value.xpTotal
        fun ev(id: String, ok: Boolean) = LearningEvent(id, 0, "answer", EventContext("lesson", "ls-u3l3"), itemId = "it-$id", result = ScoreResult.Graded(if (ok) 1.0 else 0.0))
        repos.learning.record(ev("1", true))
        repos.learning.record(ev("2", false))
        assertEquals(before + 10, repos.learning.progress("hsk2").value.xpTotal)
        assertEquals("it-2", repos.learning.wrongBook().first().last().itemId)
        assertEquals(10, repos.learning.wrongBook().first().size)
    }

    @Test fun 游客会话() = runTest {
        assertTrue(repos.account.startGuest().guest)
    }

    @Test fun 练习课时按来源编排且不为空() = runTest {
        for (source in listOf("due", "wrong", "words", "tone", "listening", "hanzi")) {
            val lesson = repos.learning.practiceLesson(source)
            assertTrue(lesson.steps.isNotEmpty(), source)
            assertEquals("practice-$source", lesson.id)
        }
    }

    @Test fun 成绩回写后预估分随之更新() = runTest {
        val papers = repos.papers
        assertEquals(214, papers.predictedScore("HSK 4").first())
        papers.recordResult("pp-hsk4-m2", 230, true)
        assertEquals(230, papers.predictedScore("HSK 4").first())
    }

    @Test fun 加入班级后会话带上机构() = runTest {
        val fresh = mockRepositories(FakeClock(), joinedClass = false)
        assertEquals(null, fresh.account.session.value)
        assertTrue(fresh.classes.join("jaya-hsk4-2711") is JoinResult.Joined)
        assertEquals(listOf("org-jaya"), fresh.account.session.value?.orgIds)
    }
}
