package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.seal.Seal
import com.echinese.core.designsystem.components.seal.SealShape
import com.echinese.core.designsystem.components.seal.SealTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * 整门课学完的总结卡（卡片 ④）：课成绿方章 + 学完日期 + 单元 / 课 / 生词数 + 「学完你能」（课程 goals）
 * + 推荐的下一门（按级别 + 目的；没有就不显示）+「换一门课 · 课程目录」。
 */
@Composable
internal fun CourseCompleteCard(
    complete: CourseCompleteUi,
    courseTitle: LocalizedText,
    courseId: String,
    nav: Navigator,
    onSelectCourse: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    val goals = complete.goals.filter { it[lang].isNotBlank() }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.card,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                Seal(
                    text = s["learn.study.done.seal"],
                    shape = SealShape.Square,
                    tone = SealTone.Pass,
                    size = CompleteSealSize,
                )
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    complete.completedAtMs?.let { completedAt ->
                        EText(
                            text = s.format("learn.study.unit.done_on", s.formatDate(completedAt)),
                            style = TextStyles.Small,
                            color = t.colors.ok,
                            maxLines = 1,
                        )
                    }
                    EText(
                        text = courseTitle[lang],
                        style = TextStyles.SerifTitle,
                        color = t.colors.ink,
                        maxLines = 2,
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(t.radii.md))
                    .background(t.colors.bg)
                    .padding(vertical = t.spacing.sm),
            ) {
                CompleteStat(complete.unitCount, s["learn.study.done.units"], Modifier.weight(1f))
                CompleteStat(complete.lessonCount, s["learn.study.done.lessons"], Modifier.weight(1f))
                CompleteStat(complete.wordCount, s["learn.study.done.words"], Modifier.weight(1f))
            }
            if (goals.isNotEmpty()) {
                EText(
                    text = s["learn.study.done.can"],
                    style = TextStyles.Small,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    goals.forEach { goal ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                        ) {
                            Box(
                                Modifier
                                    .padding(top = CompleteBulletTop)
                                    .size(CompleteBulletSize)
                                    .clip(CircleShape)
                                    .background(t.colors.gold),
                            )
                            EText(
                                text = goal[lang],
                                style = TextStyles.Small,
                                color = t.colors.ink,
                                maxLines = 3,
                            )
                        }
                    }
                }
            }
            val nextId = complete.nextCourseId
            if (nextId != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(t.radii.md))
                        .background(t.colors.brand)
                        .padding(t.spacing.md),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                        EText(
                            text = s["learn.study.done.next"],
                            style = TextStyles.Micro,
                            color = t.colors.onBrand.copy(alpha = NextHintAlpha),
                            maxLines = 2,
                        )
                        EText(
                            text = complete.nextCourseTitle[lang],
                            style = TextStyles.SerifTitle,
                            color = t.colors.onBrand,
                            maxLines = 2,
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = t.spacing.xs)
                                .clip(RoundedCornerShape(t.radii.sm))
                                .background(t.colors.onBrand)
                                .clickable(role = Role.Button) { onSelectCourse(nextId) }
                                .padding(vertical = t.spacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            EText(
                                text = s["learn.study.done.next_action"],
                                style = TextStyles.Small,
                                color = t.colors.brand,
                                align = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            GhostButton(
                text = s["learn.study.done.catalog"],
                onClick = { nav.go(Route.CourseRoute(courseId)) },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
    }
}

@Composable
private fun CompleteStat(value: Int, label: String, modifier: Modifier) {
    val t = LocalTokens.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        EText(
            text = value.toString(),
            style = TextStyles.SerifTitle,
            color = t.colors.ink,
            maxLines = 1,
        )
        EText(
            text = label,
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 1,
        )
    }
}

private val CompleteSealSize = 64.dp
private val CompleteBulletSize = 4.dp
private val CompleteBulletTop = 6.dp
private const val NextHintAlpha = 0.85f
