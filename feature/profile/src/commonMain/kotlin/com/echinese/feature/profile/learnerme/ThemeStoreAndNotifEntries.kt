package com.echinese.feature.profile.learnerme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.cms.CmsNotification
import com.echinese.core.data.cms.CmsPlacement
import com.echinese.core.data.cms.CmsPlacementAction
import com.echinese.core.data.cms.CmsSlots
import com.echinese.core.data.exam.formatIsoMillis
import com.echinese.core.designsystem.components.learner.FigmaDynamicStrategyHero
import com.echinese.core.designsystem.components.learner.FigmaHeroSlide
import com.echinese.core.designsystem.components.learner.FigmaTwoTierThemeSelector
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerCoverArt
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.localDate
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.LocalHasShellBackBar
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlin.reflect.KClass

/**
 * Figma `M-TS1a / M-TS1b` 独立两级双主题商店页（[Route.ThemeStoreRoute]）。
 */
class ThemeStoreEntry(
    private val repos: Repositories,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.ThemeStoreRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val ownerTab: String = "me"
    override val skinTier: Int = 1

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val settings by repos.settings.settings.collectAsState()
        val scope = rememberCoroutineScope()
        val c = LocalTokens.current.colors
        val s = LocalStrings.current

        val hasShellBack = LocalHasShellBackBar.current
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(c.bg),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!hasShellBack) {
                item(key = "back") {
                    LearnerBackLink(text = str("nav.back"), onClick = nav::back)
                }
            }
            item(key = "title") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EText(
                        text = str("learner.figma.ts_title"),
                        style = TextStyles.H1.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                    )
                    EText(text = str("learner.figma.ts_subtitle"), style = TextStyles.Small, color = c.ink2)
                }
            }
            item(key = "live_preview") {
                FigmaDynamicStrategyHero(
                    slides = listOf(
                        FigmaHeroSlide(
                            id = "preview",
                            tabLabel = str("learner.figma.ts_preview_badge"),
                            eyebrow = str("learner.figma.ts_preview_badge"),
                            title = str("learner.figma.ts_preview_title"),
                            subtitle = str("learner.figma.ts_preview_sub"),
                            primaryLabel = str("learner.figma.ts_preview_cta"),
                            onPrimary = { nav.switchTab("learn") },
                            coverArt = LearnerCoverArt.MarketWarm,
                        ),
                    ),
                )
            }
            item(key = "selector") {
                LearnerSurfaceCard(gap = 14.dp) {
                    FigmaTwoTierThemeSelector(
                        activeSkinId = settings.skinId,
                        darkModeValue = settings.darkMode,
                        editorialTitle = str("learner.figma.ts_editorial_title"),
                        editorialDesc = str("learner.figma.ts_editorial_desc"),
                        popTitle = str("learner.figma.ts_pop_title"),
                        popDesc = str("learner.figma.ts_pop_desc"),
                        colorwaySectionTitle = str("learner.figma.ts_colorways"),
                        modeSectionTitle = str("learner.figma.ts_mode"),
                        lightLabel = str("learner.figma.ts_light"),
                        darkLabel = str("learner.figma.ts_dark"),
                        systemLabel = str("learner.figma.ts_system"),
                        skinLabelFor = { id -> s["profile.skin.$id"] },
                        onSelectSkin = { skinId ->
                            scope.launch { repos.settings.update { it.copy(skinId = skinId) } }
                        },
                        onSelectDarkMode = { mode ->
                            scope.launch { repos.settings.update { it.copy(darkMode = mode) } }
                        },
                    )
                }
            }
        }
    }
}

private data class NotifCardUi(
    val id: String,
    val title: String,
    val body: String,
    val cta: String,
    val onAction: () -> Unit,
)

private data class NotifRemoteSnapshot(
    val cmsNotifications: List<CmsNotification> = emptyList(),
    val cmsNotices: List<CmsPlacement> = emptyList(),
    val dueReviewCount: Int = 0,
)

