package com.echinese.feature.profile.security

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.LegalDocument
import com.echinese.core.data.cms.CmsApi
import com.echinese.core.data.cms.CmsPage
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 单条法务文档的展开预览态（REQ-021）。 */
internal data class ConsentDocPreview(
    val docType: String,
    val loading: Boolean = false,
    val page: CmsPage? = null,
    val failed: Boolean = false,
)

/** 条款与隐私同意底部面板的状态（REQ-004 / REQ-021）。 */
internal data class ConsentGateState(
    val pendingDocuments: List<LegalDocument> = emptyList(),
    val busy: Boolean = false,
    val errorKey: String? = null,
    val expandedDoc: ConsentDocPreview? = null,
) {
    val visible: Boolean get() = pendingDocuments.isNotEmpty()
}

/** 将 identity 法务文档类型（terms / privacy / pdp_minor）映射为 CMS slug。 */
internal fun legalDocSlug(type: String): String =
    type.trim().lowercase().replace('_', '-')

/**
 * 条款与隐私同意状态机（REQ-004 / REQ-021）：
 * - 已登录非游客且带凭证的会话进入 App（或登录后）拉一次 `consents()`；
 * - 若 `upToDate == false` 且 `current.isNotEmpty()` 弹出一次底部卡片；
 * - 点击条款/隐私条目可通过 [cmsApi] 拉取 `GET /v1/cms/pages/{slug}` 展开预览后端真实法务正文（失败友好降级）；
 * - 点「同意」调 `acceptConsents(...)` 成功后关闭不再弹；点「稍后」本次运行不再弹；
 * - 网络 / 接口失败静默吞掉，绝不阻断学习。
 */
