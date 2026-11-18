package com.echinese.engine.lesson.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.api.StepHost

/** 反馈浮层（原型 .fb）：固定在底部按钮上方，不改变页面高度。 */
@Composable
internal fun FeedbackPanel(state: LessonState, host: StepHost, modifier: Modifier = Modifier) {
    val t = LocalTokens.current.colors
    val s = LocalStrings.current
    val graded = state.result as? ScoreResult.Graded
    val (bg, ink, accent, titleKey) = when {
        graded == null -> Quad(t.goldSoft, t.goldDark, t.gold, "lesson.pending")
        graded.correct -> Quad(t.okBg, t.okDark, t.ok, "lesson.ok")
        else -> Quad(t.badBg, t.badDark, t.bad, "lesson.bad")
    }
    Box(modifier.fillMaxWidth().background(bg, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).padding(20.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).background(accent, CircleShape), contentAlignment = Alignment.Center) {
                    Image(rememberVectorPainter(if (graded?.correct == false) EIcons.X else EIcons.Check), null,
                        Modifier.size(20.dp), colorFilter = ColorFilter.tint(t.onBrand))
                }
                Spacer(Modifier.width(10.dp))
                EText(s[titleKey], style = TextStyles.H2, color = ink, modifier = Modifier.weight(1f))
                if (graded?.correct == true && state.xp > 0) EText("+10", style = TextStyles.Title, color = t.goldDark)
            }
            state.step.explanation?.let { EText(it[host.explainLang], style = TextStyles.Body, color = t.ink2) }
            if (graded?.correct == false) EText(s["lesson.ask_ai"], style = TextStyles.Small, color = t.badDark)
        }
    }
}

/** 整条降级链都不支持的步骤（E-08 会完善样式）。 */
@Composable
internal fun UnsupportedStep() {
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            EText(s["lesson.unsupported_title"], style = TextStyles.Title)
            EText(s["lesson.unsupported_body"], style = TextStyles.Small, color = LocalTokens.current.colors.muted)
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
