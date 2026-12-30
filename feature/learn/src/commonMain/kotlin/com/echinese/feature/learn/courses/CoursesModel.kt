package com.echinese.feature.learn.courses

import com.echinese.core.data.api.DiscoveredCourse
import com.echinese.core.data.api.DiscoveredCourseDetail
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RichCourseCatalogDiscovery
import com.echinese.core.data.cms.CmsApi
import com.echinese.core.data.cms.CmsChannel
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsSlots
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first

/** 课程广场筛选频道（Figma M-B4，CMS 不可用时的内置兜底）。 */
internal enum class CourseFilter(val labelKey: String) {
    All("learn.courses.filter.all"),
    Exam("learn.courses.filter.exam"),
    Starter("learn.courses.filter.starter"),
    Work("learn.courses.filter.work"),
    Daily("learn.courses.filter.daily"),
}

internal data class CourseCardItem(
    val id: String,
    val level: Int,
    val track: String,
    val title: LocalizedText,
    val totalLessons: Int,
    val doneLessons: Int,
    val pinned: Boolean,
    /** 后端目录版本号徽章（如 v0.1.0）；本地演示课为 null。 */
    val versionLabel: String? = null,
    /** 后端内容包 id（用于版本历史与包发布记录查询）。 */
    val packId: String? = null,
    /** 是否来自后端 /v1/catalog/courses 动态发现。 */
    val fromCatalog: Boolean = false,
    /** 课程简介（REQ-021；旧后端缺省为空，界面回退默认描述）。 */
    val summary: LocalizedText = LocalizedText.Empty,
    val unitCount: Int = 0,
    val estimatedMinutes: Int = 0,
    val tags: List<String> = emptyList(),
    val translationLocales: List<String> = emptyList(),
    val visibility: String = "public",
    val coverUrl: String? = null,
    val levelLabel: String? = null,
) {
    val enrolled: Boolean get() = doneLessons > 0 || pinned
    val progressPercent: Int
        get() = if (totalLessons <= 0) 0 else ((doneLessons * 100) / totalLessons).coerceIn(0, 100)
}

internal data class CoursesUiState(
    val loaded: Boolean = false,
    val items: List<CourseCardItem> = emptyList(),
    /** CMS 下发的课程广场频道列表；空时自动回退内置 [CourseFilter]。 */
    val cmsChannels: List<CmsChannel> = emptyList(),
    /** CMS 下发的 `courses_hero` 展位；null 时保留现有主推运营 Banner。 */
    val cmsHero: CmsPlacement? = null,
)

/** 仅读本地内存 / SQLite / 安装包内置目录缓存，零网络等待，用于课程页毫秒级首屏快显。 */
internal suspend fun loadCachedCoursesState(repos: Repositories): CoursesUiState? {
    val rich = repos.catalog as? RichCourseCatalogDiscovery ?: return null
    val cachedDetails = safe { rich.cachedCatalogCourseDetails() }.orEmpty()
    if (cachedDetails.isEmpty()) return null
    val settings = repos.settings.settings.value
    val pinnedId = settings.pinnedCourseId ?: settings.currentCourseId
    val merged = mergeCourseDetailSources(emptyList(), cachedDetails)
    val items = merged.map { entry ->
        CourseCardItem(
            id = entry.id,
            level = entry.level,
            track = entry.track,
            title = entry.title,
            totalLessons = entry.lessonCount.coerceAtLeast(1),
            doneLessons = 0,
            pinned = entry.id == pinnedId,
            versionLabel = entry.versionLabel,
            packId = entry.packId,
            fromCatalog = entry.fromCatalog,
            summary = entry.summary,
            unitCount = entry.unitCount,
            estimatedMinutes = entry.estimatedMinutes,
            tags = entry.tags,
            translationLocales = entry.translationLocales,
            visibility = entry.visibility,
            coverUrl = entry.coverUrl,
            levelLabel = entry.levelLabel,
        )
    }
    return CoursesUiState(loaded = true, items = items)
}

