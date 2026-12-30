package com.echinese.core.data.api

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.learn.LearnCatalogLessonSummary

/**
 * 课程目录动态发现的富元数据模型（REQ-021）：
 * 在不修改 [DiscoveredCourse]（`Repositories.kt`）的前提下补充多语标题、简介、课数、预计时长、标签、可见性与大纲摘要。
 */
data class DiscoveredCourseDetail(
    val courseId: String,
    val packId: String,
    val title: LocalizedText,
    val summary: LocalizedText = LocalizedText.Empty,
    val level: Int = 0,
    val contentVersion: String = "",
    val version: Int = 0,
    val unitCount: Int = 0,
    val lessonCount: Int = 0,
    val estimatedMinutes: Int = 0,
    val tags: List<String> = emptyList(),
    val translationLocales: List<String> = emptyList(),
    val visibility: String = "public",
    val coverUrl: String? = null,
    val levelLabel: String? = null,
    val lessons: List<LearnCatalogLessonSummary> = emptyList(),
)

/**
 * 可选的课程目录富发现能力接口（REQ-021）：
 * [com.echinese.core.data.learn.LearnCourseContent] 实现该接口；未实现时调用方优雅回退到 [CourseCatalogDiscovery.catalogCourses]。
 */
interface RichCourseCatalogDiscovery : CourseCatalogDiscovery {
    suspend fun catalogCourseDetails(): List<DiscoveredCourseDetail>
    suspend fun cachedCatalogCourseDetails(): List<DiscoveredCourseDetail> = emptyList()
    suspend fun catalogCourseDetail(courseId: String): DiscoveredCourseDetail? = null
    suspend fun cachedCatalogCourseDetail(courseId: String): DiscoveredCourseDetail? = null
}
