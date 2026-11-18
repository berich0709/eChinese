package com.echinese.feature.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.SectionTitle
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.practice.tools.PracticeToolsSlot

/**
 * 练习 Tab（原型 #s-practice）：页标题、今日复习大卡、错题本 / 生词本、专项练习 2×2。
 * 整页一个 LazyColumn；「工具」分组由 [PracticeToolsSlot] 占位，X-02 填充。
 */
@Composable
internal fun PracticeScreen(state: PracticeUiState, nav: Navigator) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    // 原型 html[lang=zh] .zhdup{display:none}：中文界面下中文小字与标题重复，不显示。
    val showChinese = strings.lang != Langs.ZH

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.xxl,
        ),
    ) {
        item(key = "title") {
            EText(
                text = strings["practice.title"],
                modifier = Modifier.padding(bottom = t.spacing.md),
                style = TextStyles.PageTitle,
            )
        }

        item(key = "review") {
            ReviewHero(state) { nav.go(Route.ReviewRoute("due")) }
        }

        item(key = "books") {
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                CountCard(
                    icon = EIcons.X,
                    iconTint = t.colors.bad,
                    iconBackground = t.colors.badBg,
                    title = strings["practice.wrong.title"],
                    count = state.wrongCount,
                    onClick = { nav.go(Route.ReviewRoute("wrong")) },
                    modifier = Modifier.weight(1f),
                )
                CountCard(
                    icon = EIcons.Cards,
                    iconTint = t.colors.brand,
                    iconBackground = t.colors.brandSoft,
                    title = strings["practice.words.title"],
                    count = state.wordCount,
                    onClick = { nav.go(Route.ReviewRoute("words")) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "skills-title") {
            SectionTitle(strings["practice.section.skills"])
        }

        item(key = "skills-row-1") {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                SkillCard(
                    icon = EIcons.Tone,
                    iconTint = t.colors.flame,
                    iconBackground = t.colors.goldSoft,
                    title = strings["practice.tone"],
                    subtitle = if (showChinese) strings["practice.tone.zh"] else null,
                    onClick = { nav.go(Route.ReviewRoute("tone")) },
                    modifier = Modifier.weight(1f),
                )
                SkillCard(
                    icon = EIcons.Headph,
                    iconTint = t.colors.blue,
                    iconBackground = t.colors.blueSoft,
                    title = strings["practice.listening"],
                    subtitle = if (showChinese) strings["practice.listening.zh"] else null,
                    onClick = { nav.go(Route.ReviewRoute("listening")) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "skills-row-2") {
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                SkillCard(
                    icon = EIcons.Book,
                    iconTint = t.colors.brandInk,
                    iconBackground = t.colors.brandSoft,
                    title = strings["practice.reading"],
                    subtitle = if (showChinese) strings["practice.reading.zh"] else null,
                    onClick = { nav.go(Route.ReviewRoute("reading")) },
                    modifier = Modifier.weight(1f),
                )
                SkillCard(
                    icon = EIcons.Pen,
                    iconTint = t.colors.goldDark,
                    iconBackground = t.colors.goldSoft,
                    title = strings["practice.hanzi"],
                    subtitle = if (showChinese) strings["practice.hanzi.zh"] else null,
                    onClick = { nav.go(Route.ReviewRoute("hanzi")) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item(key = "tools") {
            PracticeToolsSlot(nav)
        }
    }
}