/** 加载并合并去重全部槽位/本地课程、后端目录富元数据与 CMS 频道/展位（REQ-007 / REQ-021）。 */
internal suspend fun loadCoursesState(
    repos: Repositories,
    cmsApi: CmsApi? = null,
    locale: String? = null,
): CoursesUiState {
    val settings = repos.settings.settings.value
    val effectiveLocale = locale ?: settings.uiLang
    val signedIn = repos.account.session.value?.let { !it.guest } == true
    val (slotCourses, discoveredDetails, cloudOverview, cmsChannels, cmsHero) = coroutineScope {
        val slotsDef = async { safe { repos.courses.courses() }.orEmpty() }
        val detailsDef = async { loadDiscoveredDetails(repos) }
        val overviewDef = async { if (signedIn) safe { repos.cloudLearning?.overview() } else null }
        val channelsDef = async {
            if (repos.discovery != null) emptyList() else safe { cmsApi?.channels(effectiveLocale) }.orEmpty()
        }
        val heroDef = async {
            safe { cmsApi?.placements(slot = CmsSlots.COURSES_HERO, locale = effectiveLocale, limit = 1)?.firstOrNull() }
        }
        LoadedCourseBatch(
            slotsDef.await(),
            detailsDef.await(),
            overviewDef.await(),
            channelsDef.await(),
            heroDef.await(),
        )
    }
    val cloudCourseById = cloudOverview?.courses.orEmpty().associateBy { it.courseId }
    val pinnedId = cloudOverview?.preferences?.pinnedCourseId?.takeIf { it.isNotBlank() }
        ?: settings.pinnedCourseId
        ?: settings.currentCourseId
    val merged = mergeCourseDetailSources(slotCourses, discoveredDetails)
    val hasLocalAttempts = if (discoveredDetails.isEmpty()) true else safe { repos.study.hasAttempts().first() } == true
    val activeLocalCandidates = buildSet {
        if (!pinnedId.isNullOrBlank()) add(pinnedId)
        settings.currentCourseId?.takeIf { it.isNotBlank() }?.let(::add)
        cloudOverview?.courses.orEmpty().forEach { c ->
            if (c.startedLessons > 0 || c.completedLessons > 0) add(c.courseId)
        }
    }
    val items = merged.map { entry ->
        val shouldReadLocal = hasLocalAttempts && (discoveredDetails.isEmpty() || entry.id in activeLocalCandidates)
        val progress = if (shouldReadLocal) safe { repos.study.lessonProgress(entry.id).first() }.orEmpty() else emptyList()
        val localDone = progress.count { it.state == LessonStatus.DONE }
        val cloudDone = cloudCourseById[entry.id]?.completedLessons ?: 0
        val done = maxOf(localDone, cloudDone)
        val total = entry.lessonCount.takeIf { it > 0 } ?: progress.size.coerceAtLeast(1)
        CourseCardItem(
            id = entry.id,
            level = entry.level,
            track = entry.track,
            title = entry.title,
            totalLessons = total,
            doneLessons = done,
            pinned = entry.id == pinnedId,
            versionLabel = entry.versionLabel,
            packId = entry.packId,
            fromCatalog = entry.fromCatalog,
            summary = entry.summary,
            unitCount = entry.unitCount,
            estimatedMinutes = entry.estimatedMinutes,
            tags = entry.tags,
            translationLocales = entry.translationLocales,
            visibility = entry.visibility,
            coverUrl = entry.coverUrl,
            levelLabel = entry.levelLabel,
        )
    }
    return CoursesUiState(loaded = true, items = items, cmsChannels = cmsChannels, cmsHero = cmsHero)
}

private data class LoadedCourseBatch(
    val slotCourses: List<CourseSummary>,
    val discoveredDetails: List<DiscoveredCourseDetail>,
    val cloudOverview: com.echinese.core.data.learning.CloudLearningOverviewDto?,
    val cmsChannels: List<CmsChannel>,
    val cmsHero: CmsPlacement?,
)

internal suspend fun loadDiscoveredDetails(repos: Repositories): List<DiscoveredCourseDetail> {
    val catalog = repos.catalog ?: return emptyList()
    if (catalog is RichCourseCatalogDiscovery) {
        safe { catalog.catalogCourseDetails() }?.let { return it }
    }
    return safe { catalog.catalogCourses() }.orEmpty().map { it.toDetail() }
}

