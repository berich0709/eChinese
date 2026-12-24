package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.UserProfile
import com.echinese.core.designsystem.components.basic.AvatarImage
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.settings.SettingsGroup
import com.echinese.core.designsystem.components.settings.SettingsRow
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.config.SupportContact
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Links
import com.echinese.core.platform.api.NoopLinks
import kotlinx.coroutines.launch

/** 「我的」页里的底部面板：联系老师与个人资料编辑。 */
internal enum class MeSheet { Contact, Profile }

/**
 * 「我的」Tab（产品设计 v1，docs/sop/19 第 07 节）：
 * 头部（头像、名字、目的 · 相当于 HSK x）→ 学习足迹卡（连续天数、本周分钟、学会的词、14 天日历、周报）
 * → 我的学习组（目的、课程、每天目标、考试日期、成绩单与证书）→ 兑换码 / 机构、联系老师、设置。
 *
 * 整页一个 LazyColumn。
 * 语言 / 皮肤 / 声音 / 提醒面板从设置页（[SettingsScreen]）打开，这里不再有二级菜单。
 */
@Composable
internal fun MeScreen(
    state: MeUiState,
    nav: Navigator,
    links: Links = NoopLinks,
    profile: UserProfile = UserProfile(),
    onRefreshProfile: suspend () -> Unit = {},
    onUpdateName: suspend (String) -> UpdateNameResult = { UpdateNameResult.Saved },
    onSaveProfile: (suspend (ProfileDraft, ProfileDraft) -> ProfileSaveResult)? = null,
    onPickAvatar: (suspend () -> AvatarUploadUiResult?)? = null,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<MeSheet?>(null) }
    var savingName by remember { mutableStateOf(false) }
    var uploadingAvatar by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    val openReport: (() -> Unit)? = if (state.week.isBlank()) {
        null
    } else {
        { nav.go(Route.WeeklyReportRoute(state.week)) }
    }
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        if (state.loaded) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = t.spacing.page,
                    end = t.spacing.page,
                    top = t.spacing.xs,
                    bottom = t.spacing.xxl,
                ),
                verticalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                item(key = "me-header") {
                    MeHeader(
                        state = state,
                        nav = nav,
                        onEditProfile = {
                            sheet = MeSheet.Profile
                            scope.launch { onRefreshProfile() }
                        },
                    )
                }
                item(key = "me-assets") { MeAssetsGrid(state, nav) }
                item(key = "me-footprint") { FootprintCard(state, onReport = openReport) }
                item(key = "me-study") { MeStudyGroup(state, nav) }
                item(key = "me-other") { MeOtherGroup(state, nav, onContact = { sheet = MeSheet.Contact }) }
            }
        }
        when (sheet) {
            MeSheet.Contact -> ContactSheet(
                support = state.support,
                displayName = state.displayName,
                level = state.goal?.level,
                links = links,
                onDismiss = { sheet = null },
                onMissing = { message -> toast = message },
            )

            MeSheet.Profile -> ProfileEditSheet(
                displayName = state.displayName,
                email = state.email,
                avatarUrl = state.avatarUrl,
                profile = profile,
                busy = savingName,
                uploadingAvatar = uploadingAvatar,
                onPickAvatar = {
                    val picker = onPickAvatar
                    if (!uploadingAvatar && !savingName && picker != null) {
                        scope.launch {
                            uploadingAvatar = true
                            val result = try {
                                picker()
                            } finally {
                                uploadingAvatar = false
                            }
                            when (result) {
                                is AvatarUploadUiResult.Uploaded -> toast = s["profile.v6.edit.avatar.updated"]
                                is AvatarUploadUiResult.Failed -> toast = s[result.messageKey]
                                null -> Unit
                            }
                        }
                    } else if (picker == null) {
                        toast = s["profile.v6.edit.avatar.unavailable"]
                    }
                },
                onSave = { original, draft ->
                    if (!savingName && !uploadingAvatar) {
                        scope.launch {
                            savingName = true
                            try {
                                if (onSaveProfile != null) {
                                    when (val result = onSaveProfile(original, draft)) {
                                        is ProfileSaveResult.Saved -> {
                                            sheet = null
                                            toast = s["profile.v6.edit.saved"]
                                        }

                                        is ProfileSaveResult.Failed -> toast = s[result.messageKey]
                                    }
                                } else {
                                    when (val result = onUpdateName(draft.displayName)) {
                                        UpdateNameResult.Saved -> {
                                            sheet = null
                                            toast = s["profile.v6.edit.saved"]
                                        }

                                        is UpdateNameResult.Failed -> toast = s[result.messageKey]
                                    }
                                }
                            } finally {
                                savingName = false
                            }
                        }
                    }
                },
                onDismiss = { if (!savingName && !uploadingAvatar) sheet = null },
            )

            null -> Unit
        }
        Toast(
            message = toast.orEmpty(),
            visible = toast != null,
            onDismiss = { toast = null },
        )
    }
}

/**
 * 头像、名字与「目的 · 相当于 HSK x」；右上角齿轮进设置页。
 * 游客点头像 / 名字整块直接进登录页（12-07 跟进项）；已登录时保持原样不可点。
 */
