package com.echinese.feature.learn.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

@Composable
internal fun GlobalSearchMobileHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onCancel: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val barShape = RoundedCornerShape(LearnerRadiusMd)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.card)
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 40.dp)
                .clip(barShape)
                .background(c.bg, barShape)
                .border(1.5.dp, c.brand.copy(alpha = 0.45f), barShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EIcon(EIcons.Search, c.brand, size = 17.dp)
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    EText(text = str("learner.search.placeholder"), style = TextStyles.Small, color = c.muted, maxLines = 1)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyles.Body.copy(color = c.ink, fontSize = 14.sp),
                    cursorBrush = SolidColor(c.brand),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Box(Modifier.clickable(role = Role.Button, onClick = onClear).padding(3.dp)) {
                    EIcon(EIcons.X, c.muted, size = 15.dp)
                }
            }
        }
        EText(
            text = str("learner.search.cancel"),
            modifier = Modifier.clickable(role = Role.Button, onClick = onCancel).padding(horizontal = 4.dp, vertical = 6.dp),
            style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = c.brand,
        )
    }
}

@Composable
internal fun MiZiGeDictionaryCard(
    entry: DictCardUi,
    starred: Boolean,
    onPlayAudio: (() -> Unit)?,
    onToggleStar: () -> Unit,
    onOpenSourceCourse: (() -> Unit)? = null,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    LearnerSurfaceCard(gap = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val gridShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier.size(60.dp).clip(gridShape).background(c.gridPaper, gridShape).border(1.5.dp, c.gridBorder, gridShape),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawLine(c.gridLine, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 1.dp.toPx())
                    drawLine(c.gridLine, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.dp.toPx())
                }
                EText(text = entry.singleChar, style = TextStyles.HanziM.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold), color = c.ink)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (entry.pinyin.isNotBlank()) {
                        EText(text = entry.pinyin, style = TextStyles.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = c.brand)
                    }
                    if (onPlayAudio != null) {
                        Box(
                            modifier = Modifier.size(26.dp).clip(CircleShape).background(c.brandSoft, CircleShape).clickable(role = Role.Button, onClick = onPlayAudio),
                            contentAlignment = Alignment.Center,
                        ) {
                            EIcon(EIcons.Speaker, c.brand, size = 14.dp, contentDescription = str("learner.search.play_audio"))
                        }
                    }
                }
                EText(text = entry.word, style = TextStyles.H2.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold), color = c.ink)
                if (entry.meaning.isNotBlank()) {
                    EText(text = entry.meaning, style = TextStyles.Small.copy(fontSize = 13.sp), color = c.ink2)
                }
            }
            LearnerPillCta(
                text = str(if (starred) "learner.search.saved_vocab" else "learner.search.save_vocab"),
                style = if (starred) LearnerPillStyle.Soft else LearnerPillStyle.Outline,
                onClick = onToggleStar,
            )
        }
        if (entry.example.isNotBlank()) {
            EText(text = entry.example, style = TextStyles.Small.copy(fontSize = 12.sp), color = c.muted)
        }
        if (!entry.sourceLabel.isNullOrBlank() && onOpenSourceCourse != null) {
            EText(
                text = s.format("learner.search.source_prefix", entry.sourceLabel),
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenSourceCourse),
                style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = c.brand,
            )
        }
    }
}
