package com.echinese.core.data.api

/*
 * 身份、完整用户资料、头像上传、安全绑定、个人数据导出与能力查询（REQ-016 / 017 / 018）
 * 在 [AuthApi] 上使用的客户端模型，与后端 learn identity 契约一一对应
 * （packages/core/identity/contracts/src/iam.ts、phone-login.ts、privacy.ts）。
 */

/** 资料主页可见性（iam.ts PROFILE_VISIBILITIES）。 */
enum class ProfileVisibility(val wire: String) {
    Private("private"),
    Followers("followers"),
    Public("public"),
    ;

    companion object {
        fun fromWire(raw: String?): ProfileVisibility =
            entries.firstOrNull { it.wire.equals(raw?.trim(), ignoreCase = true) } ?: Private
    }
}

/** 公开资料（GET / PATCH /v1/me/profile，以及 GET /v1/me 的 profile 字段）。 */
data class UserProfile(
    val username: String = "",
    val bio: String = "",
    val countryCode: String? = null,
    val locale: String = "id",
    val timezone: String = "UTC",
    val visibility: ProfileVisibility = ProfileVisibility.Private,
)

/**
 * 当前登录用户完整视图（GET /v1/me）：
 * - [email] 已过滤占位邮箱（纯手机号 / 第三方账号为 null）；[rawEmail] 保留服务端原值。
 * - [avatarUrl] 已将 `/v1/avatar/{objectId}` 等相对路径拼接为完整可加载 URL；[rawAvatarUrl] 保留服务端原值。
 */
data class AccountMe(
    val userId: String,
    val email: String? = null,
    val rawEmail: String = "",
    val displayName: String = "",
    val avatarUrl: String? = null,
    val rawAvatarUrl: String? = null,
    val emailVerified: Boolean = false,
    val isRoot: Boolean = false,
    val status: String = "active",
    val phoneNumber: String? = null,
    val hasPassword: Boolean = true,
    /** 已绑定的第三方登录方式（如 google / wechat / apple；REQ-025）。 */
    val linkedProviders: List<String> = emptyList(),
    val profile: UserProfile = UserProfile(),
    val sessionId: String = "",
    val sessionExpiresAtMs: Long? = null,
)

/**
 * PATCH /v1/me/profile 请求体：仅序列化非空或显式清除的字段（后端 strictObject 且至少一项）。
 * - [clearCountryCode] / [clearImage] 为 true 时发送显式 JSON `null` 清除该字段。
 */
data class ProfilePatch(
    val name: String? = null,
    val username: String? = null,
    val bio: String? = null,
    val countryCode: String? = null,
    val clearCountryCode: Boolean = false,
    val image: String? = null,
    val clearImage: Boolean = false,
    val locale: String? = null,
    val timezone: String? = null,
    val visibility: ProfileVisibility? = null,
) {
    val isEmpty: Boolean
        get() = name == null &&
            username == null &&
            bio == null &&
            countryCode == null &&
            !clearCountryCode &&
            image == null &&
            !clearImage &&
            locale == null &&
            timezone == null &&
            visibility == null
}

/**
 * POST /v1/me/avatar 响应：
 * - [imageUrl] 为后端原始返回值（形如 `/v1/avatar/<uuid>`），写入 PATCH /v1/me/profile.image 时原样传回；
 * - [resolvedUrl] 为拼接 baseUrl 后的完整可加载地址，供头像组件与 Session.avatarUrl 使用。
 */
data class AvatarUploadResult(
    val imageUrl: String,
    val objectId: String,
    val resolvedUrl: String,
)

/**
 * 冷静期内手机号登录失败（403 ACCOUNT_DELETION_PENDING）返回的撤销上下文（phone-login.ts）。
 * 用户确认后凭 [cancelToken] 调 `POST /v1/auth/account-deletion/cancel-and-sign-in` 撤销注销并恢复登录。
 */
data class PendingAccountDeletion(
    val dueAt: String,
    val cancelToken: String,
)

/** 账户级能力（GET /v1/me/capabilities）：[contexts] 含 `learner`（后台员工额外含 `staff`）。 */
data class AccountCapabilities(
    val userId: String = "",
    val isRoot: Boolean = false,
    val platform: List<String> = emptyList(),
    val contexts: List<String> = listOf("learner"),
)

/** 单个资源的有效权限项（GET /v1/me/resource-capabilities）。 */
data class ResourceCapability(
    val scopeKind: String,
    val scopeId: String,
    val permissions: List<String> = emptyList(),
)

/** 资源级能力列表（GET /v1/me/resource-capabilities；root 账号返回空 resources 表示全量）。 */
data class ResourceCapabilities(
    val isRoot: Boolean = false,
    val resources: List<ResourceCapability> = emptyList(),
) {
    fun filter(scopeKind: String? = null, scopeId: String? = null): ResourceCapabilities {
        val kind = scopeKind?.trim()?.takeIf { it.isNotEmpty() }
        val id = scopeId?.trim()?.takeIf { it.isNotEmpty() }
        if (kind == null && id == null) return this
        return copy(
            resources = resources.filter { entry ->
                (kind == null || entry.scopeKind == kind) && (id == null || entry.scopeId == id)
            },
        )
    }

    fun permissionsFor(scopeKind: String, scopeId: String): List<String> =
        resources.firstOrNull { it.scopeKind == scopeKind && it.scopeId == scopeId }?.permissions.orEmpty()
}
