package com.echinese.feature.profile.me

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.launch

/**
 * 「我的」Tab 的 v2 页面（P24）：目标、本周记录、提分曲线、周报、收藏与设置。
 *
 * 只依赖 [RepositoriesV2] 的 v2 数据；昵称与设置仍来自 v1 的 [AccountRepository] / [SettingsRepository]。
 * 本卡先不注册到 Plugins.tabs（V-19 统一切换），由截图测试直接渲染 [Root]。
 */
class MeTab(
    private val repos: RepositoriesV2,
    private val account: AccountRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) : TabEntry {
    override val type = "me"
    override val labelKey = "profile.me.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Me, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos, account, settings, clock) { MeModel(repos, account, settings, clock) }
        val state by model.state.collectAsState(MeUiState())
        val scope = rememberCoroutineScope()
        MeScreen(
            state = state,
            nav = nav,
            demo = repos.demo,
            onUiLang = { lang -> scope.launch { model.selectUiLang(lang) } },
            onExplainLang = { lang -> scope.launch { model.selectExplainLang(lang) } },
            onPinyinDisplay = { value -> scope.launch { model.selectPinyinDisplay(value) } },
            onSoundOn = { on -> scope.launch { model.selectSoundOn(on) } },
            onHapticsOn = { on -> scope.launch { model.selectHapticsOn(on) } },
            onReminderMinute = { minute -> scope.launch { model.selectReminderMinute(minute) } },
        )
    }
}
