package com.echinese.feature.learn.courses

import com.echinese.core.data.api.CourseCatalogDiscovery
import com.echinese.core.data.api.DiscoveredCourse
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoursesCatalogDiscoveryTest {

    @Test
    fun coursesStrings三语键100一致() {
        assertTrue(CoursesStrings.problems().isEmpty(), CoursesStrings.problems().joinToString())
    }

    @Test
    fun 课程广场合并去重本地槽位课与后端动态发现课并保留版本号() {
        val slots = listOf(
            CourseSummary(
                id = "cr_hsk1",
                level = 1,
                track = "exam",
                title = LocalizedText.of(Langs.ZH to "HSK 1 同步课"),
                lessonCount = 12,
            ),
            CourseSummary(
                id = "local-hsk1",
                level = 1,
                track = "daily",
                title = LocalizedText.of(Langs.ZH to "本地演示课"),
                lessonCount = 4,
            ),
        )
        val discovered = listOf(
            DiscoveredCourse(
                courseId = "cr_hsk1",
                packId = "pk_1",
                title = LocalizedText.of(Langs.ZH to "HSK 1 · 问候"),
                level = 1,
                contentVersion = "0.2.0",
                version = 2_000,
            ),
            DiscoveredCourse(
                courseId = "cr_hsk3_extra",
                packId = "pk_3",
                title = LocalizedText.of(Langs.ZH to "HSK 3 冲刺课"),
                level = 3,
                contentVersion = "1.0.0",
                version = 1_000_000,
            ),
        )

        val merged = mergeCourseSources(slots, discovered)
        assertEquals(listOf("cr_hsk1", "local-hsk1", "cr_hsk3_extra"), merged.map { it.id })

        val hsk1 = merged.first { it.id == "cr_hsk1" }
        assertEquals("v0.2.0", hsk1.versionLabel)
        assertEquals(12, hsk1.lessonCount)
        assertEquals("exam", hsk1.track)
        assertTrue(hsk1.fromCatalog)

        val local = merged.first { it.id == "local-hsk1" }
        assertNull(local.versionLabel)
        assertTrue(!local.fromCatalog)

        val extra = merged.first { it.id == "cr_hsk3_extra" }
        assertEquals(3, extra.level)
        assertEquals("v1.0.0", extra.versionLabel)
        assertTrue(extra.fromCatalog)
    }

    @Test
    fun 发现课按无track展示在全部与HSK频道中() {
        val items = listOf(
            CourseCardItem(
                id = "cr_hsk3_extra",
                level = 3,
                track = "",
                title = LocalizedText.of(Langs.ZH to "HSK 3 冲刺课"),
                totalLessons = 1,
                doneLessons = 0,
                pinned = false,
                versionLabel = "v1.0.0",
                fromCatalog = true,
            ),
        )
        assertEquals(1, filterCourses(items, CourseFilter.All, "", Langs.ZH).size)
        assertEquals(1, filterCourses(items, CourseFilter.Exam, "", Langs.ZH).size)
        assertEquals(1, filterCourses(items, CourseFilter.All, "hsk 3", Langs.ZH).size)
    }

    @Test
    fun cms频道按置顶课程优先排序并执行标签OR合并与hideWhenEmpty过滤() {
        val c1 = CourseCardItem(
            id = "cr_1",
            level = 1,
            track = "exam",
            title = LocalizedText.of(Langs.ID to "HSK 1 Sapaan", Langs.ZH to "HSK 1 问候"),
            totalLessons = 10,
            doneLessons = 0,
            pinned = false,
            fromCatalog = true,
            summary = LocalizedText.of(Langs.ID to "Dasar percakapan"),
            estimatedMinutes = 45,
            tags = listOf("hsk1", "starter"),
        )
        val c2 = CourseCardItem(
            id = "cr_2",
            level = 2,
            track = "work",
            title = LocalizedText.of(Langs.ID to "Bahasa Kantor", Langs.ZH to "职场汉语"),
            totalLessons = 8,
            doneLessons = 0,
            pinned = false,
            fromCatalog = true,
            estimatedMinutes = 60,
            tags = listOf("workplace"),
        )
        val c3 = CourseCardItem(
            id = "cr_3",
            level = 1,
            track = "",
            title = LocalizedText.of(Langs.ID to "Pinyin Kilat", Langs.ZH to "拼音速成"),
            totalLessons = 6,
            doneLessons = 0,
            pinned = false,
            fromCatalog = true,
            tags = listOf("starter"),
        )
        val items = listOf(c1, c2, c3)

        val chAll = com.echinese.core.data.cms.CmsChannel(
            slug = "all",
            label = "Semua",
            sortOrder = 1,
            matchRule = com.echinese.core.data.cms.CmsChannelMatchRule(mode = "all"),
            pinnedCourseIds = listOf("cr_3", "cr_2"),
            hideWhenEmpty = false,
        )
        val chStarter = com.echinese.core.data.cms.CmsChannel(
            slug = "starter",
            label = "Pemula",
            sortOrder = 2,
            matchRule = com.echinese.core.data.cms.CmsChannelMatchRule(mode = "tags", anyOf = listOf("starter")),
            pinnedCourseIds = listOf("cr_2"),
            hideWhenEmpty = true,
        )
        val chEmpty = com.echinese.core.data.cms.CmsChannel(
            slug = "empty",
            label = "Kosong",
            sortOrder = 3,
            matchRule = com.echinese.core.data.cms.CmsChannelMatchRule(mode = "tags", anyOf = listOf("nonexistent")),
            pinnedCourseIds = emptyList(),
            hideWhenEmpty = true,
        )

        val visible = visibleCmsChannels(listOf(chEmpty, chStarter, chAll), items)
        assertEquals(listOf("all", "starter"), visible.map { it.slug })

        // all 频道：置顶 cr_3, cr_2 排前，随后 cr_1
        assertEquals(listOf("cr_3", "cr_2", "cr_1"), filterCoursesByCmsChannel(items, chAll, "", Langs.ID).map { it.id })
        // starter 频道：pinnedCourseIds (cr_2) ∪ tags:starter (cr_1, cr_3)，且 cr_2 排最前
        assertEquals(listOf("cr_2", "cr_1", "cr_3"), filterCoursesByCmsChannel(items, chStarter, "", Langs.ID).map { it.id })
        // 搜索可命中简介或标签
        assertEquals(listOf("cr_1"), filterCoursesByCmsChannel(items, chAll, "percakapan", Langs.ID).map { it.id })

        val zhStrings = com.echinese.core.designsystem.i18n.Strings(Langs.ZH, listOf(CoursesStrings))
        val meta = formatCourseCardMeta(c1, zhStrings)
        assertTrue(meta.contains("10 课"))
        assertTrue(meta.contains("约 45 分钟"))
        assertTrue(meta.contains("hsk1"))
    }
}
