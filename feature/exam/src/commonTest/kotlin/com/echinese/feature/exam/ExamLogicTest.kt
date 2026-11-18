package com.echinese.feature.exam

import com.echinese.core.data.api.RedeemResult
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExamLogicTest {
    private val now = 1_795_600_000_000L
    private val examAt = 1_804_809_600_000L

    private fun summary(
        id: String,
        kind: String = PAPER_KIND_MOCK,
        free: Boolean = false,
        offerIds: List<String> = emptyList(),
        lastScore: Int? = null,
        lastPassed: Boolean? = null,
        lastAtMs: Long? = null,
    ) = PaperSummary(
        id = id,
        title = LocalizedText.of(Langs.ID to "Simulasi", Langs.EN to "Mock test", Langs.ZH to "模考"),
        level = "HSK 4",
        kind = kind,
        questionCount = 100,
        durationSec = 6300,
        free = free,
        offerIds = offerIds,
        lastScore = lastScore,
        lastPassed = lastPassed,
        lastAtMs = lastAtMs,
    )

    @Test
    fun 文案三语一致() {
        assertTrue(ExamStrings.problems().isEmpty(), ExamStrings.problems().toString())
    }

    @Test
    fun 距考试天数按日历日计算() {
        assertEquals(107, daysUntil(examAt, now))
        assertEquals(0, daysUntil(now, now))
        assertEquals(-1, daysUntil(now - DAY_MS, now))
    }

    @Test
    fun 考试日期按界面语言格式化() {
        assertEquals("12 Mar 2027", formatExamDate(examAt, Strings(Langs.ID, listOf(ExamStrings, DesignStrings))))
        assertEquals("Mar 12, 2027", formatExamDate(examAt, Strings(Langs.EN, listOf(ExamStrings, DesignStrings))))
        assertEquals("2027年3月12日", formatExamDate(examAt, Strings(Langs.ZH, listOf(ExamStrings, DesignStrings))))
    }

    @Test
    fun 免费试卷和没有商品编号的试卷都算免费() {
        assertEquals(PaperRowState.Free, paperRowState(summary("free", free = true), emptyList(), now))
        assertEquals(PaperRowState.Free, paperRowState(summary("no-offer"), emptyList(), now))
    }

    @Test
    fun 有成绩的试卷算已完成() {
        val done = summary("done", free = true, lastScore = 214, lastPassed = true, lastAtMs = now)
        assertEquals(PaperRowState.Completed, paperRowState(done, emptyList(), now))
    }

    @Test
    fun 没有权益的收费试卷锁定() {
        val paid = summary("pp-hsk4-m2", offerIds = listOf("of-hsk4-mock"))
        assertEquals(PaperRowState.Locked(listOf("of-hsk4-mock")), paperRowState(paid, emptyList(), now))
    }

    @Test
    fun 兑换后解锁且过期权益不再解锁() {
        val paid = summary("pp-hsk4-m2", offerIds = listOf("of-hsk4-mock"))
        val entitlement = Entitlement(
            id = "en-hsk4-mock",
            scope = PAPER_PACK_SCOPE,
            refIds = listOf("pp-hsk4-m2"),
            source = "redeem_code",
            endMs = now + DAY_MS,
        )
        assertEquals(PaperRowState.Owned, paperRowState(paid, listOf(entitlement), now))
        assertEquals(PaperRowState.Locked(listOf("of-hsk4-mock")), paperRowState(paid, listOf(entitlement), now + DAY_MS))
    }

    @Test
    fun 试卷行跳转按状态和类型分流() {
        val locked = ExamPaperUi(
            summary("pp-hsk4-m2", offerIds = listOf("of-hsk4-mock")),
            PaperRowState.Locked(listOf("of-hsk4-mock")),
        )
        assertEquals(Route.UnlockRoute(listOf("of-hsk4-mock")), locked.route())

        val free = ExamPaperUi(summary("pp-hsk4-m1", free = true), PaperRowState.Free)
        assertEquals(Route.PaperRoute("pp-hsk4-m1", "exam"), free.route())

        val section = ExamPaperUi(summary("ps-hsk4-listening", kind = PAPER_KIND_SECTION, free = true), PaperRowState.Free)
        assertEquals(Route.PaperRoute("ps-hsk4-listening", "practice"), section.route())
    }

    @Test
    fun 预估分进度不会越界() {
        assertEquals(0.5f, scoreFraction(150, 300))
        assertEquals(0f, scoreFraction(null, 300))
        assertEquals(0f, scoreFraction(150, 0))
        assertEquals(1f, scoreFraction(400, 300))
    }

    @Test
    fun Mock试卷拆成模考与分部练并读取计分() = runTest {
        val clock = FakeClock(now)
        val state = ExamModel(mockRepositories(clock), clock).state.first()
        assertEquals(3, state.mockPapers.size)
        assertEquals(3, state.sectionPapers.size)
        assertEquals(214, state.predictedScore)
        assertEquals(300, state.totalMax)
        assertEquals(180, state.passLine)
        assertEquals(107, state.daysLeft)
    }

    @Test
    fun Mock兑换码解锁第二套模考() = runTest {
        val clock = FakeClock(now)
        val repos = mockRepositories(clock)
        val before = ExamModel(repos, clock).state.first().mockPapers.first { it.summary.id == "pp-hsk4-m2" }
        assertEquals(PaperRowState.Locked(listOf("of-hsk4-mock")), before.state)

        val result = repos.entitlements.redeem("HSK4-MOCK-2026")
        assertIs<RedeemResult.Success>(result)

        val after = ExamModel(repos, clock).state.first().mockPapers.first { it.summary.id == "pp-hsk4-m2" }
        assertEquals(PaperRowState.Owned, after.state)
    }

    @Test
    fun 没有目标时仍展示默认等级的试卷且没有天数() = runTest {
        val clock = FakeClock(now)
        val repos = mockRepositories(clock)
        (repos.account as MockAccountRepository).goal.value = null

        val state = ExamModel(repos, clock).state.first()
        assertNull(state.goal)
        assertNull(state.daysLeft)
        assertEquals(3, state.mockPapers.size)
    }
}
