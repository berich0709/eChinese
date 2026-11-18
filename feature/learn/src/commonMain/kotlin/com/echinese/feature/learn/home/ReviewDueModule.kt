package com.echinese.feature.learn.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.learning.ReviewQueue
import com.echinese.core.model.route.Route
import kotlinx.serialization.json.JsonObject

/**
 * 学习页底部「复习」模块（type = review_due）。
 * 到期数取 [com.echinese.core.data.api.LearningRepository.reviewQueue] 的 dueToday；点击进入复习页。
 */
class ReviewDueModule(private val repos: Repositories) : HomeModule {
    override val type: String = "review_due"

    @Composable
    override fun Content(config: JsonObject, nav: Navigator) {
        val queueFlow = remember(repos) { repos.learning.reviewQueue() }
        val queue by queueFlow.collectAsState(initial = ReviewQueue())
        ReviewDueCard(
            dueCount = queue.dueToday.size,
            onClick = { nav.go(Route.ReviewRoute("due")) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