/** 合并槽位/本地课程与动态目录课程并按 courseId 去重（纯函数，单测直接覆盖）。 */
internal data class MergedCourseSource(
    val id: String,
    val level: Int,
    val track: String,
    val title: LocalizedText,
    val lessonCount: Int,
    val versionLabel: String?,
    val packId: String? = null,
    val fromCatalog: Boolean,
    val summary: LocalizedText = LocalizedText.Empty,
    val unitCount: Int = 0,
    val estimatedMinutes: Int = 0,
    val tags: List<String> = emptyList(),
    val translationLocales: List<String> = emptyList(),
    val visibility: String = "public",
    val coverUrl: String? = null,
    val levelLabel: String? = null,
)

internal fun mergeCourseSources(
    slotCourses: List<CourseSummary>,
    discovered: List<DiscoveredCourse>,
): List<MergedCourseSource> = mergeCourseDetailSources(slotCourses, discovered.map { it.toDetail() })

internal fun mergeCourseDetailSources(
    slotCourses: List<CourseSummary>,
    discovered: List<DiscoveredCourseDetail>,
): List<MergedCourseSource> {
    val byId = LinkedHashMap<String, MergedCourseSource>()
    val discoveredById = discovered.associateBy { it.courseId }
    for (c in slotCourses) {
        if (byId.containsKey(c.id)) continue
        val remote = discoveredById[c.id]
        val mergedTitle = mergeLocalized(primary = remote?.title, fallback = c.title)
        byId[c.id] = MergedCourseSource(
            id = c.id,
            level = c.level.takeIf { it > 0 } ?: remote?.level ?: 0,
            track = Purpose.normalize(c.track),
            title = mergedTitle,
            lessonCount = c.lessonCount.takeIf { it > 0 } ?: remote?.lessonCount ?: 0,
            versionLabel = remote?.contentVersion?.takeIf { it.isNotBlank() }?.let { "v$it" },
            packId = remote?.packId,
            fromCatalog = remote != null,
            summary = remote?.summary ?: LocalizedText.Empty,
            unitCount = remote?.unitCount ?: 0,
            estimatedMinutes = remote?.estimatedMinutes ?: 0,
            tags = remote?.tags.orEmpty(),
            translationLocales = remote?.translationLocales.orEmpty(),
            visibility = remote?.visibility ?: "public",
            coverUrl = remote?.coverUrl ?: c.coverUrl,
            levelLabel = remote?.levelLabel ?: c.levelLabel,
        )
    }
    for (d in discovered) {
        if (byId.containsKey(d.courseId)) continue
        byId[d.courseId] = MergedCourseSource(
            id = d.courseId,
            level = d.level,
            track = inferCourseTrackFromTags(d.tags),
            title = d.title,
            lessonCount = d.lessonCount,
            versionLabel = d.contentVersion.takeIf { it.isNotBlank() }?.let { "v$it" },
            packId = d.packId,
            fromCatalog = true,
            summary = d.summary,
            unitCount = d.unitCount,
            estimatedMinutes = d.estimatedMinutes,
            tags = d.tags,
            translationLocales = d.translationLocales,
            visibility = d.visibility,
            coverUrl = d.coverUrl,
            levelLabel = d.levelLabel,
        )
    }
    return byId.values.sortedWith(
        compareBy<MergedCourseSource>({ if (it.level > 0) it.level else Int.MAX_VALUE }, { it.id }),
    )
}

/** 按内置频道与搜索词筛选课程（CMS 不可用时兜底，纯函数便于单测）。 */
internal fun filterCourses(
    items: List<CourseCardItem>,
    filter: CourseFilter,
    query: String,
    lang: String,
): List<CourseCardItem> {
    val q = query.trim().lowercase()
    return items.filter { item ->
        val matchesFilter = when (filter) {
            CourseFilter.All -> true
            CourseFilter.Exam -> item.track == Purpose.EXAM || item.track.isBlank()
            CourseFilter.Starter -> item.level <= 1
            CourseFilter.Work -> item.track == Purpose.WORK
            CourseFilter.Daily -> item.track == Purpose.DAILY
        }
        matchesFilter && matchesCourseQuery(item, q, lang)
    }
}

