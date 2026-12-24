package com.echinese.feature.learn.courses

import com.echinese.core.data.api.CourseCatalogDiscovery
import com.echinese.core.data.api.DiscoveredCourse
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.learn.LearnCourseVersion
import com.echinese.core.model.learn.LearnPackRelease
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** REQ-020：课程版本历史与内容包发布记录加载、日期/哈希格式化与三语文案一致性单测。 */
class CourseVersionsHistoryTest {

    @Test
    fun 优先返回课程版本历史为空时回退包发布记录() = runTest {
        val withVersions = object : CourseCatalogDiscovery {
            override suspend fun catalogCourses(): List<DiscoveredCourse> = emptyList()
            override suspend fun courseVersions(courseId: String, limit: Int): List<LearnCourseVersion> = listOf(
                LearnCourseVersion("0.2.0", "sha256:abcdef1234567890", "2026-12-20T08:00:00Z", isActive = true),
                LearnCourseVersion("0.1.0", "sha256:0000111122223333", "2026-12-01T08:00:00Z", isActive = false),
            )
        }

        val items = loadCourseVersionHistory(withVersions, "cr_1", "pack_1")
        assertEquals(2, items.size)
        assertEquals("0.2.0", items[0].contentVersion)
        assertTrue(items[0].isActive)
        assertFalse(items[1].isActive)

        val fallbackToReleases = object : CourseCatalogDiscovery {
            override suspend fun catalogCourses(): List<DiscoveredCourse> = emptyList()
            override suspend fun packReleases(packId: String, limit: Int): List<LearnPackRelease> = listOf(
                LearnPackRelease("1.0.0", "sha256:1234567890abcdef", "2026-12-21T01:00:00Z"),
            )
        }
        val fallback = loadCourseVersionHistory(fallbackToReleases, "cr_1", "pack_1")
        assertEquals(1, fallback.size)
        assertEquals("1.0.0", fallback.single().contentVersion)
        assertTrue(fallback.single().isActive)

        assertTrue(loadCourseVersionHistory(null, "cr_1", "pack_1").isEmpty())
    }

    @Test
    fun 日期与短哈希格式化及三语文案表完整一致() {
        assertEquals("2026-12-20", formatPublishedDate("2026-12-20T08:00:00.000Z"))
        assertEquals("", formatPublishedDate(null))
        assertEquals("abcdef12", shortContentHash("sha256:abcdef1234567890"))
        assertEquals("", shortContentHash(null))
        assertTrue(CoursesStrings.problems().isEmpty(), CoursesStrings.problems().joinToString())
    }
}
