package com.echinese.feature.learn.paths

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.paths.PublicLearningPathSummaryDto
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

@Composable
internal fun LearningPathsRail(
    paths: List<PublicLearningPathSummaryDto>,
    activePathSlug: String?,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LearnerSectionHead(title = str("learner.path.rail_title"))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            paths.forEach { path ->
                val isActive = activePathSlug == path.slug
                val pTitle = normalizedLocalizedText(path.title)[s.lang]
                    .ifBlank { normalizedLocalizedText(path.title)[explainLang] }
                    .ifBlank { path.slug }
                val pSub = normalizedLocalizedText(path.subtitle)[s.lang]
                    .ifBlank { normalizedLocalizedText(path.subtitle)[explainLang] }
                LearnerSurfaceCard(
                    modifier = Modifier.width(268.dp),
                    selected = isActive,
                    gap = 8.dp,
                    onClick = { nav.go(Route.LearningPathRoute(path.slug)) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        LearnerSoftTag(
                            text = formatPathLevelBadge(path.levelTag),
                            tone = LearnerTagTone.Brand,
                        )
                        if (isActive) {
                            LearnerSoftTag(
                                text = str("learner.path.active_badge"),
                                tone = LearnerTagTone.Green,
                            )
                        }
                    }
                    EText(
                        text = pTitle,
                        style = TextStyles.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                        maxLines = 2,
                    )
                    if (pSub.isNotBlank()) {
                        EText(
                            text = pSub,
                            style = TextStyles.Small.copy(fontSize = 12.sp),
                            color = c.ink2,
                            maxLines = 2,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        EText(
                            text = s.format("learner.path.rail_meta", path.stageCount, path.courseCount),
                            style = TextStyles.Small.copy(fontSize = 11.sp),
                            color = c.muted,
                        )
                        EText(
                            text = str("learner.path.open_cta"),
                            style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = c.brand,
                        )
                    }
                }
            }
        }
    }
}

internal fun formatPathLevelBadge(levelTag: String): String {
    val clean = levelTag.removePrefix("level:").uppercase()
    return when {
        clean.startsWith("HSK30-") -> "HSK 3.0 L" + clean.removePrefix("HSK30-")
        clean.startsWith("HSK") -> clean.replace("-", " ")
        clean.isNotBlank() -> clean
        else -> "HSK"
    }
}
