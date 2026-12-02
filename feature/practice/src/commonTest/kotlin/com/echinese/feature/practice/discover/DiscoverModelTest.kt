package com.echinese.feature.practice.discover

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.explore.ExploreFeed
import com.echinese.core.model.explore.ExploreItem
import com.echinese.core.model.explore.ExploreKind
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiscoverModelTest {
    @Test
    fun 内容流按目的过滤() {
        val feed = ExploreFeed(
            listOf(
                item("all"),
                item("exam", purposes = listOf(Purpose.EXAM)),
                item("work", purposes = listOf(Purpose.WORK)),
                item("daily", purposes = listOf(Purpose.DAILY)),
            ),
        )

        val state = discoverUiState(Goal(level = 3, purposes = listOf(Purpose.WORK)), ExploreFilter.All, feed)

        assertEquals(listOf("all", "work"), state.items.map { it.id })
    }

    @Test
    fun 内容流按级别过滤() {
        val feed = ExploreFeed(
            listOf(
                item("low", minLevel = 1, maxLevel = 1),
                item("mid", minLevel = 2, maxLevel = 4),
                item("high", minLevel = 5, maxLevel = 9),
            ),
        )

        val state = discoverUiState(Goal(level = 3, purposes = listOf(Purpose.EXAM)), ExploreFilter.All, feed)

        assertEquals(listOf("mid"), state.items.map { it.id })
    }

    @Test
    fun 内容流按类型过滤() {
        val feed = ExploreFeed(
            listOf(
                item("video", kind = ExploreKind.Video),
                item("culture", kind = ExploreKind.Culture),
                item("reading", kind = ExploreKind.Reading),
                item("exam", kind = ExploreKind.ExamNews),
            ),
        )

        val video = discoverUiState(Goal(level = 3, purposes = listOf(Purpose.EXAM)), ExploreFilter.Video, feed)
        val culture = discoverUiState(Goal(level = 3, purposes = listOf(Purpose.EXAM)), ExploreFilter.Culture, feed)

        assertEquals(listOf("video"), video.items.map { it.id })
        assertEquals(listOf("culture"), culture.items.map { it.id })
    }

    @Test
    fun 旧的heritage目的按日常生活过滤() {
        val feed = ExploreFeed(
            listOf(
                item("daily", purposes = listOf(Purpose.DAILY)),
                item("exam", purposes = listOf(Purpose.EXAM)),
            ),
        )

        val state = discoverUiState(Goal(level = 3, purposes = listOf(Purpose.HERITAGE)), ExploreFilter.All, feed)

        assertEquals(Purpose.DAILY, state.purpose)
        assertEquals(listOf("daily"), state.items.map { it.id })
    }

    @Test
    fun 没有目标时按考级一级展示兜底内容() {
        val feed = ExploreFeed(listOf(item("all"), item("level2", minLevel = 2)))

        val state = discoverUiState(goal = null, filter = ExploreFilter.All, feed = feed)

        assertEquals(Purpose.EXAM, state.purpose)
        assertEquals(MIN_DISCOVER_LEVEL, state.level)
        assertEquals(listOf("all"), state.items.map { it.id })
    }

    @Test
    fun 情景对话面板按当前课程加载且同一门课只取一次() = runTest {
        val ai = FakeAiService(scenarioList = listOf(discoverScenario()))
        val model = DiscoverModel(
            goal = MutableStateFlow(Goal(level = 3, purposes = listOf(Purpose.EXAM))),
            settings = MutableStateFlow(UserSettings(currentCourseId = "hsk3")),
            explore = FakeExploreRepository(ExploreFeed.DEFAULT),
            ai = ai,
        )

        model.openScenarios()
        val opened = model.state.first { it.scenariosLoaded && it.scenariosVisible }

        assertEquals(listOf("hsk3"), ai.requestedCourses)
        assertEquals(listOf("u2"), opened.scenarios.map { it.id })
        assertTrue(opened.scenariosVisible)

        model.closeScenarios()
        model.openScenarios()
        val reopened = model.state.first { it.scenariosVisible }

        assertEquals(listOf("hsk3"), ai.requestedCourses)
        assertTrue(reopened.scenariosLoaded)

        model.closeScenarios()
        assertFalse(model.state.first { !it.scenariosVisible }.scenariosVisible)
    }

    @Test
    fun 内容详情按id查找且仓库失败时退回内置示例() = runTest {
        val found = ExploreItemModel(FakeExploreRepository(ExploreFeed.DEFAULT)).load("c-table")
        assertEquals("c-table", found.item?.id)

        val missing = ExploreItemModel(FakeExploreRepository(ExploreFeed.DEFAULT)).load("missing")
        assertNull(missing.item)

        val fallback = ExploreItemModel(FakeExploreRepository(ExploreFeed(emptyList()), fail = true)).load("c-table")
        assertEquals("c-table", fallback.item?.id)
    }

    @Test
    fun 探索文案表三语键完整() {
        assertEquals(emptyList(), DiscoverStrings.problems())
    }

    @Test
    fun 探索用到的文案键都在文案表里() {
        val keys = listOf(
            "discover.tab",
            "discover.title",
            "discover.ai.kicker",
            "discover.ai.title",
            "discover.ai.sub",
            "discover.ai.start",
            "discover.tool.text",
            "discover.tool.scenario",
            "discover.tool.ask",
            "discover.cover.meta",
            "discover.minutes",
            "discover.level",
            "discover.card.meta",
            "discover.feed.empty",
            "discover.scenario.title",
            "discover.scenario.sub",
            "discover.scenario.empty",
            "discover.scenario.roles",
            "discover.scenario.goal_count",
            "discover.scenario.group.self_intro",
            "discover.scenario.group.food",
            "discover.scenario.group.shopping",
            "discover.scenario.group.transport",
            "discover.scenario.group.family",
            "discover.scenario.group.work",
            "discover.scenario.group.other",
            "discover.chat.title",
            "discover.chat.ask_title",
            "discover.chat.back",
            "discover.chat.placeholder",
            "discover.chat.send",
            "discover.chat.end",
            "discover.chat.summary_title",
            "discover.chat.empty",
            "discover.chat.thinking",
            "discover.chat.correction",
            "discover.chat.good",
            "discover.chat.failure.offline",
            "discover.chat.failure.quota",
            "discover.chat.failure.unavailable",
            "discover.chat.missing_scenario",
            "discover.chat.goals",
            "discover.item.back",
            "discover.item.meta",
            "discover.item.offline_video",
            "discover.item.add_schedule",
            "discover.item.schedule_soon",
            "discover.item.not_found.title",
            "discover.item.not_found.body",
        ) + ExploreFilter.entries.map { it.labelKey } + ExploreKind.entries.map(::exploreKindLabelKey)

        assertEquals(emptyList(), keys.filterNot { it in DiscoverStrings.id })
    }

    private fun item(
        id: String,
        kind: ExploreKind = ExploreKind.Reading,
        minLevel: Int = 0,
        maxLevel: Int = 9,
        purposes: List<String> = emptyList(),
    ) = ExploreItem(
        id = id,
        kind = kind,
        title = LocalizedText.of("id" to id, "en" to id, "zh" to id),
        purposes = purposes,
        minLevel = minLevel,
        maxLevel = maxLevel,
    )
}