/**
 * Figma 顶栏铃铛对应的学习提醒与动态通知中心（[Route.NotificationsRoute]）：
 * 拉取真实 `repos.cms?.placements("home_notice", locale)` 公告 + 真实待复习数 + 考期倒计时，
 * 「全部标为已读」写入 `notificationsReadAt` 持久化并自动同步云端偏好。
 */
class NotificationsEntry(
    private val repos: Repositories,
    private val clock: Clock = Clock { 1_766_000_000_000L },
) : ScreenEntry {
    override val route: KClass<out Route> = Route.NotificationsRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val ownerTab: String = "me"
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val settings by repos.settings.settings.collectAsState()
        val session by repos.account.session.collectAsState()
        val signedIn = session != null && session?.guest == false
        val scope = rememberCoroutineScope()
        val c = LocalTokens.current.colors
        val s = LocalStrings.current

        val remote by produceState(NotifRemoteSnapshot(), repos, settings.uiLang, signedIn) {
            val cmsNotifs = safeNotifCall {
                repos.cms?.notifications(locale = settings.uiLang, scenario = settings.primaryGoal, limit = 12)
            }.orEmpty()
            val notices = if (cmsNotifs.isEmpty()) {
                safeNotifCall {
                    repos.cms?.placements(slot = CmsSlots.HOME_BANNER, locale = settings.uiLang, limit = 5)
                }.orEmpty()
            } else {
                emptyList()
            }
            val cloudDue = if (signedIn) safeNotifCall { repos.cloudLearning?.reviewSummary()?.dueCount } else null
            val nowMs = clock.nowMs()
            val localDue = safeNotifCall { repos.study.knowledgeStates().firstOrNull() }
                ?.values
                ?.count { !it.familiar && (it.due == null || (it.due ?: 0L) <= nowMs) }
                ?: 0
            value = NotifRemoteSnapshot(
                cmsNotifications = cmsNotifs,
                cmsNotices = notices,
                dueReviewCount = cloudDue ?: localDue,
            )
        }

        val nowMs = clock.nowMs()
        val examCountdown = remember(settings.targetExamDate, nowMs) {
            val raw = settings.targetExamDate?.trim()?.takeIf { it.isNotEmpty() } ?: return@remember null
            val parsed = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return@remember null
            val left = localDate(nowMs, TimeZone.currentSystemDefault()).daysUntil(parsed).coerceAtLeast(0)
            parsed.toString() to left
        }

        val cards = buildList {
            remote.cmsNotifications.forEach { n ->
                add(
                    NotifCardUi(
                        id = n.id,
                        title = n.title,
                        body = n.body,
                        cta = n.ctaLabel?.takeIf { it.isNotBlank() } ?: s["learner.figma.notif_open_cta"],
                        onAction = { dispatchCmsAction(n.action, nav) },
                    ),
                )
            }
            remote.cmsNotices.forEach { notice ->
                add(
                    NotifCardUi(
                        id = "cms:${notice.id}",
                        title = notice.title,
                        body = notice.subtitle.orEmpty(),
                        cta = notice.ctaLabel?.takeIf { it.isNotBlank() } ?: s["learner.figma.notif_open_cta"],
                        onAction = { dispatchCmsAction(notice.action, nav) },
                    ),
                )
            }
            add(
                NotifCardUi(
                    id = "n-review",
                    title = s["learner.figma.notif_1_title"],
                    body = if (remote.dueReviewCount > 0) {
                        s.format("learner.figma.notif_review_dynamic", remote.dueReviewCount)
                    } else {
                        s["learner.figma.notif_1_body"]
                    },
                    cta = s["learner.figma.notif_1_cta"],
                    onAction = { nav.go(Route.MicroReviewRoute) },
                ),
            )
            add(
                NotifCardUi(
                    id = "n-speaking",
                    title = s["learner.figma.notif_2_title"],
                    body = s["learner.figma.notif_2_body"],
                    cta = s["learner.figma.notif_2_cta"],
                    onAction = { nav.go(Route.SpeakingHubRoute("coffee-tea")) },
                ),
            )
            add(
                NotifCardUi(
                    id = "n-exam",
                    title = s["learner.figma.notif_3_title"],
                    body = if (examCountdown != null) {
                        s.format("learner.figma.notif_exam_dynamic", examCountdown.first, examCountdown.second)
                    } else {
                        s["learner.figma.notif_3_body"]
                    },
                    cta = s["learner.figma.notif_3_cta"],
                    onAction = { nav.switchTab("exam") },
                ),
            )
        }

        val markAllRead: () -> Unit = {
            val allIds = cards.map { it.id }.toSet()
            val nowIso = formatIsoMillis(clock.nowMs())
            scope.launch {
                repos.settings.update { cur ->
                    cur.copy(
                        readNotificationIds = cur.readNotificationIds + allIds,
                        notificationsReadAt = nowIso,
                    )
                }
            }
        }

        val markSingleRead: (String) -> Unit = { id ->
            scope.launch {
                repos.settings.update { cur ->
                    cur.copy(readNotificationIds = cur.readNotificationIds + id)
                }
            }
        }

        val hasNotifShellBack = LocalHasShellBackBar.current
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(c.bg),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!hasNotifShellBack) {
                item(key = "back") {
                    LearnerBackLink(text = str("nav.back"), onClick = nav::back)
                }
            }
            item(key = "header") {
                LearnerSectionHead(
                    title = str("learner.figma.notif_title"),
                    trailing = {
                        LearnerPillCta(
                            text = str("learner.figma.notif_mark_all"),
                            style = LearnerPillStyle.Outline,
                            onClick = markAllRead,
                        )
                    },
                )
            }
            items(cards, key = { it.id }) { item ->
                val isRead = item.id in settings.readNotificationIds || settings.notificationsReadAt != null
                LearnerSurfaceCard(
                    selected = !isRead,
                    onClick = {
                        markSingleRead(item.id)
                        item.onAction()
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        EText(
                            text = item.title,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            style = TextStyles.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = c.ink,
                        )
                        if (!isRead) {
                            LearnerSoftTag(text = str("learner.figma.notif_badge_new"), tone = LearnerTagTone.Gold)
                        }
                    }
                    if (item.body.isNotBlank()) {
                        EText(text = item.body, style = TextStyles.Small, color = c.ink2)
                    }
                    EText(
                        text = item.cta,
                        style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                        color = c.brand,
                    )
                }
            }
        }
    }
}

