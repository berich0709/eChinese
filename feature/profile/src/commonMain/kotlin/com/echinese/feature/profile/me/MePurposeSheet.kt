package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.study.Purpose

/*
 * 「我的」页的学习目的行与修改面板：显示主目的；点开和首次引导同一份问卷（3 项、最多选 3、第一项为主），
 * 保存写回 Goal.purposes。feature 之间不能互相依赖，所以问卷在这里按同一规则独立渲染。
 */

/** 问卷里最多同时选中的目的数（与协议 Goal.purposes 的上限一致）。 */
internal const val ME_MAX_PURPOSES = 3

/** 行右侧显示主目的；没有目的时按 exam 处理（老用户默认）。 */
internal fun purposeLabel(purposes: List<String>, strings: Strings): String =
    strings["profile.me.purpose.${Purpose.primary(purposes)}"]

/** 只保留客户端认识的目的、去重并截到 3 项，主目的顺序不变。 */
internal fun normalizePurposes(purposes: List<String>): List<String> =
    purposes.filter { it in Purpose.ALL }.distinct().take(ME_MAX_PURPOSES)

/** 一次点选的结果：新的选中列表 + 是否刚尝试选第 4 项。 */
internal data class PurposeToggle(val selected: List<String>, val limitHit: Boolean)

internal fun togglePurpose(selected: List<String>, purpose: String): PurposeToggle = when {
    purpose.isBlank() -> PurposeToggle(selected, false)
    purpose in selected -> PurposeToggle(selected - purpose, false)
    selected.size >= ME_MAX_PURPOSES -> PurposeToggle(selected, true)
    else -> PurposeToggle(selected + purpose, false)
}

/**
 * 面板保存：只改 Goal.purposes（归一、去重、最多 3 项），等级 / 日期 / 分钟保持原样。
 * 「我的」页与学习页共用 [Route.PurposeRoute] 的底部面板，保存逻辑只有这一份。
 */
internal suspend fun savePurposeSelection(study: StudyRepository, purposes: List<String>) {
    val goal = study.goal().value ?: return
    val normalized = normalizePurposes(purposes)
    if (normalized == goal.purposes) return
    study.setGoal(goal.copy(purposes = normalized))
}

/** 修改学习目的的底部面板；保存时把选中的目的交给 [onSave]，由页面写回目标。 */
@Composable
internal fun PurposeSheet(
    selected: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var draft by remember(selected) { mutableStateOf(normalizePurposes(selected)) }
    var limitHit by remember { mutableStateOf(false) }
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = s["profile.me.purpose.title"],
            style = TextStyles.H2,
            color = t.colors.ink,
        )
        EText(
            text = s["profile.me.purpose.subtitle"],
            modifier = Modifier.padding(top = t.spacing.xs),
            style = TextStyles.Body,
            color = t.colors.muted,
        )
        Spacer(Modifier.height(t.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            Purpose.ALL.forEach { purpose ->
                val order = draft.indexOf(purpose) + 1
                PurposeOptionCard(
                    purpose = purpose,
                    order = order,
                    onClick = {
                        val next = togglePurpose(draft, purpose)
                        draft = next.selected
                        limitHit = next.limitHit
                    },
                )
            }
        }
        if (limitHit) {
            EText(
                text = s["profile.me.purpose.limit"],
                modifier = Modifier.padding(top = t.spacing.sm),
                style = TextStyles.Small,
                color = t.colors.bad,
            )
        }
        Spacer(Modifier.height(t.spacing.xl))
        PrimaryButton(
            text = s["profile.me.purpose.save"],
            onClick = { onSave(draft) },
            enabled = draft.isNotEmpty(),
        )
    }
}

@Composable
private fun PurposeOptionCard(purpose: String, order: Int, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val selected = order > 0
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        borderColor = if (selected) t.colors.brand else t.colors.line,
        background = if (selected) t.colors.brandSoft else t.colors.card,
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Box(
                Modifier
                    .size(ME_PURPOSE_ICON_TILE)
                    .clip(RoundedCornerShape(t.radii.md))
                    .background(if (selected) t.colors.brand else t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(
                    icon = purposeIcon(purpose),
                    tint = if (selected) t.colors.onBrand else t.colors.brand,
                    size = ME_PURPOSE_ICON,
                )
            }
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = s["profile.me.purpose.$purpose"],
                    style = TextStyles.Title,
                    color = t.colors.ink,
                )
                EText(
                    text = s["profile.me.purpose.${purpose}_hint"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
            }
            if (selected) {
                Box(
                    Modifier.size(ME_PURPOSE_ORDER).clip(CircleShape).background(t.colors.brand),
                    contentAlignment = Alignment.Center,
                ) {
                    EText(
                        text = order.toString(),
                        style = TextStyles.Small,
                        color = t.colors.onBrand,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun purposeIcon(purpose: String): ImageVector = when (purpose) {
    Purpose.WORK -> EIcons.Building
    Purpose.DAILY -> EIcons.Globe
    else -> EIcons.Target
}

private val ME_PURPOSE_ICON_TILE = 44.dp
private val ME_PURPOSE_ICON = 22.dp
private val ME_PURPOSE_ORDER = 26.dp
