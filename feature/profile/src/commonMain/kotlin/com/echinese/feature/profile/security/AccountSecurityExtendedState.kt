package com.echinese.feature.profile.security

import com.echinese.core.data.api.AccountCapabilities
import com.echinese.core.data.api.AccountMe

/** 账号安全中心扩展状态（REQ-017 绑定与验证、REQ-018 身份上下文与导出、REQ-025 第三方解绑）。 */
internal data class AccountSecurityExtendedUiState(
    val meLoading: Boolean = true,
    val accountMe: AccountMe? = null,
    val meErrorKey: String? = null,
    val capabilitiesLoading: Boolean = true,
    val capabilities: AccountCapabilities? = null,
    val capabilitiesErrorKey: String? = null,
    val verifyFormOpen: Boolean = false,
    val verifyToken: String = "",
    val verifyBusy: Boolean = false,
    val resendBusy: Boolean = false,
    val emailFormOpen: Boolean = false,
    val newEmail: String = "",
    val bindPassword: String = "",
    val emailBusy: Boolean = false,
    val unbindConfirmOpen: Boolean = false,
    val unbindBusy: Boolean = false,
    /** 待二次确认解绑的第三方登录 provider（google / wechat / apple）。 */
    val unlinkProviderConfirm: String? = null,
    /** 正在提交解绑请求的第三方登录 provider。 */
    val unlinkProviderBusy: String? = null,
    val bindingErrorKey: String? = null,
    val exporting: Boolean = false,
    val exportedJson: String? = null,
    val exportedModuleCount: Int = 0,
    val exportedBytes: Int = 0,
    val toastKey: String? = null,
)
