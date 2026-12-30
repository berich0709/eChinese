package com.echinese.feature.profile.learnerme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.cms.CmsFeedbackRequest
import com.echinese.core.data.settings.OnboardingStore
import com.echinese.core.designsystem.components.learner.LearnerFeedbackBottomSheet
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AvatarPicker
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.NoopAvatarPicker
import com.echinese.core.platform.api.NoopMediaCache
import com.echinese.feature.profile.DEBUG_LONG_PRESS_COUNT
import com.echinese.feature.profile.LocalProfileDebugInfo
import com.echinese.feature.profile.ProfileDebugSheet
import com.echinese.feature.profile.ProfileVersionFooter
import com.echinese.feature.profile.me.AvatarUploadUiResult
import com.echinese.feature.profile.me.syncAccountMe
import com.echinese.feature.profile.me.uploadAccountAvatar
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Web Learner 100% 还原版「我的」Tab（`#/me`，`type = "me"`）：
 * 接入真实头像渲染与 2 步上传（`POST /v1/me/avatar` + `PATCH /v1/me/profile`）、
 * 「账号与安全中心」（`Route.AccountSecurityRoute`）入口、云端偏好同步，
 * 并在底部保留 `ProfileVersionFooter`（连续长按版本号弹出 50 条 `EchineseNet` 脱敏请求诊断面板 + `/health` 探针 + SSE 状态）。
 */
