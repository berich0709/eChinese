package com.echinese.feature.learn.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.RingProgress
import com.echinese.core.designsystem.components.text.CountingText
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.components.text.formatThousands
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.content.Course
import com.echinese.core.model.learning.ProgressSnapshot

/**
 * 学习 Tab 顶部 HUD（原型 `.hud`）：课程胶囊（科目徽标 + 等级 + 下拉箭头，整块可点）、
 * 连续天数、今日 XP、今日目标环，底部一条 2dp 分隔线。
 *
 * [course] 或 [progress] 为 null 时用灰块骨架占位，不展示假数据也不崩溃。
 */
@Composable
fun LearnHud(course: Course?, progress: ProgressSnapshot?, onCourseClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(modifier.fillMaxWidth().background(t.colors.bg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = t.spacing.lg, end = t.spacing.lg, top = t.spacing.xs, bottom = t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // 长标题在胶囊内省略，避免把右侧统计挤出屏幕。
            CourseChip(course, onCourseClick, strings.lang, Modifier.widthIn(max = 180.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                // 从课时回来时 progress 已经涨了：两个数字都从 0 滚到新值，让 XP 的上涨看得见。
                val lang = strings.lang
                val xpFormatter = remember(lang) {
                    { xp: Int -> formatThousands(xp, xpSeparator(lang)) }
                }
                HudStat(EIcons.Flame, progress?.streakDays, t.colors.flame, strings["learn.hud.streak"])
                HudStat(EIcons.Bolt, progress?.xpToday, t.colors.goldDark, strings["learn.hud.xp"], formatter = xpFormatter)
                GoalRing(progress)
            }
        }
        // 原型 .hud 的 border-bottom: 2px solid var(--line)
        Box(Modifier.fillMaxWidth().height(2.dp).background(t.colors.line))
    }
}

/** 左侧课程胶囊（原型 .course-chip）：整块可点，打开课程切换。 */
@Composable
private fun CourseChip(course: Course?, onClick: () -> Unit, lang: LangCode, modifier: Modifier) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = modifier.semantics { contentDescription = strings["learn.hud.course"] },
        onClick = onClick,
        radius = t.radii.md,
        padding = PaddingValues(start = t.spacing.xs, end = t.spacing.sm, top = t.spacing.xs, bottom = t.spacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            if (course == null) {
                SkeletonBlock(width = 34.dp, height = 18.dp)
                SkeletonBlock(width = 56.dp, height = 16.dp)
            } else {
                SubjectBadge(courseBadge(course))
                EText(
                    courseLabel(course, lang),
                    style = TextStyles.Body.copy(fontWeight = FontWeight.ExtraBold),
                    color = t.colors.ink,
                    maxLines = 1,
                )
            }
            EIcon(EIcons.ChevD, t.colors.ink, size = 18.dp)
        }
    }
}

/** 科目小徽标（原型 .course-chip .flag）：品牌底 + onBrand 文字。 */
@Composable
private fun SubjectBadge(text: String) {
    val t = LocalTokens.current
    Box(
        Modifier
            .clip(RoundedCornerShape(t.radii.sm))
            .background(t.colors.brand)
            .padding(horizontal = t.spacing.xs, vertical = t.spacing.xs),
    ) {
        EText(text, style = TextStyles.Micro, color = t.colors.onBrand, maxLines = 1)
    }
}

/** 右侧单个统计（原型 .hs）：火焰 / 闪电 + 数值；[value] 为 null 时显示骨架块，有值时从 0 滚到新值。 */
@Composable
private fun HudStat(
    icon: ImageVector,
    value: Int?,
    color: Color,
    label: String,
    formatter: (Int) -> String = { it.toString() },
) {
    val t = LocalTokens.current
    Row(
        Modifier.padding(horizontal = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        EIcon(icon, color, contentDescription = label)
        if (value == null) {
            SkeletonBlock(width = 26.dp, height = 14.dp)
        } else {
            // 首次显示直接是终值（每次回到学习页都会重新组合，不要每次从 0 数起）；停留期间数值变化才滚动
            val firstShown = remember { value }
            CountingText(
                value = value,
                from = firstShown,
                style = TextStyles.Body.copy(fontWeight = FontWeight.ExtraBold),
                color = color,
                maxLines = 1,
                formatter = formatter,
            )
        }
    }
}

/** 今日 XP 的千分位分隔符：与「我的」页 formatXp 一致（印尼语点、英语逗号、中文不分隔）。 */
private fun xpSeparator(lang: LangCode): String = when (lang) {
    Langs.ID -> "."
    Langs.EN -> ","
    else -> ""
}

/** 今日目标环（D-05 RingProgress，原型 .ring-mini）：minutesToday / dailyGoalMinutes。 */
@Composable
private fun GoalRing(progress: ProgressSnapshot?) {
    val strings = LocalStrings.current
    val fraction = progress?.let { dailyGoalFraction(it.minutesToday, it.dailyGoalMinutes) } ?: 0f
    val description = progress?.let { strings.format("learn.hud.goal", it.dailyGoalMinutes, it.minutesToday) }
    val ringModifier = if (description == null) Modifier else Modifier.semantics { contentDescription = description }
    RingProgress(progress = fraction, modifier = ringModifier)
}

/** 骨架态的灰块：颜色只从 token 取，不做动画（低端机约束）。 */
@Composable
private fun SkeletonBlock(width: Dp, height: Dp) {
    val t = LocalTokens.current
    Box(
        Modifier
            .size(width, height)
            .clip(RoundedCornerShape(t.radii.xs))
            .background(t.colors.line),
    )
}

/**
 * 今日目标比例：目标为 0 或负数时返回 0（避免除以 0），超过目标按 100% 显示。
 * 抽成纯函数便于单测覆盖边界数据。
 */
internal fun dailyGoalFraction(minutesToday: Int, dailyGoalMinutes: Int): Float {
    if (dailyGoalMinutes <= 0) return 0f
    return (minutesToday.toFloat() / dailyGoalMinutes).coerceIn(0f, 1f)
}

/** 课程胶囊左侧的学科徽标：取学科代码并大写（如 hsk → HSK）；数据缺失时返回空串。 */
internal fun courseBadge(course: Course): String = course.subjectId.uppercase()

/** 课程胶囊主文案：优先等级（如 HSK 2），没有等级时回退到当前语言的课程标题。 */
internal fun courseLabel(course: Course, lang: LangCode): String =
    course.level?.takeIf { it.isNotBlank() } ?: course.title[lang]
