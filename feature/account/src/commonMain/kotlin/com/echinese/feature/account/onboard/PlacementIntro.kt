package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 定级测试说明页（[Route.QuickCheckRoute]）：说明「约 8 分钟、听读写都有、可以跳过」，再开始或跳过。
 * 首次使用在「学过一些」分支才走到这里；「完全零基础」分支跳过本页，直接进结果页。
 *
 * 「开始」用 OnboardModel 的 [placementLessonRoute] 找该级别的定级卷，把它作为 placement 题组交给课时页播放；
 * 走完最后一题后课时页自己交卷并进结果页（[Route.PlanResultRoute]）。
 * 「跳过」不写级别（非考级目的按初学者写 1），清空返回栈回学习页（[LEARN_TAB]）。
 * 书房「定级测试」书直接复用同一份界面（[PlacementIntroScreen]），跳过时回到书架。
 */
class PlacementIntroEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer? = null,
    private val clock: Clock = Clock { 0L },
) : ScreenEntry {
    override val route: KClass<out Route> = Route.QuickCheckRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val cloudApi = repos.cloudPlacement
        if (cloudApi != null) {
            CloudPlacementFlowContent(
                repos = repos,
                cloudApi = cloudApi,
                audio = audio,
                clock = clock,
                nav = nav,
            )
            return
        }
        val scope = rememberCoroutineScope()
        val goal by repos.study.goal().collectAsState()
        val purpose = Purpose.primary(goal?.purposes.orEmpty())
        // 开始 / 跳过都只处理一次（快速连点不会开两次课）。
        var busy by remember(repos) { mutableStateOf(false) }
        PlacementIntroScreen(
            onboard = true,
            purpose = purpose,
            onBack = { if (!busy) nav.back() },
            onStart = {
                if (!busy) {
                    busy = true
                    scope.launch {
                        val level = repos.study.goal().value?.level ?: DEFAULT_LEVEL
                        val lesson = placementLessonRoute(repos, level, purpose)
                        if (lesson != null) {
                            nav.go(lesson)
                        } else {
                            // 没有可播放的定级卷：按「跳过」处理，不让用户卡在说明页。
                            finishWithoutPlacement(repos)
                            nav.replaceAll(LEARN_TAB, emptyList())
                        }
                        busy = false
                    }
                }
            },
            onSkip = {
                if (!busy) {
                    busy = true
                    scope.launch {
                        finishWithoutPlacement(repos)
                        nav.replaceAll(LEARN_TAB, emptyList())
                        busy = false
                    }
                }
            },
        )
    }
}

/**
 * 跳过定级：非考级目的把当前级别写成初学者（[SKIPPED_PLACEMENT_LEVEL]），考级目的的目标级别不动。
 * 写失败不影响流程（结果页 / 目标页仍可再写）。
 */
internal suspend fun finishWithoutPlacement(repos: Repositories) {
    val goal = repos.study.goal().value ?: return
    loadOrNull { repos.study.setGoal(goalAfterPlacement(goal, null)) }
}

/**
 * 定级测试说明页的内容（首次使用与书房「定级测试」书共用）。
 * [onboard] 为 true 时顶部显示三步进度条；颜色 / 圆角 / 间距全部来自 LocalTokens。
 */
@Composable
internal fun PlacementIntroScreen(
    onBack: () -> Unit,
    onStart: () -> Unit,
    onSkip: () -> Unit,
    onboard: Boolean = true,
    purpose: String = Purpose.EXAM,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val normalized = Purpose.normalize(purpose).takeIf { it in Purpose.ALL } ?: Purpose.EXAM
    val badgeTone = when (normalized) {
        Purpose.WORK -> BadgeTone.Gold
        Purpose.DAILY -> BadgeTone.Ok
        else -> BadgeTone.Exam
    }
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(EIcons.ChevL, strings["account.onboard.back"], onBack)
            }
            if (onboard) OnboardProgress(OnboardStep.Placement)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page)
                    .padding(top = t.spacing.xs, bottom = t.spacing.md),
            ) {
                StatusBadge(text = strings["account.onboard.placement.badge.$normalized"], tone = badgeTone)
                Spacer(Modifier.height(t.spacing.sm))
                EText(
                    text = strings["account.onboard.placement.title.$normalized"],
                    style = TextStyles.SerifDisplay,
                    color = t.colors.ink,
                )
                Spacer(Modifier.height(t.spacing.sm))
                EText(
                    text = strings["account.onboard.placement.focus.$normalized"],
                    style = TextStyles.Body,
                    color = t.colors.ink2,
                )
                Spacer(Modifier.height(t.spacing.xs))
                EText(
                    text = strings.format("account.onboard.placement.body", PLACEMENT_MINUTES),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
                Spacer(Modifier.height(t.spacing.xl))
                ECard(
                    modifier = Modifier.fillMaxWidth(),
                    radius = t.radii.lg,
                    padding = PaddingValues(t.spacing.lg),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EIcon(EIcons.Clock, t.colors.brand, size = 22.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                            EText(
                                text = strings.format("account.onboard.placement.minutes", PLACEMENT_MINUTES),
                                style = TextStyles.Title,
                                color = t.colors.ink,
                            )
                            EText(
                                text = strings["account.onboard.placement.note"],
                                style = TextStyles.Small,
                                color = t.colors.muted,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(t.spacing.xl))
                PrimaryButton(
                    text = strings["account.onboard.placement.start"],
                    onClick = onStart,
                )
                GhostButton(
                    text = strings["account.onboard.placement.skip"],
                    onClick = onSkip,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
