package com.echinese.feature.profile.me

import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DemoDataTools
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.overlay.ConfirmSheet
import com.echinese.core.designsystem.components.overlay.Toast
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

/** 「我的」页里的底部面板：学习目的、联系老师。语言 / 皮肤 / 声音 / 提醒已挪到设置页。 */
internal enum class MeSheet { Purpose, Contact }

/**
 * 「我的」Tab（产品设计 v1，docs/sop/19 第 07 节）：
 * 头部（头像、名字、目的 · 相当于 HSK x）→ 学习足迹卡（连续天数、本周分钟、学会的词、14 天日历、周报）
 * → 我的学习组（目的、课程、每天目标、考试日期、成绩单与证书）→ 兑换码 / 机构、联系老师、设置。
 *
 * 整页一个 LazyColumn；演示包（[DemoDataTools] 不为 null）仍在底部显示演示专区。
 * 语言 / 皮肤 / 声音 / 提醒面板从设置页（[SettingsScreen]）打开，这里不再有二级菜单。
 */
@Composable
internal fun MeScreen(
    state: MeUiState,
    nav: Navigator,
    demo: DemoDataTools?,
    onPurpose: (List<String>) -> Unit,
    links: Links = NoopLinks,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var sheet by remember { mutableStateOf<MeSheet?>(null) }
    var demoBusy by remember { mutableStateOf<DemoAction?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var openLearnAfterToast by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val demoTools = demo
    // 演示数据工具只写本机学习记录；成功后仓库的 Flow 会自己刷新，这里只负责忙碌态与提示。
    val onLoadDemo: () -> Unit = {
        if (demoTools != null && demoBusy == null) {
            openLearnAfterToast = false
            demoBusy = DemoAction.Load
            scope.launch {
                val ok = runDemoAction { demoTools.loadDemoHistory() }
                demoBusy = null
                toast = s[if (ok) "profile.me.demo.loaded" else "profile.me.demo.failed"]
            }
        }
    }
    val onClearDemo: () -> Unit = {
        if (demoTools != null && demoBusy == null) confirmClear = true
    }
    val onClearConfirmed: () -> Unit = {
        confirmClear = false
        if (demoTools != null && demoBusy == null) {
            openLearnAfterToast = false
            demoBusy = DemoAction.Clear
            scope.launch {
                val ok = runDemoAction { demoTools.clearAll() }
                demoBusy = null
                toast = s[if (ok) "profile.me.demo.cleared" else "profile.me.demo.failed"]
                // 清空后学习首页应回到新用户流程（V-10 的「设定目标」引导卡）；
                // 等提示条播完再切 Tab，保证用户能看到「已清空」。
                openLearnAfterToast = ok
            }
        }
    }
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
                item(key = "me-header") { MeHeader(state, nav) }
                item(key = "me-footprint") { FootprintCard(state, onReport = openReport) }
                item(key = "me-study") { MeStudyGroup(state, nav, onPurpose = { sheet = MeSheet.Purpose }) }
                item(key = "me-other") { MeOtherGroup(state, nav, onContact = { sheet = MeSheet.Contact }) }
                if (demoSectionVisible(demoTools)) {
                    item(key = "me-demo") {
                        DemoSection(
                            demo = demoTools,
                            busy = demoBusy,
                            onLoad = onLoadDemo,
                            onClear = onClearDemo,
                        )
                    }
                }
            }
        }
        when (sheet) {
            MeSheet.Purpose -> PurposeSheet(
                selected = state.goal?.purposes.orEmpty(),
                onDismiss = { sheet = null },
                onSave = { purposes ->
                    sheet = null
                    onPurpose(purposes)
                },
            )

            MeSheet.Contact -> ContactSheet(
                support = state.support,
                displayName = state.displayName,
                level = state.goal?.level,
                links = links,
                onDismiss = { sheet = null },
                onMissing = { message -> toast = message },
            )

            null -> Unit
        }
        if (confirmClear) {
            ConfirmSheet(
                title = s["profile.me.demo.clear_title"],
                message = s["profile.me.demo.clear_message"],
                primaryText = s["profile.me.demo.cancel"],
                onPrimary = { confirmClear = false },
                onDismiss = { confirmClear = false },
                dangerText = s["profile.me.demo.clear_confirm"],
                onDanger = onClearConfirmed,
            )
        }
        Toast(
            message = toast.orEmpty(),
            visible = toast != null,
            onDismiss = {
                toast = null
                if (openLearnAfterToast) {
                    openLearnAfterToast = false
                    // 先切到学习 Tab；再调一次让它清空自己的返回栈回到根页
                    // （NavState：再次点当前 Tab 清空到根），保证看到的是首页的「设定目标」引导卡。
                    nav.switchTab(LEARN_TAB)
                    nav.switchTab(LEARN_TAB)
                }
            },
        )
    }
}

/** 头像、名字与「目的 · 相当于 HSK x」；右上角齿轮进设置页。 */
@Composable
private fun MeHeader(state: MeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val name = state.displayName.trim().ifBlank { s["profile.me.guest"] }
    val initial = name.firstOrNull()?.uppercaseChar()?.toString().orEmpty().ifEmpty { "?" }
    val levelLine = headerLevelLine(state.equivalentLevel, state.levelPercent, s)
    val canDo = state.canDo[s.lang].trim()
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.xs, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Box(
            Modifier.size(AvatarSize).clip(CircleShape).background(t.colors.brand),
            contentAlignment = Alignment.Center,
        ) {
            EText(initial, style = TextStyles.HanziS, color = t.colors.onBrand, maxLines = 1)
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            EText(name, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
            if (levelLine.isNotEmpty()) {
                EText(levelLine, style = TextStyles.Small, color = t.colors.brandInk, maxLines = 1)
            }
            if (canDo.isNotEmpty()) {
                EText(canDo, style = TextStyles.Small, color = t.colors.muted, maxLines = 2)
            }
        }
        IconButton(
            icon = EIcons.Gear,
            contentDescription = s["profile.me.row.settings"],
            onClick = { nav.go(Route.SettingsRoute) },
        )
    }
}

/** 我的学习组：目的 / 课程 / 每天目标 / 考试日期 / 成绩单与证书。 */
@Composable
private fun MeStudyGroup(state: MeUiState, nav: Navigator, onPurpose: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val goal = state.goal
    SettingsGroup(title = s["profile.me.study.title"]) {
        SettingsRow(
            label = s["profile.me.row.purpose"],
            value = purposeLabels(goal?.purposes.orEmpty(), s).ifBlank { s["profile.me.value.none"] },
            onClick = onPurpose,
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

/** 学习 Tab 的 id（StudyTab.type）：清空记录后清掉各 Tab 的返回栈。 */
internal const val LEARN_TAB = "learn"

/** 联系老师行右侧的渠道：优先 WhatsApp，其次 LINE，最后邮箱（support.any 已保证至少一个）。 */
internal fun contactValue(support: SupportContact, strings: Strings): String =
    when {
        !support.whatsapp.isNullOrBlank() -> strings["profile.me.contact.whatsapp"]
        !support.line.isNullOrBlank() -> strings["profile.me.contact.line"]
        else -> strings["profile.me.contact.email"]
    }
