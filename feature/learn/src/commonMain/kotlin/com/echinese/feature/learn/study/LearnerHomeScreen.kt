package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.ext.Navigator

/**
 * Figma `M-H1-Editorial` / `M-H1-Pop` / `M-H1-Sheet` 移动端首页：
 * - 顶部问候 +「今日 X/Y 课 · 工作台 ›」胶囊（点击弹出单层工作台抽屉）+ 在线模考安全网与最近出分提示
 * - 动态策略舞台 [HomeHeroSpotlight]（支持 CMS `home_notice` 运营专题帧）
 * - 5 分钟速练横向海报流 [HomeQuickPracticeRail]
 * - 3 分钟双维摸底条 + 学考双轨精选 + 2 列瀑布探索小卡 [HomeDualTrackSection]
 */
@Composable
internal fun LearnerHomeScreen(
    state: LearnerHomeUiState,
    nav: Navigator,
    online: Boolean = true,
    homeModules: List<HomeModule> = emptyList(),
    config: ConfigRepository? = null,
    onRetry: () -> Unit = {},
) {
    val t = LocalTokens.current
    val appConfig by (config?.config)?.collectAsState() ?: remember { mutableStateOf(AppConfig()) }
    var workbenchOpen by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "greeting") {
                HomeGreetingSection(
                    state = state,
                    nav = nav,
                    onOpenWorkbench = { workbenchOpen = true },
                )
            }

            if (state.loadFailed) {
                item(key = "error") {
                    LearnerCalloutBar(
                        text = str("learner.home.partial_error"),
                        tone = LearnerCalloutTone.Info,
                        trailing = {
                            LearnerPillCta(
                                text = str("learner.home.retry"),
                                style = LearnerPillStyle.Soft,
                                onClick = onRetry,
                            )
                        },
                    )
                }
            }

            if (!state.loaded) {
                item(key = "skeleton") {
                    LearnerSurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SkeletonBlock(Modifier.fillMaxWidth(0.5f).height(22.dp))
                            SkeletonBlock(Modifier.fillMaxWidth(0.85f).height(16.dp))
                            SkeletonBlock(Modifier.fillMaxWidth(0.65f).height(16.dp))
                        }
                    }
                }
            } else {
                item(key = "hero") {
                    HomeHeroSpotlight(
                        hero = state.hero,
                        reviewDueCount = state.reviewDueCount,
                        activeMistakeCount = state.activeMistakeCount,
                        signedIn = state.signedIn,
                        primaryGoal = state.primaryGoal,
                        daysUntilExam = state.daysUntilExam,
                        dailyGoalMet = state.dailyGoalMet,
                        latestExamFailed = state.latestOnlineExam?.passed == false,
                        cmsNotices = state.cmsNotices,
                        nav = nav,
                    )
                }

                // 100% 对齐最新 Web HOME_LAYOUT_REGISTRY：
                // 1) Hero 下方零横条打断（摸底状态与最近成绩收纳进工作台抽屉）；
                // 2) 游客与备考视角先推「学考双轨精选」再跟「5 分钟速练」，职场/日常在学视角优先推「5 分钟速练」。
                val dualTrackFirst = !state.signedIn || state.primaryGoal == "exam" || !state.hasAnyActivity
                if (dualTrackFirst) {
                    item(key = "dual_track") {
                        HomeDualTrackSection(state = state, nav = nav)
                    }
                    item(key = "quick_rail") {
                        HomeQuickPracticeRail(
                            reviewDueCount = state.reviewDueCount,
                            signedIn = state.signedIn,
                            nav = nav,
                        )
                    }
                } else {
                    item(key = "quick_rail") {
                        HomeQuickPracticeRail(
                            reviewDueCount = state.reviewDueCount,
                            signedIn = state.signedIn,
                            nav = nav,
                        )
                    }
                    item(key = "dual_track") {
                        HomeDualTrackSection(state = state, nav = nav)
                    }
                }
            }

            if (homeModules.isNotEmpty() && appConfig.homeModules.isNotEmpty()) {
                item(key = "home_modules") {
                    val byType = homeModules.associateBy { it.type }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        appConfig.homeModules.forEach { spec ->
                            byType[spec.type]?.Content(spec.config, nav)
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(12.dp))
            }
        }

        BottomSheet(
            visible = workbenchOpen,
            onDismiss = { workbenchOpen = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                LearnerSectionHead(
                    title = str("learner.home.workbench_sheet_title"),
                    trailing = {
                        LearnerPillCta(
                            text = str("learner.me.close_theme_store"),
                            style = LearnerPillStyle.Outline,
                            onClick = { workbenchOpen = false },
                        )
                    },
                )
                HomeWorkbenchSection(
                    state = state,
                    online = online,
                    nav = nav,
                    onDismissSheet = { workbenchOpen = false },
                )
            }
        }
    }
}
