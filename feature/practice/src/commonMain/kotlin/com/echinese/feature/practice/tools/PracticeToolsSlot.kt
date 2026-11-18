package com.echinese.feature.practice.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.SectionTitle
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.practice.SkillCard

/**
 * 练习 Tab 末尾的「工具」分组（原型 #s-practice 的 .stile）：拼音表、定级测试。
 * 两格复用专项练习卡的样式；只负责跳转，页面由各自入口提供（定级测试的作答页在考试板块）。
 */
@Composable
internal fun PracticeToolsSlot(nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column {
        SectionTitle(s["practice.tools.section"])
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            SkillCard(
                icon = EIcons.Speaker,
                iconTint = t.colors.brand,
                iconBackground = t.colors.brandSoft,
                title = s["practice.tools.pinyin"],
                subtitle = s["practice.tools.pinyin.sub"],
                onClick = { nav.go(Route.PinyinChartRoute) },
                modifier = Modifier.weight(1f),
            )
            SkillCard(
                icon = EIcons.Target,
                iconTint = t.colors.exam2,
                iconBackground = t.colors.examSoft,
                title = s["practice.tools.placement"],
                subtitle = s["practice.tools.placement.sub"],
                onClick = { nav.go(Route.PlacementRoute) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
