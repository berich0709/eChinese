package com.echinese.feature.classroom

import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.account.Session
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 仓库到界面状态的拼装：第一个班、考试/作业/通知，以及无班级空态。 */
class ClassModelTest {
    private val clock = FakeClock(1_795_576_800_000L)

    @Test
    fun `读取第一个班及其考试作业通知`() = runTest {
        val state = ClassModel(mockRepositories(clock), clock).state.first()
        assertTrue(state.loaded)
        assertEquals("c-jaya-hsk4", state.classInfo?.id)
        assertEquals(1, state.exams.size)
        assertEquals(3, state.assignments.size)
        assertEquals(1, state.notices.size)
        assertEquals(clock.nowMs(), state.nowMs)
    }

    @Test
    fun `班级Tab只对机构学员显示`() {
        val tab = ClassTab(mockRepositories(clock), clock)
        assertFalse(tab.visible(null))
        assertFalse(tab.visible(Session("u-1")))
        assertTrue(tab.visible(Session("u-1", orgIds = listOf("org-jaya"))))
    }

    @Test
    fun `没有加入班级时是空态`() = runTest {
        val state = ClassModel(mockRepositories(clock, joinedClass = false), clock).state.first()
        assertTrue(state.loaded)
        assertNull(state.classInfo)
        assertTrue(state.exams.isEmpty())
        assertTrue(state.assignments.isEmpty())
        assertTrue(state.notices.isEmpty())
    }
}
