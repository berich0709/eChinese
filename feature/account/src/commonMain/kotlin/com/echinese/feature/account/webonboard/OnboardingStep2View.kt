package com.echinese.feature.account.webonboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.course.CourseSummary

private data class SelfLevelSpec(
    val id: String,
    val titleKey: String,
    val descKey: String,
)

private val SELF_LEVELS = listOf(
    SelfLevelSpec("zero", "learner.onboard.level_zero_title", "learner.onboard.level_zero_desc"),
    SelfLevelSpec("beginner", "learner.onboard.level_beginner_title", "learner.onboard.level_beginner_desc"),
    SelfLevelSpec("intermediate", "learner.onboard.level_intermediate_title", "learner.onboard.level_intermediate_desc"),
    SelfLevelSpec("unsure", "learner.onboard.level_unsure_title", "learner.onboard.level_unsure_desc"),
)

/**
 * 移动端原生两段式引导页（Step 2）：
 * - 课本场景支持实时搜索云端课程并一键置顶；
 * - 自主学 / 职场 / 备考场景提供 4 档自评 + 底部固定「先做 3 分钟双维摸底（推荐）」一键直达真实云端摸底接口。
 */
@Composable
internal fun OnboardingStep2View(
    selectedGoal: String,
    explainLang: LangCode,
    courses: List<CourseSummary>,
    textbookQuery: String,
    onQueryChange: (String) -> Unit,
    onBackStep: () -> Unit,
    onSwitchToSelf: () -> Unit,
    onPickTextbook: (String) -> Unit,
    onPickLevel: (String, Boolean) -> Unit,
    onSkip: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val isTextbook = selectedGoal == "textbook"

    val filteredCourses = remember(courses, textbookQuery, explainLang, s.lang) {
        val q = textbookQuery.trim().lowercase()
        if (q.isEmpty()) {
            courses
        } else {
            courses.filter { course ->
                course.title[explainLang].lowercase().contains(q) ||
                    course.title[s.lang].lowercase().contains(q) ||
                    course.id.lowercase().contains(q)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "top") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LearnerBackLink(text = s["learner.onboard.back_step"], onClick = onBackStep)
                    LearnerSoftTag(
                        text = s.format("learner.onboard.step_label", 2, 2),
                        tone = LearnerTagTone.Brand,
                    )
                }
            }

            item(key = "heading") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EText(
                        text = s[if (isTextbook) "learner.onboard.step2_textbook_title" else "learner.onboard.step2_level_title"],
                        style = TextStyles.H1.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
                        color = c.ink,
                    )
                    EText(
                        text = s[if (isTextbook) "learner.onboard.step2_textbook_sub" else "learner.onboard.step2_level_sub"],
                        style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = c.ink2,
                    )
                }
            }

            if (isTextbook) {
                item(key = "search") {
                    ETextField(
                        value = textbookQuery,
                        onValueChange = onQueryChange,
                        placeholder = s["learner.onboard.search_placeholder"],
                    )
                }

                if (filteredCourses.isEmpty()) {
                    item(key = "empty") {
                        LearnerSurfaceCard(gap = 10.dp) {
                            EText(
                                text = s["learner.onboard.no_textbook_match"],
                                style = TextStyles.Small,
                                color = c.muted,
                            )
                            LearnerPillCta(
                                text = s["learner.onboard.switch_to_self"],
                                style = LearnerPillStyle.Soft,
                                onClick = onSwitchToSelf,
                            )
                        }
                    }
                } else {
                    items(filteredCourses, key = { "course-${it.id}" }) { course ->
                        val title = course.title[explainLang].trim()
                            .ifBlank { course.title[s.lang].trim().ifBlank { "HSK ${course.level}" } }
                        LearnerSurfaceCard(
                            padding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                            onClick = { onPickTextbook(course.id) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    EText(
                                        text = title,
                                        style = TextStyles.Body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                                        color = c.ink,
                                    )
                                    if (course.lessonCount > 0) {
                                        EText(
                                            text = s.format("learner.onboard.lessons_count", course.lessonCount),
                                            style = TextStyles.Small.copy(fontSize = 12.sp),
                                            color = c.muted,
                                        )
                                    }
                                }
                                EIcon(EIcons.ChevR, c.muted, size = 18.dp)
                            }
                        }
                    }
                }
            } else {
                items(SELF_LEVELS, key = { it.id }) { level ->
                    LearnerSurfaceCard(
                        padding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                        onClick = { onPickLevel(level.id, level.id == "unsure") },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                EText(
                                    text = s[level.titleKey],
                                    style = TextStyles.Body.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                                    color = c.ink,
                                )
                                EText(
                                    text = s[level.descKey],
                                    style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 16.sp),
                                    color = c.ink2,
                                )
                            }
                            EIcon(EIcons.ChevR, c.muted, size = 18.dp)
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.card)
                .drawBehind {
                    drawLine(c.line, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
                }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isTextbook) {
                LearnerPillCta(
                    text = s["learner.onboard.switch_to_self"],
                    style = LearnerPillStyle.Soft,
                    fullWidth = true,
                    onClick = onSwitchToSelf,
                )
            } else {
                LearnerTactileButton(
                    text = s["learner.onboard.take_placement"],
                    trailingIcon = LearnerIcons.ArrowRight,
                    fullWidth = true,
                    onClick = { onPickLevel("unsure", true) },
                )
            }
            EText(
                text = s["learner.onboard.skip_step"],
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onSkip)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                style = TextStyles.Small,
                color = c.muted,
            )
        }
    }
}