class LearnerMeTab(
    private val repos: Repositories,
    private val clock: Clock,
    private val onlineFlow: StateFlow<Boolean>? = null,
    private val onboarding: OnboardingStore? = null,
    private val authApi: AuthApi? = null,
    private val avatarPicker: AvatarPicker = NoopAvatarPicker,
    private val media: MediaCache = NoopMediaCache,
) : TabEntry {
    override val type: String = "me"
    override val labelKey: String = "profile.me.tab"
    override val showGlobalTopBar: Boolean = false

    private val model = LearnerMeModel(repos, clock, media)

    @Composable
    override fun Icon(selected: Boolean) {
        val c = LocalTokens.current.colors
        EIcon(EIcons.Me, if (selected) c.brand else c.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val state by model.state.collectAsState(initial = model.last)
        val session by repos.account.session.collectAsState()
        val online = onlineFlow?.collectAsState()?.value ?: true
        val debugInfo = LocalProfileDebugInfo.current
        val scope = rememberCoroutineScope()
        val s = LocalStrings.current
        var toastMessage by remember { mutableStateOf<String?>(null) }
        var debugPressCount by remember { mutableIntStateOf(0) }
        var debugOpen by remember { mutableStateOf(false) }
        var feedbackOpen by remember { mutableStateOf(false) }

        LaunchedEffect(session?.userId, authApi) {
            if (session != null && session?.guest == false) {
                syncAccountMe(authApi, repos.account)
            }
        }

        val notifySaved: () -> Unit = {
            toastMessage = s["learner.me.saved_toast"]
        }

        val settings by repos.settings.settings.collectAsState()
        val hasUnreadNotif = settings.notificationsReadAt == null && settings.readNotificationIds.isEmpty()
        val c = LocalTokens.current.colors

        Box(Modifier.fillMaxSize().background(c.bg)) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.bg)
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    EText(
                        text = s["profile.me.tab"],
                        style = TextStyles.H1.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(c.card, CircleShape)
                                .border(1.dp, c.line, CircleShape)
                                .clickable(role = Role.Button) { nav.go(Route.NotificationsRoute) },
                            contentAlignment = Alignment.Center,
                        ) {
                            EIcon(EIcons.Bell, c.ink, size = 18.dp, contentDescription = s["nav.notifications_aria"])
                            if (hasUnreadNotif) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(c.flame, CircleShape),
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(c.card, CircleShape)
                                .border(1.dp, c.line, CircleShape)
                                .clickable(role = Role.Button) { nav.go(Route.SettingsRoute) },
                            contentAlignment = Alignment.Center,
                        ) {
                            EIcon(EIcons.Gear, c.ink, size = 18.dp, contentDescription = s["learner.me.more_settings"])
                        }
                    }
                }
            if (state.loaded) {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "identity") {
                        LearnerMeIdentityCard(
                            state = state,
                            onSignIn = { nav.go(Route.LoginRoute("register_first")) },
                            onPickAvatar = if (state.signedIn && authApi != null) {
                                {
                                    scope.launch {
                                        val dataUrl = avatarPicker.pickAvatarDataUrl() ?: return@launch
                                        toastMessage = when (val res = uploadAccountAvatar(authApi, repos.account, dataUrl)) {
                                            is AvatarUploadUiResult.Uploaded -> s["learner.me.avatar_updated"]
                                            is AvatarUploadUiResult.Failed -> s[res.messageKey]
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                            onOpenAccountSecurity = { nav.go(Route.AccountSecurityRoute) },
                            onOpenSettings = { nav.go(Route.SettingsRoute) },
                            onSignOut = {
                                scope.launch {
                                    model.signOut(authApi)
                                    repos.pendingPlacementClaim?.clearScoreSnapshot()
                                    onboarding?.reset()
                                    nav.replaceAll("learn", emptyList())
                                }
                            },
                        )
                    }
                    item(key = "learning-assets") {
                        LearnerMeAssetsBentoGrid(state = state, nav = nav)
                    }
                    item(key = "preferences") {
                        LearnerMePreferencesCard(
                            state = state,
                            onSelectGoal = { goal ->
                                scope.launch {
                                    model.setPrimaryGoal(goal)
                                    notifySaved()
                                }
                            },
                            onSelectLevel = { level ->
                                scope.launch {
                                    model.setSelfLevel(level)
                                    notifySaved()
                                }
                            },
                            onSelectDailyGoal = { type, target ->
                                scope.launch {
                                    model.setDailyGoal(type, target)
                                    notifySaved()
                                }
                            },
                            onSelectUiLang = { code ->
                                scope.launch { model.setUiLanguage(code) }
                            },
                            onSelectExplainLang = { code ->
                                scope.launch {
                                    model.setExplainLanguage(code)
                                    notifySaved()
                                }
                            },
                            onToggleAlwaysShowTranslation = { enabled ->
                                scope.launch {
                                    model.setAlwaysShowTranslation(enabled)
                                    notifySaved()
                                }
                            },
                            onToggleSoundOn = { enabled ->
                                scope.launch {
                                    model.setSoundOn(enabled)
                                    notifySaved()
                                }
                            },
                        )
                    }
                    item(key = "appearance") {
                        LearnerMeAppearanceCard(
                            state = state,
                            onSelectSkin = { skinId -> scope.launch { model.selectSkin(skinId) } },
                            onSelectDarkMode = { mode -> scope.launch { model.setDarkModeValue(mode) } },
                            onOpenFullStore = { nav.go(Route.ThemeStoreRoute) },
                        )
                    }
                    item(key = "learning-profile") {
                        LearnerMeProfileSummaryCard(
                            selfAssessedLevel = state.selfAssessedLevel,
                            onRerunOnboarding = { nav.go(Route.OnboardingRoute) },
                        )
                    }
                    item(key = "offline-storage") {
                        LearnerMeOfflineStorageCard(
                            state = state,
                            onRemoveCourse = { courseId -> scope.launch { model.removeOfflineCourse(courseId) } },
                            onClearAll = { scope.launch { model.clearAllOfflineCourses() } },
                        )
                    }
                    item(key = "about-legal") {
                        LearnerMeAboutLegalCard(
                            online = online,
                            onOpenStaticPage = { slug -> nav.go(Route.StaticPageRoute(slug)) },
                            onOpenFeedback = { feedbackOpen = true },
                        )
                    }
                    if (debugInfo != null) {
                        item(key = "version-footer") {
                            ProfileVersionFooter(
                                versionCode = debugInfo.appVersionCode,
                                onLongPress = {
                                    debugPressCount += 1
                                    if (debugPressCount >= DEBUG_LONG_PRESS_COUNT) {
                                        debugPressCount = 0
                                        debugOpen = true
                                    }
                                },
                            )
                        }
                    }
                }
            }
            }
            if (debugOpen && debugInfo != null) {
                ProfileDebugSheet(
                    info = debugInfo,
                    onDismiss = { debugOpen = false },
                )
            }
            LearnerFeedbackBottomSheet(
                visible = feedbackOpen,
                onDismiss = { feedbackOpen = false },
                defaultCategory = "suggestion",
                onSubmit = { category, msg ->
                    runCatching {
                        repos.cms?.submitFeedback(
                            CmsFeedbackRequest(
                                category = category,
                                sourceKind = "general",
                                locale = settings.uiLang,
                                message = msg,
                            ),
                        )
                    }.getOrNull() != null
                },
                onResultToast = { ok ->
                    toastMessage = s[if (ok) "learner.fb.sent_toast" else "learner.fb.failed_toast"]
                },
            )
            Toast(
                message = toastMessage.orEmpty(),
                visible = toastMessage != null,
                onDismiss = { toastMessage = null },
            )
        }
    }
}
