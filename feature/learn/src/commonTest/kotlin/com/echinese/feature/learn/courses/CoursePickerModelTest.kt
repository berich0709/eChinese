package com.echinese.feature.learn.courses

import com.echinese.core.data.mock.MockSettingsRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.content.Course
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoursePickerModelTest {
    private val now = 1_000_000L

    private fun course(
        id: String,
        kind: String = "main",
        level: String? = "HSK 2",
        offerIds: List<String> = emptyList(),
        unitCount: Int = 12,
        lessonCount: Int = 60,
        title: LocalizedText = LocalizedText.of(
            Langs.ID to "Kursus $id",
            Langs.EN to "Course $id",
            Langs.ZH to "课程 $id",
        ),
    ) = Course(
        id = id,
        subjectId = "hsk",
        kind = kind,
        layout = "path",
        title = title,
        level = level,
        unitCount = unitCount,
        lessonCount = lessonCount,
        offerIds = offerIds,
    )

    private fun entitlement(vararg refIds: String, endMs: Long? = null) = Entitlement(
        id = "ent-1",
        scope = "course",
        refIds = refIds.toList(),
        source = "redeem_code",
        endMs = endMs,
    )

    @Test
    fun 完成度为一的课显示完成() {
        val c = course("hsk1")
        assertEquals(CourseRowStatus.Done, courseRowStatus(c, 1f, "hsk2", owned = true))
    }

    @Test
    fun 当前课优先于完成状态() {
        val c = course("hsk2")
        assertEquals(CourseRowStatus.Current, courseRowStatus(c, 1f, "hsk2", owned = true))
        assertEquals(CourseRowStatus.Current, courseRowStatus(c, 0.45f, "hsk2", owned = true))
    }

    @Test
    fun 既未完成也不是当前课的显示可学() {
        val c = course("hsk3")
        assertEquals(CourseRowStatus.Available, courseRowStatus(c, 0.2f, "hsk2", owned = true))
        assertEquals(CourseRowStatus.Available, courseRowStatus(c, 0f, "hsk2", owned = true))
    }

    @Test
    fun 没有权益的付费课锁定() {
        val c = course("hsk5", offerIds = listOf("of-hsk-adv"))
        assertFalse(ownsCourse(c, emptyList(), now))
        assertEquals(CourseRowStatus.Locked, courseRowStatus(c, 0f, "hsk2", owned = false))
    }

    @Test
    fun 拥有权益后不再锁定() {
        val c = course("hsk5", offerIds = listOf("of-hsk-adv"))
        val owned = listOf(entitlement("hsk5"))
        assertTrue(ownsCourse(c, owned, now))
        assertEquals(CourseRowStatus.Available, courseRowStatus(c, 0f, "hsk2", owned = true))
        val state = buildCoursePickerState(
            courses = listOf(c),
            currentCourseId = "hsk2",
            entitlements = owned,
            nowMs = now,
            completions = emptyMap(),
        )
        assertEquals(CourseRowStatus.Available, state.main.single().status)
    }

    @Test
    fun 当前课没有权益时仍然锁定() {
        val c = course("hsk5", offerIds = listOf("of-hsk-adv"))
        assertEquals(CourseRowStatus.Locked, courseRowStatus(c, 0.45f, "hsk5", owned = false))
    }

    @Test
    fun 权益的课程范围不匹配时仍然锁定() {
        val c = course("hsk5", offerIds = listOf("of-hsk-adv"))
        assertFalse(ownsCourse(c, listOf(entitlement("hsk6")), now))
    }

    @Test
    fun 权益过期后重新锁定() {
        val c = course("hsk5", offerIds = listOf("of-hsk-adv"))
        assertFalse(ownsCourse(c, listOf(entitlement("hsk5", endMs = now)), now))
    }

    @Test
    fun 免费课不需要权益() {
        assertTrue(ownsCourse(course("hsk2"), emptyList(), now))
    }

    @Test
    fun 完成度百分比四舍五入并收敛非法值() {
        assertEquals(45, completionPercent(0.45f))
        assertEquals(46, completionPercent(0.456f))
        assertEquals(100, completionPercent(1f))
        assertEquals(0, completionPercent(-1f))
        assertEquals(0, completionPercent(Float.NaN))
    }

    @Test
    fun `左侧方块去掉 HSK 前缀`() {
        assertEquals("2", courseBadgeLabel(course("hsk2", level = "HSK 2"), Langs.ID))
        assertEquals("7–9", courseBadgeLabel(course("hsk79", level = "HSK 7–9"), Langs.ID))
    }

    @Test
    fun 专项课没有等级时用标题首字() {
        val tone = course(
            "tones",
            kind = "special",
            level = null,
            title = LocalizedText.of(Langs.ID to "Nada & pelafalan", Langs.EN to "Tones", Langs.ZH to "声调"),
        )
        assertEquals("N", courseBadgeLabel(tone, Langs.ID))
        assertEquals("声", courseBadgeLabel(tone, Langs.ZH))
    }

    @Test
    fun `按 kind 分成主线和专项两组`() {
        val main = course("hsk2")
        val special = course("tones", kind = "special", level = null)
        val org = course("org-1", kind = "org", level = null)
        val state = buildCoursePickerState(
            courses = listOf(main, special, org),
            currentCourseId = "hsk2",
            entitlements = emptyList(),
            nowMs = now,
            completions = mapOf("hsk2" to 0.45f),
        )
        assertEquals(listOf("hsk2"), state.main.map { it.course.id })
        assertEquals(listOf("tones"), state.special.map { it.course.id })
        assertEquals(CourseRowStatus.Current, state.main.single().status)
    }

    @Test
    fun `面板从 Mock 仓库读出完成度与当前课`() = runTest {
        val clock = FakeClock(now)
        val settings = MockSettingsRepository().apply {
            this.settings.value = UserSettings(currentCourseId = "hsk2")
        }
        val repos = mockRepositories(clock).copy(settings = settings)

        val state = CoursePickerModel(repos, clock).state.first()

        assertEquals(listOf("hsk1", "hsk2", "hsk3", "hsk4", "hsk5", "hsk6", "hsk79"), state.main.map { it.course.id })
        assertEquals(listOf("tones"), state.special.map { it.course.id })
        assertEquals(CourseRowStatus.Done, state.main.first { it.course.id == "hsk1" }.status)
        val current = state.main.first { it.course.id == "hsk2" }
        assertEquals(CourseRowStatus.Current, current.status)
        assertEquals(45, completionPercent(current.completion))
        assertEquals(CourseRowStatus.Locked, state.main.first { it.course.id == "hsk5" }.status)
    }

    @Test
    fun 文案三语一致() {
        assertTrue(CourseStrings.problems().isEmpty(), CourseStrings.problems().toString())
    }
}