/** 过滤实际可展示的 CMS 频道（按 sortOrder 排序，遵循 hideWhenEmpty）。 */
internal fun visibleCmsChannels(
    channels: List<CmsChannel>,
    items: List<CourseCardItem>,
): List<CmsChannel> {
    if (channels.isEmpty()) return emptyList()
    val sorted = channels.sortedBy { it.sortOrder }
    val filtered = sorted.filter { ch ->
        !ch.hideWhenEmpty || filterCoursesByCmsChannel(items, ch, query = "", lang = "").isNotEmpty()
    }
    return filtered.ifEmpty { sorted.filter { it.matchRule.isAll } }
}

/**
 * 按 CMS 频道规则筛选并按置顶列表排前（REQ-021）：
 * - 匹配规则：`pinnedCourseIds ∪ matchRule`（OR 合并）；
 * - 排序：命中 `pinnedCourseIds` 的课程按置顶顺序排最前，其余保持原顺序。
 */
internal fun filterCoursesByCmsChannel(
    items: List<CourseCardItem>,
    channel: CmsChannel,
    query: String,
    lang: String,
): List<CourseCardItem> {
    val q = query.trim().lowercase()
    val pinnedOrder = channel.pinnedCourseIds.withIndex().associate { (idx, id) -> id to idx }
    val wantedTags = channel.matchRule.anyOf.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    val matched = items.filter { item ->
        val isPinned = item.id in pinnedOrder
        val matchesRule = when {
            isPinned -> true
            channel.matchRule.isAll -> item.visibility != "unlisted"
            channel.matchRule.isTags -> item.visibility != "unlisted" &&
                item.tags.any { tag -> tag.trim().lowercase() in wantedTags }
            else -> item.visibility != "unlisted"
        }
        matchesRule && matchesCourseQuery(item, q, lang)
    }
    if (pinnedOrder.isEmpty()) return matched
    val pinned = matched
        .filter { it.id in pinnedOrder }
        .sortedBy { pinnedOrder[it.id] ?: Int.MAX_VALUE }
    val rest = matched.filter { it.id !in pinnedOrder }
    return pinned + rest
}

private fun matchesCourseQuery(item: CourseCardItem, lowerQuery: String, lang: String): Boolean {
    if (lowerQuery.isEmpty()) return true
    if (item.title[lang].lowercase().contains(lowerQuery)) return true
    if (item.summary[lang].lowercase().contains(lowerQuery)) return true
    if (item.tags.any { it.lowercase().contains(lowerQuery) }) return true
    return "hsk ${item.level}".contains(lowerQuery) || "hsk${item.level}".contains(lowerQuery)
}

private fun mergeLocalized(primary: LocalizedText?, fallback: LocalizedText): LocalizedText {
    val p = primary?.values.orEmpty()
    val f = fallback.values
    if (p.isEmpty()) return fallback
    if (f.isEmpty()) return primary ?: LocalizedText.Empty
    // 优先使用新版目录的多语标题（含多语言译文），缺失语言键由槽位本地文案兜底。
    return LocalizedText(f + p)
}

private fun inferCourseTrackFromTags(tags: List<String>): String {
    val lowered = tags.map { it.trim().lowercase() }
    return when {
        lowered.any { it == "scenario:workplace" || it == "purpose:work" || it == "purpose:micro" } -> Purpose.WORK
        lowered.any { it == "scenario:exam" || it == "purpose:exam" || it == "purpose:mock" } -> Purpose.EXAM
        lowered.any { it == "scenario:daily" || it == "purpose:textbook" } -> Purpose.DAILY
        else -> ""
    }
}

private fun DiscoveredCourse.toDetail(): DiscoveredCourseDetail = DiscoveredCourseDetail(
    courseId = courseId,
    packId = packId,
    title = title,
    level = level,
    contentVersion = contentVersion,
    version = version,
)

private suspend fun <T> safe(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
