package com.echinese.feature.account.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.mascot.ChimeMascot
import com.echinese.core.designsystem.components.mascot.ChimeMood
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs

private val HeroShape = RoundedCornerShape(26.dp)
private val HeroHeight = 198.dp
private val HeroDepth = 5.dp
private val LangCardHeight = 56.dp
private val ChipShape = RoundedCornerShape(12.dp)
private val ChipDepth = 3.dp

private val languageOptions: List<Pair<LangCode, String>> = listOf(
    Langs.ID to "onboarding.lang.id",
    Langs.EN to "onboarding.lang.en",
    Langs.ZH to "onboarding.lang.zh",
)

/**
 * 欢迎 / 选界面语言页（原型 #s-welcome）：品牌大字 + 价值主张 + 三个语言大按钮 +「开始」。
 *
 * 只读 [selectedLang]，语言点击立即回传（由调用方写 uiLang，App 的 ETheme 随即换语言）；
 * 「开始」只回传，写入 onboarding/done 和跳登录由 [WelcomeEntry] 负责。
 * 语言按钮是当前语言的高亮大按钮；不写任何硬编码颜色或界面文案。
 */
@Composable
internal fun WelcomeScreen(
    selectedLang: LangCode,
    onSelectLang: (LangCode) -> Unit,
    onStart: () -> Unit,
    onExploreGuest: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = t.spacing.page),
    ) {
        BrandLogo()
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = t.spacing.xs, bottom = t.spacing.sm),
        ) {
            HeroCard()
            EText(
                text = strings["onboarding.title"],
                modifier = Modifier.padding(top = 18.dp),
                style = TextStyles.H1,
                color = t.colors.ink,
            )
            EText(
                text = strings["onboarding.subtitle"],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Body,
                color = t.colors.muted,
            )
            EText(
                text = strings["onboarding.lang_label"].uppercase(),
                modifier = Modifier.padding(top = t.spacing.lg, bottom = t.spacing.sm),
                style = TextStyles.Label,
                color = t.colors.muted,
                maxLines = 1,
            )
            LanguageRow(selectedLang = selectedLang, onSelectLang = onSelectLang)
            Spacer(Modifier.height(t.spacing.lg))
            WelcomeChimeBanner(message = strings["onboarding.chime.hello"])
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs, bottom = t.spacing.md),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PrimaryButton(
                text = strings["onboarding.start"],
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
            )
            if (onExploreGuest != null) {
                GhostButton(
                    text = strings["account.login.skip_to_onboarding"],
                    onClick = onExploreGuest,
                    modifier = Modifier.fillMaxWidth(),
                    color = t.colors.brandInk,
                )
            }
        }
    }
}

/** 左上角品牌：绿色圆角方块里的 e + eChinese。 */
@Composable
private fun BrandLogo() {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        Modifier.padding(top = t.spacing.sm, bottom = t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        Box(
            Modifier
                .size(34.dp)
                .drawBehind {
                    drawRoundRect(
                        color = t.colors.brandDark,
                        topLeft = Offset(0f, 3.dp.toPx()),
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(11.dp.toPx()),
                    )
                }
                .clip(RoundedCornerShape(11.dp))
                .background(t.colors.brand),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = strings["onboarding.brand_mark"],
                style = TextStyles.H2,
                color = t.colors.onBrand,
                maxLines = 1,
            )
        }
        EText(
            text = strings["onboarding.brand"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
    }
}

/** 品牌大卡片：品牌底 + 6dp 厚度、汉字 / 拼音、三个白色浮动小标签（原型 .hero-zh）。 */
@Composable
private fun HeroCard() {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = t.spacing.sm)
            .height(HeroHeight + HeroDepth)
            .drawBehind {
                drawRoundRect(
                    color = t.colors.brandDark,
                    topLeft = Offset(0f, HeroDepth.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(30.dp.toPx()),
                )
            }
            .padding(bottom = HeroDepth)
            .clip(HeroShape)
            .background(t.colors.brand, HeroShape),
    ) {
        Box(Modifier.fillMaxSize()) {
            // 两个半透明圆形装饰，不参与布局、不拦截手势。
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-60).dp, y = (-70).dp)
                    .size(220.dp)
                    .background(t.colors.onBrand.copy(alpha = 0.09f), CircleShape),
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 40.dp, y = 50.dp)
                    .size(160.dp)
                    .background(t.colors.onBrand.copy(alpha = 0.09f), CircleShape),
            )
            Column(
                Modifier.align(Alignment.Center).padding(bottom = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EText(
                    text = strings["onboarding.hero.hanzi"],
                    style = TextStyles.HanziXL,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
                EText(
                    text = strings["onboarding.hero.pinyin"],
                    modifier = Modifier.padding(top = t.spacing.xs),
                    style = TextStyles.H2,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
            }
            FloatyChip(
                text = strings["onboarding.hero.hsk"],
                modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 16.dp),
            )
            FloatyChip(
                text = strings["onboarding.hero.xp"],
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 22.dp),
            )
            FloatyChip(
                text = strings["onboarding.hero.skills"],
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 14.dp),
            )
        }
    }
}

/** 白色浮动小标签：3dp 厚度，文字品牌深色。 */
@Composable
private fun FloatyChip(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Box(
        modifier
            .drawBehind {
                drawRoundRect(
                    color = t.colors.ink.copy(alpha = 0.12f),
                    topLeft = Offset(0f, ChipDepth.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
            }
            .clip(ChipShape)
            .background(t.colors.card, ChipShape)
            .padding(horizontal = t.spacing.sm, vertical = 6.dp),
    ) {
        EText(
            text = text,
            style = TextStyles.Label,
            color = t.colors.brandInk,
            maxLines = 1,
        )
    }
}

/** 三选一语言按钮：选中时品牌浅底 + 品牌描边 + 厚度，未选中白底灰描边。 */
@Composable
private fun LanguageRow(selectedLang: LangCode, onSelectLang: (LangCode) -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        languageOptions.forEach { (code, labelKey) ->
            val selected = code == selectedLang
            ECard(
                modifier = Modifier.weight(1f).height(LangCardHeight),
                onClick = { onSelectLang(code) },
                raised = true,
                borderColor = if (selected) t.colors.brand else t.colors.line,
                background = if (selected) t.colors.brandSoft else t.colors.card,
                radius = t.radii.md,
                padding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EText(
                        text = strings[labelKey],
                        style = TextStyles.Small.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (selected) t.colors.brandInk else t.colors.ink,
                        align = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

/** Chime 小绿芽欢迎伴学气泡，让首屏第一眼建立数字人品牌印象。 */
@Composable
private fun WelcomeChimeBanner(message: String) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        background = t.colors.card,
        borderColor = t.colors.line,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChimeMascot(mood = ChimeMood.Happy, size = 66.dp)
            EText(
                text = message,
                modifier = Modifier.weight(1f),
                style = TextStyles.Small,
                color = t.colors.ink2,
                maxLines = 3,
            )
        }
    }
}