private fun dispatchCmsAction(action: CmsPlacementAction?, nav: Navigator) {
    when (action?.type) {
        CmsPlacementAction.TYPE_COURSE -> action.courseId?.takeIf { it.isNotBlank() }?.let {
            nav.go(Route.CourseRoute(it))
            return
        }
        CmsPlacementAction.TYPE_CHANNEL, CmsPlacementAction.TYPE_SECTION -> {
            nav.switchTab(if (action.surface == "exam_center") "exam" else "courses")
            return
        }
        CmsPlacementAction.TYPE_EXAM -> action.examId?.takeIf { it.isNotBlank() }?.let {
            nav.go(Route.ExamDetailRoute(it))
            return
        }
        CmsPlacementAction.TYPE_PAGE -> action.slug?.takeIf { it.isNotBlank() }?.let {
            nav.go(Route.StaticPageRoute(it))
            return
        }
        CmsPlacementAction.TYPE_PLACEMENT -> {
            nav.go(Route.QuickCheckRoute())
            return
        }
        CmsPlacementAction.TYPE_PATH -> action.targetSlug?.takeIf { it.isNotBlank() }?.let {
            nav.go(Route.LearningPathRoute(it))
            return
        }
        CmsPlacementAction.TYPE_SEARCH_QUERY -> {
            nav.go(Route.GlobalSearchRoute(action.query.orEmpty()))
            return
        }
    }
    nav.switchTab("learn")
}

private suspend fun <T> safeNotifCall(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
