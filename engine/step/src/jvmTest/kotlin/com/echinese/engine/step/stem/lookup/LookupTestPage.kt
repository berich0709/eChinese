package com.echinese.engine.step.stem.lookup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.KindBadge
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.text.PinyinMode

/**
 * 截图 / 交互测试共用页面：模仿原型 #s-l-sentence 的顶部进度、题型、问题、句子卡片。
 * [topGap] 用来把句子压到面板高度附近，交互测试传更大的值验证打开面板后的自动滚动。
 */
@Composable
internal fun LookupTestPage(host: StepHost, controller: LookupController, topGap: Dp = 80.dp) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = t.spacing.page),
        ) {
            Spacer(Modifier.height(t.spacing.xxl))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(icon = EIcons.X, contentDescription = null, onClick = {})
                LinearBar(0.13f, Modifier.weight(1f).padding(horizontal = t.spacing.sm))
            }
            Spacer(Modifier.height(t.spacing.xxl))
            KindBadge("KALIMAT", icon = EIcons.Book)
            Spacer(Modifier.height(t.spacing.sm))
            EText("Ketuk karakter untuk melihat bacaan dan kata", style = TextStyles.Question)
            Spacer(Modifier.height(topGap))
            LookupHanziText(
                data = LookupFixtures.sentence,
                pinyinMode = PinyinMode.All,
                host = host,
                controller = controller,
            )
            Spacer(Modifier.height(t.spacing.xxl))
        }
        LookupPanelHost(controller = controller, host = host)
    }
}
