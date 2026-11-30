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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 「我的」Tab（产品设计 v1，docs/sop/19 第 07 节）：学习足迹 + 我的学习 + 设置入口。
 *
 * 只依赖 [Repositories] 的数据；昵称与设置仍来自 v1 的 [AccountRepository] / [SettingsRepository]。
 * 设置页的界面语言列表来自服务端配置（Y-01）：优先用构造参数 [config]，没有时取 App 根提供的
 * [LocalConfigRepository]，再没有就用内置 AppConfig 默认值。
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
            onPurpose = { purposes -> scope.launch { model.savePurposes(purposes) } },
            links = links,
        )
    }
}

/** 没有 App 根与构造参数时（预览 / 单测）的内置配置：语言列表就是 AppConfig 默认的三语。 */
private class StaticConfigRepository : ConfigRepository {
    override val config: StateFlow<AppConfig> = MutableStateFlow(AppConfig())
}
