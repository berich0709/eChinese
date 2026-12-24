package com.echinese.feature.profile.me

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.AssetGridTile
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * Figma v6「我的」页 2×2 学习资产卡区（M-B7 / R-07 / R-16）：
 * 将原书房的生词本、错题本、摸底报告、工具书全部无损挂载为 2×2 清爽二级入口。
 */
@Composable
internal fun MeAssetsGrid(state: MeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        EText(s["profile.v6.assets.title"], style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AssetGridTile(
                icon = EIcons.Star,
                title = s["profile.v6.assets.vocab"],
                subtitle = s.format("profile.v6.assets.vocab_sub", state.wordsLearned),
                tone = BadgeTone.Gold,
                onClick = { nav.go(Route.BookRoute("words")) },
                modifier = Modifier.weight(1f),
            )
            AssetGridTile(
                icon = EIcons.Pen,
                title = s["profile.v6.assets.mistakes"],
                subtitle = s["profile.v6.assets.mistakes_sub"],
                tone = BadgeTone.Danger,
                onClick = { nav.go(Route.BookRoute("mistakes")) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AssetGridTile(
                icon = EIcons.Check,
                title = s["profile.v6.assets.placement"],
                subtitle = s["profile.v6.assets.placement_sub"],
                tone = BadgeTone.Ok,
                onClick = {
                    if (state.goal != null) nav.go(Route.PlanResultRoute) else nav.go(Route.QuickCheckRoute())
                },
                modifier = Modifier.weight(1f),
            )
            AssetGridTile(
                icon = EIcons.Book,
                title = s["profile.v6.assets.tools"],
                subtitle = s["profile.v6.assets.tools_sub"],
                tone = BadgeTone.Brand,
                onClick = { nav.go(Route.BookRoute("dictionary")) },
                modifier = Modifier.weight(1f),
            )
        }
        if (state.equivalentLevel > 0) {
            ECard(
                modifier = Modifier.fillMaxWidth(),
                padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(
                        text = s.format("profile.me.header.equivalent", state.equivalentLevel),
                        style = TextStyles.Small,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    EText(
                        text = s["profile.v6.level.retest"],
                        style = TextStyles.Micro,
                        color = t.colors.brandInk,
                        modifier = Modifier.clickable(role = Role.Button) { nav.go(Route.QuickCheckRoute()) },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
