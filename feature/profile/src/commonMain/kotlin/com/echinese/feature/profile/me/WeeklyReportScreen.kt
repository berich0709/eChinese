package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.ButtonTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.ShareService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * P25 周报：顶部是 4:5 的分享卡（昵称 / 周次、提分、三项数字、7 天分钟柱、eChinese 页脚），
 * 底部「分享给家长（WhatsApp）」。
 *
 * 点分享时把卡片的 GraphicsLayer 导出成 ARGB 像素，走 [ShareService.shareImage]（系统分享面板可发到
 * WhatsApp / LINE / Instagram）；平台不支持图片分享时退回文字，文字也失败再复制 shareUrl 并 Toast。
 * 像素读取在协程里做，不阻塞点击。文案全部来自 LocalStrings，颜色与圆角只从 LocalTokens 取。
 */
@Suppress("DEPRECATION")
@Composable
internal fun WeeklyReportScreen(
    state: WeeklyReportUiState,
    nav: Navigator,
    share: ShareService,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val clipboard = LocalClipboardManager.current
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var toast by remember { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf(false) }
    val report = state.report
    val card = remember(report, state.accountName, s) {
        report?.let { weeklyShareCardUi(it, state.accountName, s) }
    }
    val onShare: () -> Unit = {
        if (report == null || card == null) {
            toast = s["profile.me.report.share_unavailable"]
        } else if (!sharing) {
            sharing = true
            scope.launch {
                val text = buildShareText(report, state.accountName, s)
                val image = try {
                    captureCard(layer)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                val outcome = shareWeeklyReport(
                    image = image,
                    text = text,
                    shareUrl = report.shareUrl,
                    share = share,
                    copyLink = { url -> clipboard.setText(AnnotatedString(url)) },
                )
                toast = when (outcome) {
                    WeeklyShareOutcome.LinkCopied -> s["profile.me.report.share_copied"]
                    WeeklyShareOutcome.Unavailable -> s["profile.me.report.share_unavailable"]
                    WeeklyShareOutcome.Image, WeeklyShareOutcome.Text -> null
                }
                sharing = false
            }
        }
    }
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            // 分享卡固定 360dp：左右不留页面内边距，保证 390dp 宽的手机上完整显示；
            // 其他行自己加 page 内边距。
            contentPadding = PaddingValues(top = t.spacing.xs, bottom = t.spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            item(key = "report-top") {
                Box(Modifier.padding(horizontal = t.spacing.page)) { ReportTopBar(nav) }
            }
            when {
                !state.loaded -> item(key = "report-loading") { Spacer(Modifier.size(1.dp)) }
                report == null || card == null -> item(key = "report-empty") {
                    EText(
                        text = s["profile.me.report.empty"],
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = t.spacing.page, vertical = t.spacing.xl),
                        style = TextStyles.Body,
                        color = t.colors.muted,
                        align = TextAlign.Center,
                    )
                }

                else -> {
                    item(key = "report-card") {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            WeeklyShareCard(card, layer)
                        }
                    }
                    item(key = "report-share") {
                        Box(Modifier.padding(horizontal = t.spacing.page)) {
                            PrimaryButton(
                                text = s["profile.me.report.share"],
                                onClick = onShare,
                                enabled = !sharing,
                                tone = ButtonTone.Ok,
                                icon = EIcons.WhatsApp,
                            )
                        }
                    }
                    item(key = "report-tip") {
                        EText(
                            text = s["profile.me.report.tip"],
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = t.spacing.page),
                            style = TextStyles.Small,
                            color = t.colors.muted,
                            align = TextAlign.Center,
                        )
                    }
                }
            }
        }
        Toast(
            message = toast.orEmpty(),
            visible = toast != null,
            onDismiss = { toast = null },
        )
    }
}

/** 顶部返回 + 居中标题（原型 topBar）。 */
@Composable
private fun ReportTopBar(nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            icon = EIcons.ChevL,
            contentDescription = s["profile.me.report.back"],
            onClick = { nav.back() },
        )
        EText(
            text = s["profile.me.report.title"],
            modifier = Modifier.weight(1f),
            style = TextStyles.H2,
            color = t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
        Spacer(Modifier.size(TopBarActionSize))
    }
}

/**
 * 把卡片图层导出成 ARGB 像素：转位图与读像素都在协程里，读像素放到后台线程，
 * 大图（低端机 3x 密度约 1080×1350）也不卡点击。
 */
private suspend fun captureCard(layer: GraphicsLayer): ShareImageData {
    val image = layer.toImageBitmap()
    val argb = withContext(Dispatchers.Default) {
        IntArray(image.width * image.height).also { image.readPixels(it) }
    }
    return ShareImageData(width = image.width, height = image.height, argb = argb)
}

private val TopBarActionSize = 40.dp
