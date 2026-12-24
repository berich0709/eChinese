package com.echinese.feature.account.webonboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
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

internal data class ScenarioGoalSpec(
    val id: String,
    val titleKey: String,
    val descKey: String,
)

internal val SCENARIO_GOALS = listOf(
    ScenarioGoalSpec("textbook", "learner.onboard.goal_textbook_title", "learner.onboard.goal_textbook_desc"),
    ScenarioGoalSpec("workplace", "learner.onboard.goal_workplace_title", "learner.onboard.goal_workplace_desc"),
    ScenarioGoalSpec("self", "learner.onboard.goal_self_title", "learner.onboard.goal_self_desc"),
    ScenarioGoalSpec("exam", "learner.onboard.goal_exam_title", "learner.onboard.goal_exam_desc"),
)

/**
 * 移动端原生两段式学习人群选择页（Step 1）：
 * - 上方紧凑横向卡片一屏展示全部 4 类学习人群，无需滚动即可全览；
 * - 底部吸底固定操作栏（`下一步` 主按钮 + `注册/登录` + `先随便逛逛`），单手拇指直接可达。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnboardingStep1View(
    selectedGoal: String,
    selectedExplainLang: LangCode,
    signedIn: Boolean,
    onSelectExplainLang: (LangCode) -> Unit,
    onSelectGoalOnly: (String) -> Unit = {},
    onChooseGoal: (String) -> Unit,
    onOpenLogin: () -> Unit,
    onSkip: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current

    Column(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LearnerSoftTag(
                        text = s.format("learner.onboard.step_label", 1, 2),
                        tone = LearnerTagTone.Brand,
                    )
                    EText(
                        text = s["learner.onboard.title"],
                        style = TextStyles.H1.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp),
                        color = c.ink,
                    )
                    EText(
                        text = s["learner.onboard.subtitle"],
                        style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = c.ink2,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EText(
                            text = s["learner.onboard.exp_locale_label"],
                            style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = c.muted,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "zh" to s["learner.onboard.lang_zh"],
                                "en" to s["learner.onboard.lang_en"],
                                "id" to s["learner.onboard.lang_id"],
                            ).forEach { (code, label) ->
                                LearnerFilterPill(
                                    text = label,
                                    active = selectedExplainLang == code,
                                    small = true,
                                    onClick = { onSelectExplainLang(code) },
                                )
                            }
                        }
                    }
                }
            }

            items(SCENARIO_GOALS, key = { it.id }) { spec ->
                val selected = selectedGoal == spec.id
                ScenarioCard(
                    spec = spec,
                    selected = selected,
                    onClick = {
                        if (selected) {
                            onChooseGoal(spec.id)
                        } else {
                            onSelectGoalOnly(spec.id)
                        }
                    },
                )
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LearnerTactileButton(
                text = s["learner.onboard.next_step"],
                trailingIcon = LearnerIcons.ArrowRight,
                fullWidth = true,
                onClick = { onChooseGoal(selectedGoal) },
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!signedIn) {
                    EText(
                        text = s["learner.onboard.register_or_signin"],
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(role = Role.Button, onClick = onOpenLogin)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                        color = c.brand,
                    )
                    EText(
                        text = "·",
                        style = TextStyles.Small,
                        color = c.muted,
                    )
                }
                EText(
                    text = s["learner.onboard.browse_first"],
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button, onClick = onSkip)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    style = TextStyles.Small,
                    color = c.muted,
                )
            }
        }
    }
}

@Composable
private fun ScenarioCard(
    spec: ScenarioGoalSpec,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val (iconBg, iconFg, icon) = when (spec.id) {
        "textbook" -> Triple(c.brandSoft, c.brand, LearnerIcons.BookOpen)
        "workplace" -> Triple(c.goldSoft, c.goldDark, EIcons.Clock)
        "self" -> Triple(c.okBg, c.okDark, EIcons.Globe)
        else -> Triple(c.goldSoft, c.goldDark, EIcons.Exam)
    }
    val iconShape = RoundedCornerShape(LearnerRadiusLg)

    LearnerSurfaceCard(
        selected = selected,
        padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(iconShape)
                    .background(iconBg, iconShape),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(icon, iconFg, size = 20.dp)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                EText(
                    text = s[spec.titleKey],
                    style = TextStyles.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                    color = c.ink,
                    maxLines = 1,
                )
                EText(
                    text = s[spec.descKey],
                    style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = c.ink2,
                    maxLines = 2,
                )
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) c.brand else c.sunken, CircleShape)
                    .border(1.dp, if (selected) c.brand else c.line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    EIcon(EIcons.Check, c.onBrand, size = 13.dp)
                }
            }
        }
    }
}
