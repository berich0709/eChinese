package com.echinese.feature.practice.studyroom

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.data.learning.CloudMistakeEntryDto
import com.echinese.core.data.learning.CloudMistakeSourceKind
import com.echinese.core.data.learning.CloudMistakeStatus
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.shelf.BookFilterUi
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 书房错题本云端三源错题辅助模块（REQ-022）：
 * - 支持展示课内（lesson）/ 模考（exam）/ 摸底（placement）来源标签与筛选；
 * - 支持单条标记「已掌握（mastered）」或「归档（archived）」并调用 PATCH /v1/learning/mistakes/{id}；
 * - 独立拆分文件，保持 MistakesBook.kt 与本文件均 ≤ 400 行。
 */

internal const val CLOUD_SOURCE_ALL: String = "all"

/** 云端错题状态容器。 */
internal data class CloudMistakesState(
    val active: Boolean = false,
    val items: List<CloudMistakeEntryDto> = emptyList(),
    val sourceFilter: String? = null,
    val updatingIds: Set<String> = emptySet(),
)

/** 按来源过滤非归档云端错题；[sourceFilter] 为 null 时返回全部未归档错题。 */
internal fun filterCloudMistakes(
    items: List<CloudMistakeEntryDto>,
    sourceFilter: String?,
): List<CloudMistakeEntryDto> = items.filter { entry ->
    entry.status != CloudMistakeStatus.ARCHIVED &&
        (sourceFilter == null || entry.sourceKind == sourceFilter)
}

/** 来源筛选胶囊（全部 / 课内 / 模考 / 摸底）。 */
internal fun cloudSourceFilters(selected: String?, strings: Strings): List<BookFilterUi> = listOf(
    BookFilterUi(
        id = CLOUD_SOURCE_ALL,
        label = strings["studyroom.mistakes.cloud.all"],
        selected = selected == null,
    ),
    BookFilterUi(
        id = CloudMistakeSourceKind.LESSON,
        label = strings["studyroom.mistakes.cloud.lesson"],
        selected = selected == CloudMistakeSourceKind.LESSON,
    ),
    BookFilterUi(
        id = CloudMistakeSourceKind.EXAM,
        label = strings["studyroom.mistakes.cloud.exam"],
        selected = selected == CloudMistakeSourceKind.EXAM,
    ),
    BookFilterUi(
        id = CloudMistakeSourceKind.PLACEMENT,
        label = strings["studyroom.mistakes.cloud.placement"],
        selected = selected == CloudMistakeSourceKind.PLACEMENT,
    ),
)

/** 来源类型 → 三语文案键。 */
internal fun cloudSourceLabelKey(sourceKind: String): String = when (sourceKind) {
    CloudMistakeSourceKind.EXAM -> "studyroom.mistakes.cloud.exam"
    CloudMistakeSourceKind.PLACEMENT -> "studyroom.mistakes.cloud.placement"
    else -> "studyroom.mistakes.cloud.lesson"
}

/** 来源类型 → 徽章语义色。 */
internal fun cloudSourceBadgeTone(sourceKind: String): BadgeTone = when (sourceKind) {
    CloudMistakeSourceKind.EXAM -> BadgeTone.Exam
    CloudMistakeSourceKind.PLACEMENT -> BadgeTone.Gold
    else -> BadgeTone.Brand
}

/** 错题状态 → 三语文案键。 */
internal fun cloudStatusLabelKey(status: String): String = when (status) {
    CloudMistakeStatus.MASTERED -> "studyroom.mistakes.cloud.mastered"
    CloudMistakeStatus.ARCHIVED -> "studyroom.mistakes.cloud.archived"
    else -> "studyroom.mistakes.status.pending"
}

/** 错题标题：优先词条快照标题，缺失时回退通用错题文案。 */
internal fun cloudMistakeTitle(entry: CloudMistakeEntryDto, strings: Strings): String =
    entry.entrySummaries.firstOrNull()?.title?.trim()?.takeIf { it.isNotEmpty() }
        ?: strings["studyroom.mistakes.fallback.title"]

/** 错题副标题：词条拼音 + 当前讲解语释义。 */
internal fun cloudMistakeSubtitle(
    entry: CloudMistakeEntryDto,
    explainLang: String,
    uiLang: String,
): String {
    val summary = entry.entrySummaries.firstOrNull() ?: return ""
    val translation = summary.translations[explainLang]?.takeIf { it.isNotBlank() }
        ?: summary.translations[uiLang]?.takeIf { it.isNotBlank() }
        ?: summary.translations.values.firstOrNull { it.isNotBlank() }
        ?: ""
    return listOf(summary.subtitle.trim(), translation.trim())
        .filter { it.isNotEmpty() }
        .joinToString(META_SEPARATOR)
}

/** 云端三源错题列表主体。 */
@Composable
internal fun CloudMistakesBody(
    items: List<CloudMistakeEntryDto>,
    updatingIds: Set<String>,
    emptyText: String,
    onMarkMastered: (String) -> Unit,
    onArchive: (String) -> Unit,
) {
    val t = LocalTokens.current
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EText(
                text = emptyText,
                modifier = Modifier.padding(horizontal = t.spacing.page),
                style = TextStyles.Body,
                color = t.colors.muted,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.md,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        items(items, key = { it.id }) { entry ->
            CloudMistakeCard(
                entry = entry,
                busy = entry.id in updatingIds,
                onMarkMastered = { onMarkMastered(entry.id) },
                onArchive = { onArchive(entry.id) },
            )
        }
    }
}

@Composable
private fun CloudMistakeCard(
    entry: CloudMistakeEntryDto,
    busy: Boolean,
    onMarkMastered: () -> Unit,
    onArchive: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val title = cloudMistakeTitle(entry, s)
    val subtitle = cloudMistakeSubtitle(entry, explainLang, s.lang)
    val mastered = entry.status == CloudMistakeStatus.MASTERED

    ECard(
        modifier = Modifier.fillMaxWidth(),
        padding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusBadge(
                    text = s[cloudSourceLabelKey(entry.sourceKind)],
                    tone = cloudSourceBadgeTone(entry.sourceKind),
                )
                StatusBadge(
                    text = s[cloudStatusLabelKey(entry.status)],
                    tone = if (mastered) BadgeTone.Ok else BadgeTone.Danger,
                )
                Box(Modifier.weight(1f))
                if (entry.wrongCount > 0) {
                    EText(
                        text = s.format("studyroom.mistakes.cloud.wrong_count", entry.wrongCount),
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
            EText(text = title, style = TextStyles.Title, color = t.colors.ink, maxLines = 2)
            if (subtitle.isNotEmpty()) {
                EText(text = subtitle, style = TextStyles.Small, color = t.colors.muted, maxLines = 2)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!mastered) {
                    CloudMistakeActionPill(
                        label = s["studyroom.mistakes.cloud.mark_mastered"],
                        accent = true,
                        enabled = !busy,
                        onClick = onMarkMastered,
                    )
                }
                CloudMistakeActionPill(
                    label = s["studyroom.mistakes.cloud.archive"],
                    accent = false,
                    enabled = !busy,
                    onClick = onArchive,
                )
            }
        }
    }
}

@Composable
private fun CloudMistakeActionPill(
    label: String,
    accent: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.pill)
    val bg = if (accent) t.colors.okBg else t.colors.bg
    val fg = if (accent) t.colors.okDark else t.colors.muted
    val borderColor = if (accent) t.colors.okBg else t.colors.line
    Box(
        Modifier
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        EText(text = label, style = TextStyles.Micro, color = fg, maxLines = 1)
    }
}
