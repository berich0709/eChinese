package com.echinese.feature.profile.me

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.api.UserProfile
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.AvatarPicker
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.Links
import com.echinese.core.platform.api.NoopAvatarPicker
import com.echinese.core.platform.api.NoopLinks
import com.echinese.feature.profile.LocalConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 「我的」Tab（产品设计 v1，docs/sop/19 第 07 节 + REQ-016 完整资料与头像同步）：
 *
 * 已登录进入时异步拉取 `GET /v1/me` 同步最新邮箱验证状态、手机号、密码标记、头像与完整资料
 * （离线或失败保留本地展示，不白屏）；资料编辑支持头像选图上传与完整资料更新。
 */
class MeTab(
    private val repos: Repositories,
    private val account: AccountRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val config: ConfigRepository? = null,
    /** 打开外部链接（联系老师的 WhatsApp / LINE / 邮箱）。 */
    private val links: Links = NoopLinks,
    /** 账号远端接口（REQ-002 / REQ-016 资料同步与头像上传；未注入时仅写本地会话）。 */
    private val authApi: AuthApi? = null,
    /** 平台选图器（REQ-016 更换头像；桌面 / 测试默认 Noop）。 */
    private val avatarPicker: AvatarPicker = NoopAvatarPicker,
    /** 云端学习总览与偏好接口（REQ-022）；为 null 或离线时完全回退本地统计。 */
    private val cloudLearning: CloudLearningApi? = null,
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
        val fallback = remember { StaticConfigRepository() }
        val repository = config ?: LocalConfigRepository.current ?: fallback
        val model = remember(repos, account, settings, clock, repository, cloudLearning) {
            MeModel(repos, account, settings, repository, clock, cloudLearning = cloudLearning)
        }
        val state by model.state.collectAsState(MeUiState())
        var remoteProfile by remember(state.userId) { mutableStateOf(UserProfile()) }

        // 已登录非游客时同步 GET /v1/me；失败静默降级，不阻塞页面。
        LaunchedEffect(state.userId, state.guest, authApi) {
            if (!state.guest && state.userId.isNotBlank() && authApi != null) {
                syncAccountMe(authApi, account)?.let { me ->
                    remoteProfile = me.profile
                }
            }
        }

        MeScreen(
            state = state,
            nav = nav,
            links = links,
            profile = remoteProfile,
            onRefreshProfile = {
                syncAccountMe(authApi, account)?.let { me ->
                    remoteProfile = me.profile
                }
            },
            onSaveProfile = { original, draft ->
                saveAccountProfile(authApi, account, original, draft, remoteProfile).also { result ->
                    if (result is ProfileSaveResult.Saved) remoteProfile = result.profile
                }
            },
            onPickAvatar = {
                val dataUrl = avatarPicker.pickAvatarDataUrl()
                if (dataUrl == null) {
                    null
                } else {
                    uploadAccountAvatar(authApi, account, dataUrl)
                }
            },
        )
    }
}

/** 没有 App 根与构造参数时（预览 / 单测）的内置配置：语言列表就是 AppConfig 默认的三语。 */
private class StaticConfigRepository : ConfigRepository {
    override val config: StateFlow<AppConfig> = MutableStateFlow(AppConfig())
}
