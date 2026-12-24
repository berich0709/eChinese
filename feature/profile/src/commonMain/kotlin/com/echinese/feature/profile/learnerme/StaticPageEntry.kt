package com.echinese.feature.profile.learnerme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.cms.CmsPage
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.CancellationException
import kotlin.reflect.KClass

private sealed interface SafeMdBlock {
    data class Heading(val text: String) : SafeMdBlock
    data class BulletList(val items: List<String>) : SafeMdBlock
    data class Paragraph(val text: String) : SafeMdBlock
}

private fun parseSafeMarkdown(raw: String): List<SafeMdBlock> {
    val lines = raw.split('\n')
    val out = mutableListOf<SafeMdBlock>()
    var idx = 0
    while (idx < lines.size) {
        val trimmed = lines[idx].trim()
        when {
            trimmed.isEmpty() -> idx += 1
            trimmed.startsWith("#") -> {
                out += SafeMdBlock.Heading(trimmed.trimStart('#').trim())
                idx += 1
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                val items = mutableListOf<String>()
                while (idx < lines.size) {
                    val cur = lines[idx].trim()
                    if (cur.startsWith("- ") || cur.startsWith("* ")) {
                        items += cur.drop(2).trim()
                        idx += 1
                    } else {
                        break
                    }
                }
                out += SafeMdBlock.BulletList(items)
            }
            else -> {
                val pLines = mutableListOf<String>()
                while (idx < lines.size) {
                    val cur = lines[idx].trim()
                    if (cur.isEmpty() || cur.startsWith("#") || cur.startsWith("- ") || cur.startsWith("* ")) {
                        break
                    }
                    pLines += cur
                    idx += 1
                }
                if (pLines.isNotEmpty()) {
                    out += SafeMdBlock.Paragraph(pLines.joinToString(" "))
                }
            }
        }
    }
    return out
}

/**
 * Web `#/pages/:slug` 法务与帮助静态阅读页（插件自声明 `shellMode = Reading`：顶栏展示「← 返回」，隐藏底部 Tab）：
 * 优先拉取真实 `repos.cms?.page(slug, uiLang)` 展示云端已发布 `terms / privacy / faq` 正文、真实版本号与生效日期，
 * 离线或 404 时无缝回退内置 Markdown 文案。
 */
class StaticPageEntry(
    private val repos: Repositories? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.StaticPageRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Reading
    override val skinTier: Int = 2

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val slug = (route as Route.StaticPageRoute).slug.trim().lowercase()
        val c = LocalTokens.current.colors
        val s = LocalStrings.current
        val uiLang = repos?.settings?.settings?.collectAsState()?.value?.uiLang ?: s.lang

        val remotePage by produceState<CmsPage?>(initialValue = null, key1 = repos, key2 = slug, key3 = uiLang) {
            value = try {
                repos?.cms?.page(slug = slug, locale = uiLang)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

        val docKeys: Pair<String, String>? = when (slug) {
            "terms" -> "learner.me.terms" to "learner.me.doc_terms_body"
            "privacy" -> "learner.me.privacy" to "learner.me.doc_privacy_body"
            "faq" -> "learner.me.faq" to "learner.me.doc_faq_body"
            else -> null
        }

        val resolvedDoc = remember(remotePage, docKeys, s) {
            val remote = remotePage
            when {
                remote != null && remote.bodyMarkdown.isNotBlank() -> {
                    val ver = remote.legalVersion?.takeIf { it.isNotBlank() } ?: "1.${remote.revisionNo}"
                    val date = remote.publishedAt.take(10).ifBlank { "2026-01-01" }
                    StaticDocResolved(
                        title = remote.title.ifBlank { docKeys?.let { s[it.first] } ?: slug },
                        body = remote.bodyMarkdown,
                        version = ver,
                        effectiveDate = date,
                    )
                }
                docKeys != null -> StaticDocResolved(
                    title = s[docKeys.first],
                    body = s[docKeys.second],
                    version = "1.2",
                    effectiveDate = "2026-01-01",
                )
                else -> null
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().background(c.bg).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (resolvedDoc == null) {
                item(key = "not-found") {
                    LearnerSurfaceCard {
                        EText(text = s["learner.me.static_not_found"], style = TextStyles.H2, color = c.ink)
                        LearnerTactileButton(text = s["learner.me.static_back"], onClick = nav::back)
                    }
                }
            } else {
                item(key = "article") {
                    val blocks = remember(resolvedDoc.body) { parseSafeMarkdown(resolvedDoc.body) }
                    LearnerSurfaceCard(gap = 16.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EText(
                                text = resolvedDoc.title,
                                style = TextStyles.H1.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                                color = c.ink,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LearnerSoftTag(
                                    text = s.format("learner.me.static_version", resolvedDoc.version),
                                    tone = LearnerTagTone.Brand,
                                )
                                EText(
                                    text = s.format("learner.me.static_effective", resolvedDoc.effectiveDate),
                                    style = TextStyles.Small,
                                    color = c.muted,
                                )
                            }
                        }

                        blocks.forEach { block ->
                            when (block) {
                                is SafeMdBlock.Heading -> EText(
                                    text = block.text,
                                    style = TextStyles.H2.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                                    color = c.ink,
                                )
                                is SafeMdBlock.Paragraph -> EText(
                                    text = block.text,
                                    style = TextStyles.Body,
                                    color = c.ink2,
                                )
                                is SafeMdBlock.BulletList -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    block.items.forEach { itemText ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 8.dp)
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(c.brand, CircleShape),
                                            )
                                            EText(
                                                text = itemText,
                                                modifier = Modifier.weight(1f),
                                                style = TextStyles.Body,
                                                color = c.ink2,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class StaticDocResolved(
    val title: String,
    val body: String,
    val version: String,
    val effectiveDate: String,
)
