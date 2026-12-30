package com.echinese.feature.practice.reviewtab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Figma `M-R1` 沉浸态 3 分钟纯汉字盲认微复习二级页（[Route.MicroReviewRoute]）：
 * 插件自声明 `shellMode = Immersive`，优先接入真实 FSRS `GET /v1/learning/review/queue` 与幂等离线队列提交。
 */
class MicroReviewEntry(
    private val repos: Repositories,
    private val clock: Clock,
    private val onlineFlow: StateFlow<Boolean>? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.MicroReviewRoute::class
    override val fullScreen: Boolean = true
    override val shellMode: ScreenShellMode = ScreenShellMode.Immersive
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        InterceptBack { nav.back() }
        val model = remember(repos) { ReviewMistakesModel(repos, clock) }
        val data by model.state.collectAsState(initial = model.last)
        val online = onlineFlow?.collectAsState()?.value ?: true
        val scope = rememberCoroutineScope()
        val c = LocalTokens.current.colors

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.card)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                LearnerBackLink(text = str("nav.back"), onClick = nav::back)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                ReviewPageScreen(
                    data = data,
                    online = online,
                    clock = clock,
                    nav = nav,
                    onRate = { card, rating, durationMs ->
                        scope.launch { model.submitRating(card, rating, durationMs) }
                    },
                    onSuspend = { card ->
                        scope.launch { model.suspendCard(card) }
                    },
                    onAnotherRound = model::reload,
                )
            }
        }
    }
}
