package com.echinese.feature.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import kotlinx.coroutines.launch

/**
 * 「我的」Tab。数据来自 [Repositories]；语言和主题直接写回设置流，
 * App 根会立刻换文案 / 换肤，页面不需要额外刷新。
 */
class ProfileTab(private val repos: Repositories) : TabEntry {
    override val type = "me"
    override val labelKey = "profile.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Me, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos) { ProfileModel(repos) }
        val state by model.state.collectAsState(ProfileUiState())
        val scope = rememberCoroutineScope()
        val localProgress = LocalAppProgress.current
        ProfileScreen(
            state = state,
            nav = nav,
            onUiLangSelected = { lang -> scope.launch { model.selectUiLang(lang) } },
            onExplainLangSelected = { lang -> scope.launch { model.selectExplainLang(lang) } },
            onPinyinDisplaySelected = { value -> scope.launch { model.selectPinyinDisplay(value) } },
            onSkinSelected = { skinId -> scope.launch { model.selectSkin(skinId) } },
            onSoundOnChanged = { on -> scope.launch { model.selectSoundOn(on) } },
            onHapticsOnChanged = { on -> scope.launch { model.selectHapticsOn(on) } },
            onReminderMinuteSelected = { minute -> scope.launch { model.selectReminderMinute(minute) } },
            onSignOut = { scope.launch { signOutDemo(localProgress, repos.account, saveProgress = true) } },
            onDiscardSignOut = { scope.launch { signOutDemo(localProgress, repos.account, saveProgress = false) } },
        )
    }
}
