package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.launch

/**
 * 6 类全站统一纠错与产品意见反馈文案表（前缀 `learner.fb.`，供「我的 → 帮助与反馈」与课堂 `···` 共用）。
 */
object LearnerFeedbackStrings : StringTable {
    override val prefix = "learner.fb."

    override val id = mapOf(
        "learner.fb.entry_cta" to "Bantuan & Masukan",
        "learner.fb.sheet_title" to "Koreksi Soal & Masukan",
        "learner.fb.cat_translation" to "Terjemahan",
        "learner.fb.cat_audio" to "Audio / Suara",
        "learner.fb.cat_question_error" to "Soal Keliru",
        "learner.fb.cat_phonetics" to "Pinyin / Nada",
        "learner.fb.cat_ui_bug" to "Tampilan",
        "learner.fb.cat_suggestion" to "Saran Fitur",
        "learner.fb.placeholder" to "Ceritakan detail kendala atau saranmu di sini…",
        "learner.fb.submit" to "Kirim Masukan",
        "learner.fb.sending" to "Mengirim…",
        "learner.fb.sent_toast" to "Terima kasih! Masukanmu sudah kami terima.",
        "learner.fb.failed_toast" to "Gagal mengirim saat ini. Coba lagi nanti.",
        "learner.fb.sound_effects" to "Efek Suara Belajar & Stempel",
        "learner.fb.focus_read_aloud" to "Tirukan",
        "learner.fb.focus_vocab" to "Kata {0}",
        "learner.fb.focus_speed_normal" to "1.0× Normal",
        "learner.fb.focus_speed_slow" to "0.5× Lambat",
        "learner.fb.focus_record_start" to "Rekam Suara",
        "learner.fb.focus_record_stop" to "Selesai Rekam",
        "learner.fb.focus_replay_mine" to "Putar Rekamanku",
        "learner.fb.focus_cache_lesson" to "Simpan Pelajaran Ini Offline",
        "learner.fb.focus_cached_ok" to "Media pelajaran ini siap offline ✓",
        "learner.fb.focus_score_line" to "Kelancaran & ritme nada: {0} poin",
    )

    override val en = mapOf(
        "learner.fb.entry_cta" to "Help & Feedback",
        "learner.fb.sheet_title" to "Report an Issue or Feedback",
        "learner.fb.cat_translation" to "Translation",
        "learner.fb.cat_audio" to "Audio Issue",
        "learner.fb.cat_question_error" to "Question Error",
        "learner.fb.cat_phonetics" to "Pinyin / Tones",
        "learner.fb.cat_ui_bug" to "Display Bug",
        "learner.fb.cat_suggestion" to "Feature Idea",
        "learner.fb.placeholder" to "Describe what looked off or share your suggestion…",
        "learner.fb.submit" to "Submit Feedback",
        "learner.fb.sending" to "Submitting…",
        "learner.fb.sent_toast" to "Thank you! Your feedback has been submitted.",
        "learner.fb.failed_toast" to "Could not send feedback right now. Please try again.",
        "learner.fb.sound_effects" to "Learning & Seal Sound Effects",
        "learner.fb.focus_read_aloud" to "Shadow",
        "learner.fb.focus_vocab" to "Words {0}",
        "learner.fb.focus_speed_normal" to "1.0× Normal",
        "learner.fb.focus_speed_slow" to "0.5× Slow",
        "learner.fb.focus_record_start" to "Record Voice",
        "learner.fb.focus_record_stop" to "Stop Recording",
        "learner.fb.focus_replay_mine" to "Replay My Voice",
        "learner.fb.focus_cache_lesson" to "Cache This Lesson Offline",
        "learner.fb.focus_cached_ok" to "Lesson media cached offline ✓",
        "learner.fb.focus_score_line" to "Tone & rhythm score: {0}",
    )

