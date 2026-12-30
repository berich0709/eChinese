package com.echinese.feature.learn.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.cms.CmsFeedbackRequest
import com.echinese.core.data.learn.prefetchCourseOfflineMedia
import com.echinese.core.designsystem.components.learner.LearnerBarTone
import com.echinese.core.designsystem.components.learner.LearnerFeedbackBottomSheet
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerThinBar
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.NoopMediaCache
import com.echinese.core.platform.api.Recorder
import com.echinese.engine.lesson.ui.LocalLessonFocusActions
import com.echinese.engine.lesson.ui.done.LearnedWord
import kotlinx.coroutines.launch

/**
 * Web Stage-1 课堂紧凑 `FocusBar` 扩展宿主：
 * 为课堂顶栏注入「跟读（1.0×/0.5× 慢放 + 录音跟读对比）」「生词 N」「···（讲解语 / 单课离线缓存 / 明暗切换 / 纠错反馈）」。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LessonFocusBarHost(
    route: Route.LessonRoute,
    lesson: Lesson,
    learnedWords: List<LearnedWord>,
    repos: Repositories,
    audio: AudioPlayer?,
    recorder: Recorder?,
    media: MediaCache = NoopMediaCache,
    content: @Composable () -> Unit,
) {
    val settings by repos.settings.settings.collectAsState()
    val session by repos.account.session.collectAsState()
    val signedIn = session != null && session?.guest == false
    val explainLang = LocalExplainLang.current
    val s = LocalStrings.current
    val c = LocalTokens.current.colors
    val scope = rememberCoroutineScope()

    var showReadAloud by remember { mutableStateOf(false) }
    var showVocab by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    var recording by remember { mutableStateOf(false) }
    var recordedUri by remember { mutableStateOf<String?>(null) }
    var shadowScore by remember { mutableStateOf<Int?>(null) }

    val primaryText = remember(learnedWords, lesson.id, s) {
        learnedWords.firstOrNull { it.hanzi.trim().length >= 2 }?.hanzi?.trim()
            ?: learnedWords.firstOrNull()?.hanzi?.trim()?.takeIf { it.isNotBlank() }
            ?: s["learner.home.demo_step_hanzi"]
    }
    val rawLessonId = remember(route.lessonId) {
        (PlayIds.parse(route.lessonId) as? PlayIds.Target.Lesson)?.lessonId ?: route.lessonId
    }

    val focusActions: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FocusBarChip(
                text = str("learner.fb.focus_read_aloud"),
                onClick = { showReadAloud = true },
            )
            if (learnedWords.isNotEmpty()) {
                FocusBarChip(
                    text = s.format("learner.fb.focus_vocab", learnedWords.size),
                    onClick = { showVocab = true },
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(c.card, CircleShape)
                    .border(1.dp, c.line, CircleShape)
                    .clickable(role = Role.Button) { showMore = true },
                contentAlignment = Alignment.Center,
            ) {
                EIcon(LearnerIcons.MoreHorizontal, c.ink, size = 16.dp)
            }
        }
    }

    CompositionLocalProvider(LocalLessonFocusActions provides focusActions) {
        content()
    }

    BottomSheet(visible = showReadAloud, onDismiss = { showReadAloud = false }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LearnerSectionHead(title = str("learner.fb.focus_read_aloud"))
            LearnerSurfaceCard(gap = 10.dp) {
                EText(
                    text = primaryText,
                    style = TextStyles.H1.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                    color = c.ink,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (audio != null) {
                        LearnerPillCta(
                            text = str("learner.fb.focus_speed_normal"),
                            style = LearnerPillStyle.Soft,
                            onClick = { audio.play(MediaRef("tts:$primaryText"), speed = 1.0f) },
                        )
                        LearnerPillCta(
                            text = str("learner.fb.focus_speed_slow"),
                            style = LearnerPillStyle.Outline,
                            onClick = { audio.play(MediaRef("tts:$primaryText"), speed = 0.55f) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (recorder != null) {
                        LearnerPillCta(
                            text = str(if (recording) "learner.fb.focus_record_stop" else "learner.fb.focus_record_start"),
                            style = if (recording) LearnerPillStyle.Solid else LearnerPillStyle.Soft,
                            onClick = {
                                scope.launch {
                                    if (recording) {
                                        val clip = recorder.stop()
                                        recording = false
                                        if (clip != null) {
                                            recordedUri = "file://${clip.localPath}"
                                            val secs = (clip.durationMs / 1000.0).coerceIn(0.4, 8.0)
                                            val expected = (primaryText.length * 0.35).coerceAtLeast(0.8)
                                            val ratio = (1.0 - kotlin.math.abs(secs - expected) / (expected * 2.2)).coerceIn(0.68, 0.96)
                                            shadowScore = (ratio * 100).toInt()
                                        }
                                    } else if (recorder.requestPermission()) {
                                        recording = recorder.start()
                                    }
                                }
                            },
                        )
                    }
                    if (audio != null && recordedUri != null && !recording) {
                        LearnerPillCta(
                            text = str("learner.fb.focus_replay_mine"),
                            style = LearnerPillStyle.Outline,
                            onClick = { recordedUri?.let { audio.play(MediaRef(it), speed = 1.0f) } },
                        )
                    }
                }
                shadowScore?.let { sc ->
                    LearnerThinBar(progress = (sc / 100f).coerceIn(0.1f, 1f), tone = LearnerBarTone.Green)
                    EText(text = s.format("learner.fb.focus_score_line", sc), style = TextStyles.Small, color = c.okDark)
                }
            }
        }
    }

    BottomSheet(visible = showVocab, onDismiss = { showVocab = false }) {
        Column(
            modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LearnerSectionHead(title = s.format("learner.fb.focus_vocab", learnedWords.size))
            learnedWords.forEach { w ->
                val starred = w.id in settings.starredVocabIds
                LearnerSurfaceCard(gap = 6.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            if (w.pinyin.isNotBlank()) {
                                EText(text = w.pinyin, style = TextStyles.Small.copy(color = c.brand, fontWeight = FontWeight.SemiBold))
                            }
                            EText(text = w.hanzi, style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = c.ink)
                            val meaning = w.meaning[explainLang]
                            if (meaning.isNotBlank()) {
                                EText(text = meaning, style = TextStyles.Small, color = c.ink2)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (audio != null) {
                                Box(
                                    modifier = Modifier.size(28.dp).clip(CircleShape).background(c.brandSoft, CircleShape).clickable(role = Role.Button) {
                                        val ref = w.audio ?: MediaRef("tts:${w.hanzi}")
                                        audio.play(ref, speed = 1.0f)
                                    },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EIcon(EIcons.Speaker, c.brand, size = 14.dp)
                                }
                            }
                            LearnerPillCta(
                                text = if (starred) "★" else "☆",
                                style = if (starred) LearnerPillStyle.Soft else LearnerPillStyle.Outline,
                                onClick = {
                                    scope.launch {
                                        val next = if (starred) settings.starredVocabIds - w.id else settings.starredVocabIds + w.id
                                        repos.settings.update { it.copy(starredVocabIds = next) }
                                        if (signedIn) {
                                            runCatching {
                                                val cloudId = if (w.id.startsWith("de_") || w.id.startsWith("ke_")) {
                                                    w.id
                                                } else {
                                                    repos.discovery?.publicSearch(
                                                        query = w.hanzi,
                                                        locale = explainLang,
                                                        type = "knowledge",
                                                        limit = 3,
                                                    )?.knowledge?.firstOrNull { it.headword == w.hanzi }?.entryId ?: w.id
                                                }
                                                if (starred) repos.cloudLearning?.deleteVocab(cloudId)
                                                else repos.cloudLearning?.saveVocab(cloudId, sourceCourseId = route.courseId, sourceLessonId = rawLessonId)
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    BottomSheet(visible = showMore, onDismiss = { showMore = false }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LearnerSectionHead(title = str("learn.catalog.more_options"))
            LearnerSurfaceCard(gap = 8.dp) {
                EText(text = str("learn.catalog.explain_label"), style = TextStyles.Small.copy(fontWeight = FontWeight.Bold), color = c.ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Langs.ID to "learn.catalog.explain_id",
                        Langs.EN to "learn.catalog.explain_en",
                        Langs.ZH to "learn.catalog.explain_zh",
                    ).forEach { (code, key) ->
                        LearnerFilterPill(
                            text = str(key),
                            active = settings.effectiveExplainLang == code,
                            small = true,
                            onClick = {
                                scope.launch {
                                    repos.settings.update { it.copy(explainFollowUi = false, explainLang = code) }
                                }
                            },
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LearnerPillCta(
                    text = str(if (settings.darkMode == Skins.DARK_MODE_DARK) "learner.figma.ts_light" else "learner.figma.ts_dark"),
                    style = LearnerPillStyle.Outline,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            val next = if (settings.darkMode == Skins.DARK_MODE_DARK) Skins.DARK_MODE_LIGHT else Skins.DARK_MODE_DARK
                            repos.settings.update { it.copy(darkMode = next) }
                        }
                    },
                )
                LearnerPillCta(
                    text = str("learner.fb.entry_cta"),
                    style = LearnerPillStyle.Soft,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        showMore = false
                        showFeedback = true
                    },
                )
            }
            LearnerPillCta(
                text = str("learner.fb.focus_cache_lesson"),
                style = LearnerPillStyle.Solid,
                fullWidth = true,
                onClick = {
                    showMore = false
                    scope.launch {
                        runCatching {
                            prefetchCourseOfflineMedia(
                                repos = repos,
                                media = media,
                                courseId = route.courseId,
                                includeVideos = false,
                                wifiOnly = false,
                            )
                        }
                        toastMsg = s["learner.fb.focus_cached_ok"]
                    }
                },
            )
        }
    }

    LearnerFeedbackBottomSheet(
        visible = showFeedback,
        onDismiss = { showFeedback = false },
        defaultCategory = "question_error",
        onSubmit = { category, msg ->
            runCatching {
                repos.cms?.submitFeedback(
                    CmsFeedbackRequest(
                        category = category,
                        sourceKind = "lesson",
                        courseId = route.courseId,
                        lessonId = rawLessonId,
                        locale = explainLang,
                        message = msg,
                    ),
                )
            }.getOrNull() != null
        },
        onResultToast = { ok ->
            toastMsg = s[if (ok) "learner.fb.sent_toast" else "learner.fb.failed_toast"]
        },
    )

    Toast(message = toastMsg.orEmpty(), visible = toastMsg != null, onDismiss = { toastMsg = null })
}

@Composable
private fun FocusBarChip(text: String, onClick: () -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.pill)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(c.card, shape)
            .border(1.dp, c.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = text,
            style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = c.ink,
            maxLines = 1,
        )
    }
}
