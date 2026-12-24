package com.echinese.shell.tabs

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.ext.Navigator
import com.echinese.shell.nav.NavState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TabPlanTest {
    private val orgStudent = Session("u-1", orgIds = listOf("org-jaya"))
    private val personalStudent = Session("u-2")

    private val registered = listOf(
        FakeTab("learn"),
        FakeTab("ai"),
        FakeTab("practice"),
        FakeTab("exam"),
        FakeTab("class") { it?.orgIds?.isNotEmpty() == true },
        FakeTab("me"),
    )

    private fun types(tabs: List<TabEntry>): List<String> = tabs.map { it.type }

    @Test
    fun `默认配置是首页 课程 考试 我的四栏`() {
        val config = AppConfig().tabs
        val expected = listOf("learn", "courses", "exam", "me")
        val withNewTabs = registered + FakeTab("courses") + FakeTab("review")

        assertEquals(expected, types(planTabs(withNewTabs, config, orgStudent)))
        assertEquals(expected, types(planTabs(withNewTabs, config, personalStudent)))
        assertEquals(expected, types(planTabs(withNewTabs, config, null)))
        assertTrue(planTabs(withNewTabs, config, orgStudent).none { it.type == "class" || it.type == "ai" || it.type == "review" })
    }

    @Test
    fun `配置调整顺序时按配置排序，未注册的类型忽略、未配置的已注册 Tab 不显示`() {
        val config = listOf("class", "me", "unknown", "learn")

        assertEquals(
            listOf("class", "me", "learn"),
            types(planTabs(registered, config, orgStudent)),
        )
        assertEquals(
            listOf("me", "learn"),
            types(planTabs(registered, config, personalStudent)),
        )
    }

    @Test
    fun `空配置退回全部已注册且可见的 Tab`() {
        assertEquals(
            listOf("learn", "ai", "practice", "exam", "class", "me"),
            types(planTabs(registered, emptyList(), orgStudent)),
        )
        assertEquals(
            listOf("learn", "ai", "practice", "exam", "me"),
            types(planTabs(registered, emptyList(), personalStudent)),
        )
    }

    @Test
    fun `配置全是未注册类型或只剩不可见 Tab 时同样兜底`() {
        assertEquals(
            listOf("learn", "ai", "practice", "exam", "class", "me"),
            types(planTabs(registered, listOf("unknown"), orgStudent)),
        )
        assertEquals(
            listOf("learn", "ai", "practice", "exam", "me"),
            types(planTabs(registered, listOf("class"), personalStudent)),
        )
    }

    @Test
    fun `配置里重复的 type 只显示一次`() {
        assertEquals(
            listOf("learn", "me"),
            types(planTabs(registered, listOf("learn", "me", "learn"), orgStudent)),
        )
    }

    @Test
    fun `当前 Tab 不在新列表时切到第一个`() {
        val nav = NavState()
        val planned = planTabs(registered, listOf("me", "learn"), orgStudent)
        nav.switchTab("class")
        assertEquals("class", nav.currentTab)

        val target = fallbackTab(planned, nav.currentTab)
        assertEquals("me", target)
        target?.let(nav::switchTab)
        assertEquals("me", nav.currentTab)
    }

    @Test
    fun `当前 Tab 仍在新列表时不切换`() {
        val nav = NavState()
        nav.go(com.echinese.core.model.route.Route.TabRoute("me"))
        val planned = planTabs(registered, listOf("me", "learn"), orgStudent)

        assertNull(fallbackTab(planned, nav.currentTab))
        assertEquals("me", nav.currentTab)
    }

    @Test
    fun `没有注册任何 Tab 或可见 Tab 时返回空列表且没有兜底目标`() {
        assertNull(fallbackTab(emptyList(), "learn"))
        assertEquals(emptyList(), planTabs(emptyList(), listOf("learn"), orgStudent))

        val allHidden = listOf(FakeTab("class") { false })
        assertNull(fallbackTab(planTabs(allHidden, listOf("class"), orgStudent), "class"))
    }

    @Test
    fun `当前 Tab 是默认配置外的班级时回退到第一个配置 Tab`() {
        val planned = planTabs(registered, AppConfig().tabs, orgStudent)
        val nav = NavState()
        nav.switchTab("class")
        assertEquals("class", nav.currentTab)

        fallbackTab(planned, nav.currentTab)?.let(nav::switchTab)
        assertEquals("learn", nav.currentTab)
    }
}

private class FakeTab(
    override val type: String,
    private val isVisible: (Session?) -> Boolean = { true },
) : TabEntry {
    override val labelKey: String = "test.tab.$type"

    override fun visible(session: Session?): Boolean = isVisible(session)

    @Composable
    override fun Icon(selected: Boolean) = Unit

    @Composable
    override fun Root(nav: Navigator) = Unit
}
