package com.echinese.feature.learn.study

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.discovery.DiscoveryItemDto
import com.echinese.core.data.discovery.DiscoverySurfaceResponseDto
import com.echinese.core.data.discovery.DiscoverySurfaces

internal data class HomeDiscoverySnapshot(
    val spotlightCourseCoverUrl: String? = null,
    val spotlightExamCoverUrl: String? = null,
    val feedItems: List<DiscoveryItemDto> = emptyList(),
)

internal suspend fun loadHomeDiscoverySnapshot(
    repos: Repositories,
    locale: String,
    primaryGoal: String,
): HomeDiscoverySnapshot {
    val surface: DiscoverySurfaceResponseDto = homeSafeOrNull {
        repos.discovery?.surface(
            surface = DiscoverySurfaces.HOME_RECOMMENDED,
            locale = locale,
            scenario = primaryGoal,
        )
    } ?: return HomeDiscoverySnapshot()

    val allItems = surface.sections.flatMap { it.items }
    val spotlightItems = surface.sections.firstOrNull { it.slug == "spotlight" }?.items ?: allItems
    val courseCover = spotlightItems.firstOrNull { it.kind == "course" && !it.coverUrl.isNullOrBlank() }?.coverUrl
    val examCover = spotlightItems.firstOrNull { it.kind == "exam" && !it.coverUrl.isNullOrBlank() }?.coverUrl

    val seen = LinkedHashSet<String>()
    val activeBand = mutableListOf<DiscoveryItemDto>()
    val sunkBand = mutableListOf<DiscoveryItemDto>()
    for (item in allItems) {
        val key = item.itemKey.ifBlank { "${item.kind}:${item.id}" }
        if (item.id.isBlank() || !seen.add(key)) continue
        val completed = item.band >= 2 || item.userState.status == "completed"
        if (completed) sunkBand += item else activeBand += item
    }
    return HomeDiscoverySnapshot(
        spotlightCourseCoverUrl = courseCover,
        spotlightExamCoverUrl = examCover,
        feedItems = (activeBand + sunkBand).take(12),
    )
}
