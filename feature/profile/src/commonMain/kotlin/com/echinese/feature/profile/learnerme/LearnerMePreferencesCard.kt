package com.echinese.feature.profile.learnerme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode

private val GOAL_KEYS = listOf(
    "textbook" to "learner.me.goal_textbook",
    "workplace" to "learner.me.goal_workplace",
    "self" to "learner.me.goal_self",
    "exam" to "learner.me.goal_exam",
)

private val DAILY_PRESETS = listOf(
    "lessons" to 1,
    "lessons" to 2,
    "minutes" to 15,
    "minutes" to 30,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LearnerMePreferencesCard(
    state: LearnerMeUiState,
    onSelectGoal: (String) -> Unit,
    onSelectLevel: (String) -> Unit,
    onSelectDailyGoal: (String, Int) -> Unit,
    onSelectUiLang: (LangCode) -> Unit,
    onSelectExplainLang: (LangCode?) -> Unit,
    onToggleAlwaysShowTranslation: (Boolean) -> Unit,
    onToggleSoundOn: (Boolean) -> Unit = {},
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current

    LearnerSurfaceCard(gap = 16.dp) {
        EText(
            text = s["learner.me.preferences_title"],
            style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = c.ink,
        )

        SettingPillSection(title = s["learner.me.primary_goal"]) {
            GOAL_KEYS.forEach { (goal, labelKey) ->
                LearnerFilterPill(
                    text = s[labelKey],
                    active = state.primaryGoal == goal,
                    small = true,
                    onClick = { onSelectGoal(goal) },
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))

        SettingPillSection(title = s["learner.me.self_level"]) {
            LEVEL_KEYS.forEach { (level, labelKey) ->
                LearnerFilterPill(
                    text = s[labelKey],
                    active = state.selfAssessedLevel == level,
                    small = true,
                    onClick = { onSelectLevel(level) },
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))

        SettingPillSection(title = s["learner.me.daily_goal"]) {
            DAILY_PRESETS.forEach { (type, target) ->
                val label = if (type == "lessons") {
                    s.format("learner.me.daily_lessons", target)
                } else {
                    s.format("learner.me.daily_minutes", target)
                }
                LearnerFilterPill(
                    text = label,
                    active = state.dailyGoalType == type && state.dailyGoalTarget == target,
                    small = true,
                    onClick = { onSelectDailyGoal(type, target) },
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))

        SettingPillSection(title = s["learner.me.ui_language"]) {
            state.uiLangOptions.forEach { opt ->
                val label = opt.customLabel ?: when (opt.code) {
                    "zh" -> s["learner.me.lang_zh"]
                    "en" -> s["learner.me.lang_en"]
                    "id" -> s["learner.me.lang_id"]
                    else -> opt.code.uppercase()
                }
                LearnerFilterPill(
                    text = label,
                    active = state.uiLang == opt.code,
                    small = true,
                    onClick = { onSelectUiLang(opt.code) },
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))

        SettingPillSection(
            title = s["learner.me.exp_language"],
            hint = s["learner.me.exp_language_hint"],
        ) {
            LearnerFilterPill(
                text = s["learner.me.exp_follow_ui"],
                active = state.explainFollowUi,
                small = true,
                onClick = { onSelectExplainLang(null) },
            )
            listOf(
                "zh" to s["learner.me.lang_zh"],
                "en" to s["learner.me.lang_en"],
                "id" to s["learner.me.lang_id"],
            ).forEach { (code, label) ->
                LearnerFilterPill(
                    text = label,
                    active = !state.explainFollowUi && state.explainLang == code,
                    small = true,
                    onClick = { onSelectExplainLang(code) },
                )
            }
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(
                text = s["learner.me.always_show_trans"],
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                style = TextStyles.Body.copy(fontWeight = FontWeight.Medium),
                color = c.ink,
            )
            LearnerToggleSwitch(
                checked = state.alwaysShowTranslation,
                onCheckedChange = onToggleAlwaysShowTranslation,
            )
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(
                text = s["learner.fb.sound_effects"],
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                style = TextStyles.Body.copy(fontWeight = FontWeight.Medium),
                color = c.ink,
            )
            LearnerToggleSwitch(
                checked = state.soundOn,
                onCheckedChange = onToggleSoundOn,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingPillSection(
    title: String,
    hint: String? = null,
    pills: @Composable () -> Unit,
) {
    val c = LocalTokens.current.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            EText(text = title, style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            if (hint != null) {
                EText(text = hint, style = TextStyles.Small.copy(fontSize = 12.sp), color = c.muted)
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            pills()
        }
    }
}

@Composable
internal fun LearnerToggleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.pill)
    Box(
        modifier = Modifier
            .width(46.dp)
            .height(26.dp)
            .clip(shape)
            .background(if (checked) c.brand else c.sunken, shape)
            .border(1.dp, if (checked) c.brand else c.line, shape)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) c.onBrand else c.muted, CircleShape),
        )
    }
}
