package com.echinese.feature.profile.me

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.Links
import com.echinese.core.platform.api.NoopLinks
import com.echinese.feature.profile.LocalConfigRepository
import com.echinese.feature.profile.signOutAccount
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 「我的」Tab 的 repos 页面（P24）：目标、本周记录、提分曲线、周报、收藏与设置。
 *
 * 只依赖 [Repositories] 的 repos 数据；昵称与设置仍来自 v1 的 [AccountRepository] / [SettingsRepository]。
 * 设置页的语言列表来自服务端配置（Y-01）：优先用构造参数 [config]，没有时取 App 根提供的
 * [LocalConfigRepository]（Plugins 注册行不能改），再没有就用内置 AppConfig 默认值。
 */
class MeTab(
    private val repos: Repositories,
    private val account: AccountRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val config: ConfigRepository? = null,
    /** 打开外部链接（联系老师的 WhatsApp / LINE / 邮箱）。 */
    private val links: Links = NoopLinks,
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
        // remember 无条件执行，保证组合槽位顺序稳定；配置仓库优先用构造参数。
        val fallback = remember { StaticConfigRepository() }
        val repository = config ?: LocalConfigRepository.current ?: fallback
        val model = remember(repos, account, settings, clock, repository) {
            MeModel(repos, account, settings, repository, clock)
        }
        val state by model.state.collectAsState(MeUiState())
        val scope = rememberCoroutineScope()
        MeScreen(
            state = state,
            nav = nav,
            demo = repos.demo,
            account = account,
            // 退出登录：演示账号按是否保存进度清空本机记录，其他账号直接退出；完成后清各 Tab 的返回栈。
            onSignOut = { saveProgress ->
                scope.launch {
                    signOutAccount(repos.demo, account, saveProgress)
                    nav.replaceAll(LEARN_TAB)
                }
            },
            links = links,
            onUiLang = { lang -> scope.launch { model.selectUiLang(lang) } },
            onExplainLang = { lang -> scope.launch { model.selectExplainLang(lang) } },
            onPinyinDisplay = { value -> scope.launch { model.selectPinyinDisplay(value) } },
            onSkin = { skinId -> scope.launch { model.selectSkin(skinId) } },
            onSoundOn = { on -> scope.launch { model.selectSoundOn(on) } },
            onHapticsOn = { on -> scope.launch { model.selectHapticsOn(on) } },
            onReminderMinute = { minute -> scope.launch { model.selectReminderMinute(minute) } },
            onPurpose = { purposes -> scope.launch { model.savePurposes(purposes) } },
        )
    }
}

/** 没有 App 根与构造参数时（预览 / 单测）的内置配置：语言列表就是 AppConfig 默认的三语。 */
private class StaticConfigRepository : ConfigRepository {
    override val config: StateFlow<AppConfig> = MutableStateFlow(AppConfig())
}