    override val zh = mapOf(
        "learner.fb.entry_cta" to "帮助与纠错反馈",
        "learner.fb.sheet_title" to "内容纠错与意见反馈",
        "learner.fb.cat_translation" to "翻译不准",
        "learner.fb.cat_audio" to "音频问题",
        "learner.fb.cat_question_error" to "题目有误",
        "learner.fb.cat_phonetics" to "拼音注音",
        "learner.fb.cat_ui_bug" to "界面异常",
        "learner.fb.cat_suggestion" to "功能建议",
        "learner.fb.placeholder" to "请描述你发现的题目问题、发音异常或改进建议…",
        "learner.fb.submit" to "提交反馈",
        "learner.fb.sending" to "提交中…",
        "learner.fb.sent_toast" to "感谢反馈！我们已收到你的建议。",
        "learner.fb.failed_toast" to "暂时无法提交，请检查网络后重试。",
        "learner.fb.sound_effects" to "学习与落章音效",
        "learner.fb.focus_read_aloud" to "跟读",
        "learner.fb.focus_vocab" to "生词 {0}",
        "learner.fb.focus_speed_normal" to "1.0× 常速",
        "learner.fb.focus_speed_slow" to "0.5× 慢速示范",
        "learner.fb.focus_record_start" to "点击开口跟读",
        "learner.fb.focus_record_stop" to "完成跟读录音",
        "learner.fb.focus_replay_mine" to "回放我的跟读",
        "learner.fb.focus_cache_lesson" to "单课离线缓存本节音频",
        "learner.fb.focus_cached_ok" to "本课音频与配图已离线就绪 ✓",
        "learner.fb.focus_score_line" to "跟读流畅度与声调节奏：{0} 分",
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnerFeedbackBottomSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    defaultCategory: String = "suggestion",
    onSubmit: suspend (category: String, message: String) -> Boolean,
    onResultToast: (Boolean) -> Unit = {},
) {
    val c = LocalTokens.current.colors
    val scope = rememberCoroutineScope()
    var category by remember(visible, defaultCategory) { mutableStateOf(defaultCategory) }
    var message by remember(visible) { mutableStateOf("") }
    var sending by remember(visible) { mutableStateOf(false) }

    BottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LearnerSectionHead(title = str("learner.fb.sheet_title"))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "translation" to "learner.fb.cat_translation",
                    "audio" to "learner.fb.cat_audio",
                    "question_error" to "learner.fb.cat_question_error",
                    "phonetics" to "learner.fb.cat_phonetics",
                    "ui_bug" to "learner.fb.cat_ui_bug",
                    "suggestion" to "learner.fb.cat_suggestion",
                ).forEach { (cat, key) ->
                    LearnerFilterPill(
                        text = str(key),
                        active = category == cat,
                        small = true,
                        softActive = true,
                        onClick = { category = cat },
                    )
                }
            }

            val boxShape = RoundedCornerShape(LearnerRadiusMd)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .clip(boxShape)
                    .background(c.bg, boxShape)
                    .border(1.dp, c.line, boxShape)
                    .padding(12.dp),
            ) {
                if (message.isEmpty()) {
                    EText(text = str("learner.fb.placeholder"), style = TextStyles.Small, color = c.muted)
                }
                BasicTextField(
                    value = message,
                    onValueChange = { message = it },
                    textStyle = TextStyles.Body.copy(color = c.ink),
                    cursorBrush = SolidColor(c.brand),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            LearnerTactileButton(
                text = str(if (sending) "learner.fb.sending" else "learner.fb.submit"),
                enabled = !sending && message.trim().length >= 2,
                fullWidth = true,
                onClick = {
                    val clean = message.trim()
                    if (clean.length < 2 || sending) return@LearnerTactileButton
                    sending = true
                    scope.launch {
                        val ok = onSubmit(category, clean)
                        sending = false
                        if (ok) {
                            onDismiss()
                        }
                        onResultToast(ok)
                    }
                },
            )
        }
    }
}
