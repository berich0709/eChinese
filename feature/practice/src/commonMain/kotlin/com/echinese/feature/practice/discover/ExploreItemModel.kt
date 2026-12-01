package com.echinese.feature.practice.discover

import com.echinese.core.data.api.ExploreRepository
import com.echinese.core.model.explore.ExploreFeed
import com.echinese.core.model.explore.ExploreItem

/**
 * 内容详情（[com.echinese.core.model.route.Route.ExploreItemRoute]）的取数：
 * 从探索内容流按 id 找一条；仓库失败时退回内置示例 [ExploreFeed.DEFAULT]，找不到就是「内容不存在」。
 */
internal data class ExploreItemUiState(
    val loaded: Boolean = false,
    val item: ExploreItem? = null,
)

internal class ExploreItemModel(private val explore: ExploreRepository) {
    suspend fun load(itemId: String): ExploreItemUiState {
        val feed = loadDiscoverOrNull { explore.feed() } ?: ExploreFeed.DEFAULT
        return ExploreItemUiState(loaded = true, item = findExploreItem(feed, itemId))
    }
}

/** 按 id 在内容流里找一条（纯函数，单测直接调用）。 */
internal fun findExploreItem(feed: ExploreFeed, itemId: String): ExploreItem? =
    feed.items.firstOrNull { it.id == itemId }
