package com.echinese.feature.commerce.unlock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 解锁面板（原型 #s-unlock）：钥匙图标、offer 标题、权益清单（绿勾）、兑换码输入框与「激活」、
 * 「或」分隔线、扫码与联系机构两行、底部「应用内购买即将开放」。
 *
 * 只读 [UnlockUiState]、事件往上送；兑换成功的提示由调用方决定显示多久后关闭面板。
 * 文案全部来自 LocalStrings，颜色、圆角、间距全部来自 LocalTokens。
 */
@Composable
fun UnlockSheet(
    state: UnlockUiState,
    onCodeChange: (String) -> Unit,
    onActivate: () -> Unit,
    onScan: () -> Unit,
    onContact: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val lang = LocalStrings.current.lang
    val offer = state.offer
    val title = offer?.title?.get(lang)?.takeIf { it.isNotBlank() }
        ?: str("commerce.unlock.default_title")
    val benefits = offer?.benefits.orEmpty()

    BottomSheet(onDismiss = onDismiss, modifier = modifier) {
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(64.dp)
                .clip(RoundedCornerShape(t.radii.xxl))
                .background(t.colors.goldSoft),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(EIcons.Key, t.colors.goldDark, size = 32.dp)
        }
        Spacer(Modifier.height(t.spacing.md))
        EText(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            style = TextStyles.Question,
            align = TextAlign.Center,
        )
        if (benefits.isNotEmpty()) {
            Spacer(Modifier.height(t.spacing.md))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = t.spacing.xs, vertical = t.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                benefits.forEach { benefit ->
                    val text = benefit[lang]
                    if (text.isNotBlank()) BenefitRow(text)
                }
            }
        }
        Spacer(Modifier.height(t.spacing.lg))
        ETextField(
            value = state.code,
            onValueChange = onCodeChange,
            placeholder = str("commerce.unlock.code_placeholder"),
            leadingIcon = EIcons.Key,
            enabled = !state.busy,
            isError = state.errorKey != null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onActivate() }),
        )
        state.errorKey?.let { key ->
            EText(
                text = str(key),
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs, start = t.spacing.xs, end = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.bad,
            )
        }
        if (state.success) {
            EText(
                text = str("commerce.redeem_success"),
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm, start = t.spacing.xs, end = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.okDark,
            )
        }
        Spacer(Modifier.height(t.spacing.md))
        PrimaryButton(
            text = str("commerce.unlock.activate"),
            onClick = onActivate,
            enabled = state.canActivate,
        )
        OrDivider(str("commerce.unlock.or"))
        AltRow(EIcons.Qr, str("commerce.unlock.scan_qr"), onScan)
        AltRow(EIcons.Wa, str("commerce.unlock.contact"), onContact)
        Spacer(Modifier.height(t.spacing.lg))
        EText(
            text = str("commerce.unlock.iap_soon"),
            modifier = Modifier.fillMaxWidth(),
            style = TextStyles.Small,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}

/** 权益行：绿色勾 + 数据里的权益文案（内容文案，跟随讲解语言）。 */
@Composable
private fun BenefitRow(text: String) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(EIcons.Check, t.colors.ok, size = 20.dp)
        EText(text = text, modifier = Modifier.weight(1f), style = TextStyles.Body)
    }
}

/** 「或」分隔线（原型 .divider）：两侧 2dp 线，中间是当前语言的「或」。 */
@Composable
private fun OrDivider(text: String) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = t.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).height(2.dp).background(t.colors.line))
        EText(text = text, style = TextStyles.Small, color = t.colors.muted)
        Box(Modifier.weight(1f).height(2.dp).background(t.colors.line))
    }
}

/** 扫码 / 联系机构行（原型 .altrow）：图标、文案、右箭头，点击后由调用方决定去哪。 */
@Composable
private fun AltRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = t.spacing.md, horizontal = t.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EIcon(icon, t.colors.ink2)
            EText(text = text, modifier = Modifier.weight(1f), style = TextStyles.Title)
            EIcon(EIcons.ChevR, t.colors.muted)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
    }
}
