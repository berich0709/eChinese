package com.echinese.feature.profile.learnerme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.FigmaAssetBentoTile
import com.echinese.core.designsystem.components.learner.FigmaTwoTierThemeSelector
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

@Composable
internal fun LearnerMeAssetsBentoGrid(
    state: LearnerMeUiState,
    nav: Navigator,
) {
    val s = LocalStrings.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LearnerSectionHead(title = str("learner.figma.assets_title"))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FigmaAssetBentoTile(
                icon = EIcons.Book,
                title = str("learner.figma.asset_vocab"),
                valueText = s.format("learner.figma.asset_words_val", state.vocabCount),
                subtitle = str("learner.figma.asset_vocab_sub"),
                tileIndex = 0,
                onClick = { nav.go(Route.VocabBookRoute) },
                modifier = Modifier.weight(1f),
            )
            FigmaAssetBentoTile(
                icon = EIcons.Cards,
                title = str("learner.figma.asset_mistakes"),
                valueText = s.format("learner.figma.asset_items_val", state.mistakesCount),
                subtitle = str("learner.figma.asset_mistakes_sub"),
                tileIndex = 1,
                onClick = { nav.go(Route.MistakesRoute("all")) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FigmaAssetBentoTile(
                icon = EIcons.Target,
                title = str("learner.figma.asset_level"),
                valueText = str("learner.figma.asset_check_val"),
                subtitle = str("learner.figma.asset_level_sub"),
                tileIndex = 2,
                onClick = { nav.go(Route.QuickCheckRoute()) },
                modifier = Modifier.weight(1f),
            )
            FigmaAssetBentoTile(
                icon = EIcons.Download,
                title = str("learner.figma.asset_notif"),
                valueText = s.format("learner.figma.asset_notif_val", state.cachedPacks.size),
                subtitle = str("learner.figma.asset_notif_sub"),
                tileIndex = 3,
                onClick = { nav.go(Route.StorageRoute) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LearnerMeAppearanceCard(
    state: LearnerMeUiState,
    onSelectSkin: (String) -> Unit,
    onSelectDarkMode: (String) -> Unit,
    onOpenFullStore: () -> Unit = {},
) {
    val s = LocalStrings.current
    val customRemoteSkins = remember(state.skins) {
        state.skins.filter { !it.customName.isNullOrBlank() }
    }
    LearnerSurfaceCard(gap = 12.dp) {
        LearnerSectionHead(
            title = s["learner.me.appearance"],
            trailing = {
                LearnerPillCta(
                    text = s["learner.me.open_theme_store"],
                    style = LearnerPillStyle.Soft,
                    onClick = onOpenFullStore,
                )
            },
        )
        FigmaTwoTierThemeSelector(
            activeSkinId = state.activeSkinId,
            darkModeValue = state.darkModeRaw,
            editorialTitle = str("learner.figma.ts_editorial_title"),
            editorialDesc = str("learner.figma.ts_editorial_desc"),
            popTitle = str("learner.figma.ts_pop_title"),
            popDesc = str("learner.figma.ts_pop_desc"),
            colorwaySectionTitle = str("learner.figma.ts_colorways"),
            modeSectionTitle = str("learner.figma.ts_mode"),
            lightLabel = str("learner.figma.ts_light"),
            darkLabel = str("learner.figma.ts_dark"),
            systemLabel = str("learner.figma.ts_system"),
            skinLabelFor = { id -> s["profile.skin.$id"] },
            onSelectSkin = onSelectSkin,
            onSelectDarkMode = onSelectDarkMode,
        )
        if (customRemoteSkins.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                customRemoteSkins.forEach { remote ->
                    LearnerPillCta(
                        text = remote.customName ?: remote.id,
                        style = if (state.activeSkinId == remote.id) LearnerPillStyle.Solid else LearnerPillStyle.Outline,
                        onClick = { onSelectSkin(remote.id) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun LearnerMeOfflineStorageCard(
    state: LearnerMeUiState,
    onRemoveCourse: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    var confirmingClearAll by remember { mutableStateOf(false) }

    LearnerSurfaceCard(gap = 14.dp) {
        LearnerSectionHead(
            title = s["learner.me.storage_title"],
            trailing = if (state.cachedPacks.isNotEmpty()) {
                {
                    EText(
                        text = s.format("learner.me.storage_subtitle", state.cachedPacks.size, state.totalCachedMb),
                        style = TextStyles.Small.copy(fontSize = 12.sp),
                        color = c.muted,
                    )
                }
            } else {
                null
            },
        )

        LearnerCalloutBar(text = s["learner.me.storage_reassurance"], tone = LearnerCalloutTone.Info)

        if (state.cachedPacks.isEmpty()) {
            EText(text = s["learner.me.storage_empty"], style = TextStyles.Small, color = c.muted)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.cachedPacks.forEachIndexed { idx, pack ->
                    if (idx > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            EText(
                                text = pack.title[s.lang].ifBlank { pack.courseId },
                                style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink,
                                maxLines = 1,
                            )
                            EText(
                                text = "~${pack.estimatedMb} MB · ${s["learner.me.storage_ready"]}",
                                style = TextStyles.Small.copy(fontSize = 12.sp),
                                color = c.muted,
                            )
                        }
                        LearnerPillCta(
                            text = s["learner.me.storage_remove"],
                            style = LearnerPillStyle.Outline,
                            onClick = { onRemoveCourse(pack.courseId) },
                        )
                    }
                }
            }

            if (confirmingClearAll) {
                LearnerCalloutBar(
                    text = s["learner.me.storage_clear_confirm"],
                    tone = LearnerCalloutTone.Warning,
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LearnerPillCta(
                                text = s["learner.me.storage_clear_all"],
                                style = LearnerPillStyle.DangerOutline,
                                onClick = {
                                    confirmingClearAll = false
                                    onClearAll()
                                },
                            )
                            LearnerPillCta(
                                text = s["learner.me.cancel"],
                                style = LearnerPillStyle.Outline,
                                onClick = { confirmingClearAll = false },
                            )
                        }
                    },
                )
            } else {
                LearnerPillCta(
                    text = s["learner.me.storage_clear_all"],
                    style = LearnerPillStyle.DangerOutline,
                    onClick = { confirmingClearAll = true },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LearnerMeAboutLegalCard(
    online: Boolean,
    onOpenStaticPage: (String) -> Unit,
    onOpenFeedback: (() -> Unit)? = null,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current

    LearnerSurfaceCard(gap = 14.dp) {
        EText(
            text = s["learner.me.about_legal"],
            style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = c.ink,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LearnerPillCta(
                text = s["learner.me.terms"],
                style = LearnerPillStyle.Soft,
                trailingIcon = EIcons.ChevR,
                onClick = { onOpenStaticPage("terms") },
            )
            LearnerPillCta(
                text = s["learner.me.privacy"],
                style = LearnerPillStyle.Soft,
                trailingIcon = EIcons.ChevR,
                onClick = { onOpenStaticPage("privacy") },
            )
            LearnerPillCta(
                text = s["learner.me.faq"],
                style = LearnerPillStyle.Soft,
                trailingIcon = EIcons.ChevR,
                onClick = { onOpenStaticPage("faq") },
            )
            if (onOpenFeedback != null) {
                LearnerPillCta(
                    text = str("learner.fb.entry_cta"),
                    style = LearnerPillStyle.Outline,
                    trailingIcon = EIcons.ChevR,
                    onClick = onOpenFeedback,
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(text = s["learner.me.sync_status"], style = TextStyles.Small, color = c.muted)
            LearnerSoftTag(
                text = s[if (online) "learner.me.sync_online" else "learner.me.sync_offline"],
                tone = if (online) LearnerTagTone.Green else LearnerTagTone.Gold,
            )
        }
    }
}