internal class ConsentGateModel(
    private val authApi: AuthApi,
    private val cmsApi: CmsApi? = null,
) {
    private val _state = MutableStateFlow(ConsentGateState())
    val state: StateFlow<ConsentGateState> = _state.asStateFlow()

    private val checkedUsers = mutableSetOf<String>()
    private val cachedPages = mutableMapOf<String, CmsPage>()
    private var activeSession: Session? = null

    suspend fun onSession(session: Session?) {
        activeSession = session
        if (session == null || session.guest || session.accessToken.isNullOrBlank()) {
            _state.value = ConsentGateState()
            return
        }
        if (!checkedUsers.add(session.userId)) return
        try {
            val status = authApi.consents(session)
            if (!status.upToDate && status.current.isNotEmpty()) {
                _state.value = ConsentGateState(pendingDocuments = status.current)
            }
        } catch (cancelled: CancellationException) {
            checkedUsers.remove(session.userId)
            throw cancelled
        } catch (_: Exception) {
            // 离线或服务端异常静默不阻断学习（REQ-004）。
        }
    }

    /** 展开或收起某法务条目的 CMS 正文预览（REQ-021）；加载失败优雅降级显示版本号说明。 */
    suspend fun toggleDocumentPreview(doc: LegalDocument, locale: String) {
        val currentExpanded = _state.value.expandedDoc
        if (currentExpanded != null && currentExpanded.docType == doc.type) {
            _state.update { it.copy(expandedDoc = null) }
            return
        }
        val api = cmsApi
        if (api == null) {
            _state.update { it.copy(expandedDoc = ConsentDocPreview(docType = doc.type, failed = true)) }
            return
        }
        val slug = legalDocSlug(doc.type)
        val cacheKey = "$slug|${doc.version}|$locale"
        cachedPages[cacheKey]?.let { cached ->
            _state.update { it.copy(expandedDoc = ConsentDocPreview(docType = doc.type, page = cached)) }
            return
        }
        _state.update { it.copy(expandedDoc = ConsentDocPreview(docType = doc.type, loading = true)) }
        val fetched = try {
            val version = doc.version.takeIf { it.isNotBlank() }
            api.page(slug = slug, locale = locale, legalVersion = version)
                ?: if (version != null) api.page(slug = slug, locale = locale) else null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        val usable = fetched?.takeIf { it.bodyMarkdown.isNotBlank() }
        if (usable != null) {
            cachedPages[cacheKey] = usable
            _state.update { it.copy(expandedDoc = ConsentDocPreview(docType = doc.type, page = usable)) }
        } else {
            _state.update { it.copy(expandedDoc = ConsentDocPreview(docType = doc.type, failed = true)) }
        }
    }

    suspend fun accept(locale: String): Boolean {
        val current = _state.value
        val session = activeSession
        if (current.busy || current.pendingDocuments.isEmpty() || session == null || session.guest) return false
        _state.update { it.copy(busy = true, errorKey = null) }
        return try {
            authApi.acceptConsents(session, current.pendingDocuments, locale)
            _state.value = ConsentGateState()
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: AuthException) {
            val key = if (failure.code == AccountSecurityModel.CODE_CONSENT_MISMATCH) {
                AccountSecurityModel.ERR_CONSENT_MISMATCH
            } else {
                AccountSecurityModel.commonErrorKey(failure.error)
            }
            _state.update { it.copy(busy = false, errorKey = key) }
            false
        } catch (_: Exception) {
            _state.update { it.copy(busy = false, errorKey = AccountSecurityModel.ERR_GENERIC) }
            false
        }
    }

    fun dismissForLater() {
        if (!_state.value.busy) {
            _state.value = ConsentGateState()
        }
    }
}

/**
 * 挂在应用根层的条款与隐私同意面板（REQ-004 / REQ-021）：由 `shell/App.kt` 调用。
 */
@Composable
fun ConsentGate(
    session: Session?,
    authApi: AuthApi,
    uiLang: String,
    enabled: Boolean = true,
    cmsApi: CmsApi? = null,
) {
    val model = remember(authApi, cmsApi) { ConsentGateModel(authApi, cmsApi) }
    val state by model.state.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(enabled, session?.userId, session?.guest, session?.accessToken) {
        if (enabled) model.onSession(session)
    }

    if (!enabled || !state.visible) return

    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = model::dismissForLater) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            EText(s["profile.security.consents.sheet_title"], style = TextStyles.H2, color = t.colors.ink)
            EText(s["profile.security.consents.sheet_desc"], style = TextStyles.Body, color = t.colors.muted)
            ECard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    state.pendingDocuments.forEach { doc ->
                        val preview = state.expandedDoc?.takeIf { it.docType == doc.type }
                        val expanded = preview != null
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(t.radii.sm))
                                    .clickable(role = Role.Button) {
                                        scope.launch { model.toggleDocumentPreview(doc, uiLang) }
                                    }
                                    .padding(vertical = t.spacing.xs),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    EText(legalDocumentLabel(doc.type, s), style = TextStyles.Title, color = t.colors.ink)
                                    EText(
                                        text = s.format(
                                            "profile.security.consents.version",
                                            doc.version,
                                            doc.effectiveAt.ifBlank { s["profile.security.dash"] },
                                        ),
                                        style = TextStyles.Micro,
                                        color = t.colors.muted,
                                    )
                                }
                                EText(
                                    text = s[if (expanded) "profile.security.consents.hide_text" else "profile.security.consents.view_text"],
                                    style = TextStyles.Micro,
                                    color = t.colors.brandInk,
                                    maxLines = 1,
                                )
                            }
                            if (preview != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(t.radii.sm))
                                        .background(t.colors.bg)
                                        .padding(t.spacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                                ) {
                                    when {
                                        preview.loading -> {
                                            EText(s["profile.security.loading"], style = TextStyles.Small, color = t.colors.muted)
                                        }
                                        preview.page != null -> {
                                            if (preview.page.title.isNotBlank()) {
                                                EText(preview.page.title, style = TextStyles.Label, color = t.colors.ink)
                                            }
                                            Column(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 180.dp)
                                                    .verticalScroll(rememberScrollState()),
                                            ) {
                                                EText(preview.page.bodyMarkdown, style = TextStyles.Small, color = t.colors.ink2)
                                            }
                                        }
                                        else -> {
                                            EText(
                                                text = s.format(
                                                    "profile.security.consents.preview_fallback",
                                                    doc.version,
                                                    doc.effectiveAt.ifBlank { s["profile.security.dash"] },
                                                ),
                                                style = TextStyles.Small,
                                                color = t.colors.muted,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            state.errorKey?.let { key ->
                EText(s[key], style = TextStyles.Small, color = t.colors.bad)
            }
            Spacer(Modifier.height(t.spacing.xs))
            PrimaryButton(
                text = if (state.busy) s["profile.security.consents.agreeing"] else s["profile.security.consents.agree"],
                onClick = { scope.launch { model.accept(uiLang) } },
                enabled = !state.busy,
            )
            GhostButton(
                text = s["profile.security.consents.later"],
                onClick = model::dismissForLater,
                modifier = Modifier.fillMaxWidth(),
                color = t.colors.muted,
            )
        }
    }
}
