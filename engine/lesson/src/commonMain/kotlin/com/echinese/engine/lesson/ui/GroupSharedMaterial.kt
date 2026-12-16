package com.echinese.engine.lesson.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.StepGroup
import com.echinese.engine.step.api.StemColumn
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.LocalAutoplayAudio

/** 题组共享材料区的测试 tag：同组切题时用节点 id 断言共享区还是同一个实例。 */
internal object GroupSharedTags {
    const val Panel = "lesson_group_shared"
    const val Header = "lesson_group_shared_header"
}

/** 共享材料区标题：「共同材料 · 第 i / n 题」（i 从 1 起；三语在 LessonStrings）。 */
internal fun groupSharedTitle(strings: Strings, group: StepGroup): String =
    strings.format("lesson.group.shared", group.index + 1, group.count)

/**
 * 题组共享材料区：标题行（默认展开，点一下折叠到一行）+ 共享材料题干块。
 *
 * 调用方用 [StepGroup.id] 当 key 时，同组相邻小题切换会保留这里的折叠状态与共享块的组合
 * （共享音频不会因为切题重建而重播 / 被打断）；换组时整块重建、回到默认展开。
 * 共享材料的自动播放只在第一次出现时触发，折叠后再展开也不重播。
 *
 * [maxExpandedHeight] 限制展开后的高度，内容超出时在区内滚动（课时页把下方留给小题）；
 * 不传时由外层滚动容器决定高度（完成快照 / 答题纸）。
 */
@Composable
fun GroupSharedMaterial(
    group: StepGroup,
    catalog: StepCatalog,
    host: StepHost,
    modifier: Modifier = Modifier,
    maxExpandedHeight: Dp = Dp.Unspecified,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val hasShared = group.shared.isNotEmpty()
    var expanded by remember { mutableStateOf(true) }
    // 自动播放只给第一次出现：折叠时共享块会离开组合，直接再展开会让 AudioStem 的 LaunchedEffect 重跑。
    var autoplayDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { autoplayDone = true }
    val shape = RoundedCornerShape(t.radii.lg)
    // 有高度上限时共享内容在区内滚动（课时页把下方留给小题）；没有上限时交给外层滚动容器，
    // 不能再套一层 verticalScroll（高度约束无限会崩）。
    val bounded = maxExpandedHeight != Dp.Unspecified
    val scrollState = rememberScrollState()
    Column(
        modifier
            .fillMaxWidth()
            .then(if (bounded) Modifier.heightIn(max = maxExpandedHeight) else Modifier)
            .clip(shape)
            .background(t.colors.brandSoft, shape)
            .testTag(GroupSharedTags.Panel),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(
                    if (hasShared) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = { expanded = !expanded },
                        )
                    } else {
                        Modifier
                    },
                )
                .testTag(GroupSharedTags.Header)
                .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(
                text = groupSharedTitle(strings, group),
                modifier = Modifier.weight(1f),
                style = TextStyles.Label,
                color = t.colors.brandInk,
                maxLines = 1,
            )
            if (hasShared) {
                EIcon(
                    icon = if (expanded) EIcons.ChevD else EIcons.ChevR,
                    tint = t.colors.brandInk,
                    size = 16.dp,
                )
            }
        }
        if (expanded && hasShared) {
            CompositionLocalProvider(LocalAutoplayAudio provides (LocalAutoplayAudio.current && !autoplayDone)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(if (bounded) Modifier.verticalScroll(scrollState) else Modifier)
                        .padding(start = t.spacing.md, end = t.spacing.md, bottom = t.spacing.md),
                ) {
                    StemColumn(group.shared, catalog, host)
                }
            }
        }
    }
}