@Composable
private fun MeHeader(state: MeUiState, nav: Navigator, onEditProfile: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val name = state.displayName.trim().ifBlank { s["profile.me.guest"] }
    val initial = name.firstOrNull()?.uppercaseChar()?.toString().orEmpty().ifEmpty { "?" }
    val levelLine = headerLevelLine(state.equivalentLevel, state.levelPercent, s)
    val canDo = state.canDo[s.lang].trim()
    val guestClickModifier = if (state.guest) {
        val source = remember { MutableInteractionSource() }
        Modifier
            .pressable(source, enabled = true)
            .clickable(
                interactionSource = source,
                indication = null,
                role = Role.Button,
                onClick = { nav.go(Route.LoginRoute("save_progress")) },
            )
    } else {
        Modifier
    }
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.xs, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        Row(
            Modifier.weight(1f).then(guestClickModifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            AvatarImage(
                url = if (state.guest) null else state.avatarUrl,
                initial = initial,
                size = AvatarSize,
                contentDescription = name,
            )
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(name, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                if (state.guest) {
                    EText(
                        text = s["profile.me.guest.login_hint"],
                        style = TextStyles.Small,
                        color = t.colors.brandInk,
                        maxLines = 2,
                    )
                } else if (state.email.isNotBlank()) {
                    EText(
                        text = state.email,
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
                if (levelLine.isNotEmpty()) {
                    EText(levelLine, style = TextStyles.Small, color = t.colors.brandInk, maxLines = 1)
                }
                if (canDo.isNotEmpty()) {
                    EText(canDo, style = TextStyles.Small, color = t.colors.muted, maxLines = 2)
                }
            }
        }
        if (!state.guest) {
            IconButton(
                icon = EIcons.Pen,
                contentDescription = s["profile.v6.edit.title"],
                onClick = onEditProfile,
            )
        }
        IconButton(
            icon = EIcons.Bell,
            contentDescription = s["profile.v6.notif"],
            onClick = { nav.go(Route.NotificationsRoute) },
        )
        IconButton(
            icon = EIcons.Gear,
            contentDescription = s["profile.me.row.settings"],
            onClick = { nav.go(Route.SettingsRoute) },
        )
    }
}

/** 我的学习组：目的 / 课程 / 每天目标 / 考试日期 / 成绩单与证书。 */
@Composable
private fun MeStudyGroup(state: MeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val goal = state.goal
    SettingsGroup(title = s["profile.me.study.title"]) {
        SettingsRow(
            label = s["profile.me.row.purpose"],
            value = purposeLabels(goal?.purposes.orEmpty(), s).ifBlank { s["profile.me.value.none"] },
            onClick = { nav.go(Route.PurposeRoute) },
        )
        SettingsRow(
            label = s["profile.me.row.course"],
            value = state.courseTitle[s.lang].ifBlank { s["profile.me.value.none"] },
            onClick = if (state.courseId.isBlank()) null else {
                { nav.go(Route.CourseRoute(state.courseId)) }
            },
        )
        SettingsRow(
            label = s["profile.me.row.daily"],
            value = goal?.let { s.format("profile.me.row.daily_value", it.dailyMinutes) }
                ?: s["profile.me.value.none"],
            onClick = { nav.go(Route.GoalRoute()) },
        )
        SettingsRow(
            label = s["profile.me.row.exam"],
            value = state.examMs?.let { s.formatDate(it) } ?: s["profile.me.value.none"],
            onClick = { nav.go(Route.GoalRoute()) },
        )
        SettingsRow(
            label = s["profile.me.row.transcript"],
            value = null,
            onClick = { nav.go(Route.ScoreRoute) },
        )
    }
}

/** 兑换码 / 机构、联系老师（support 全空时隐藏）、设置。 */
@Composable
private fun MeOtherGroup(state: MeUiState, nav: Navigator, onContact: () -> Unit) {
    val s = LocalStrings.current
    SettingsGroup {
        SettingsRow(
            label = s["profile.me.row.redeem"],
            onClick = { nav.go(Route.UnlockRoute(emptyList())) },
        )
        if (state.support.any) {
            SettingsRow(
                label = s["profile.me.row.contact"],
                value = contactValue(state.support, s),
                onClick = onContact,
            )
        }
        SettingsRow(
            label = s["profile.me.row.settings"],
            onClick = { nav.go(Route.SettingsRoute) },
        )
    }
}

private val AvatarSize = 52.dp

/** 学习 Tab 的 id（StudyTab.type）：退出登录后清掉各 Tab 的返回栈。 */
internal const val LEARN_TAB = "learn"

/** 联系老师行右侧的渠道：优先 WhatsApp，其次 LINE，最后邮箱（support.any 已保证至少一个）。 */
internal fun contactValue(support: SupportContact, strings: Strings): String =
    when {
        !support.whatsapp.isNullOrBlank() -> strings["profile.me.contact.whatsapp"]
        !support.line.isNullOrBlank() -> strings["profile.me.contact.line"]
        else -> strings["profile.me.contact.email"]
    }
