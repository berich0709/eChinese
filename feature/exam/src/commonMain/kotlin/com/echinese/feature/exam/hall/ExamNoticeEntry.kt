package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerBarTone
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerThinBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Web `#/exams/:examId/notice` 开考须知页（沉浸态 `shellMode = Immersive`）：
 * 支持试音与资源就绪检查，开考进入 `Route.OnlineExamRoute`（云端）或 `Route.PaperRoute`（本地离线模拟卷）。
 */
class ExamNoticeEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.ExamNoticeRoute::class
    override val fullScreen: Boolean = true
    override val shellMode: ScreenShellMode = ScreenShellMode.Immersive
    override val skinTier: Int = 3

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val examId = (route as Route.ExamNoticeRoute).examId
        val session by repos.account.session.collectAsState()
        val signedIn = session != null && session?.guest == false
        InterceptBack { nav.back() }
        val state by produceState(
            initialValue = LearnerExamDetailUiState(),
            key1 = repos,
            key2 = examId,
            key3 = session?.userId,
        ) {
            value = loadLearnerExamDetailState(repos, examId, signedIn)
        }
        ExamNoticeScreen(
            state = state,
            audio = audio,
            onBack = nav::back,
            onStartExam = {
                nav.back()
                if (state.isOnline) {
                    nav.go(Route.OnlineExamRoute(examId, state.activeAttemptId))
                } else {
                    nav.go(Route.PaperRoute(examId, "exam"))
                }
            },
        )
    }
}

@Composable
internal fun ExamNoticeScreen(
    state: LearnerExamDetailUiState,
    audio: AudioPlayer,
    onBack: () -> Unit,
    onStartExam: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()

    var soundPlayed by remember(state.examId) { mutableStateOf(false) }
    var soundProgress by remember(state.examId) { mutableStateOf(0f) }
    var soundConfirmed by remember(state.examId) { mutableStateOf(false) }
    var downloadProgress by remember(state.examId) { mutableStateOf(0f) }
    var downloadReady by remember(state.examId) { mutableStateOf(false) }

    LaunchedEffect(state.loaded, state.examId, motion) {
        if (!state.loaded) return@LaunchedEffect
        if (motion == MotionLevel.Off) {
            downloadProgress = 1f
            downloadReady = true
        } else {
            downloadProgress = 0.45f
            delay(140)
            downloadProgress = 0.85f
            delay(140)
            downloadProgress = 1f
            downloadReady = true
        }
    }

    val playTestSound: () -> Unit = {
        soundPlayed = true
        val ref = state.sampleAudio ?: MediaRef("tts:${resolveExamTitle(state.title, state.level, s)}")
        runCatching { audio.play(ref) }
        if (motion == MotionLevel.Off) {
            soundProgress = 1f
        } else {
            scope.launch {
                soundProgress = 0.35f
                delay(150)
                soundProgress = 0.75f
                delay(150)
                soundProgress = 1f
            }
        }
    }

    val stepsReady = soundConfirmed && downloadReady

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "top") {
            LearnerBackLink(text = s["learner.exam.back"], onClick = onBack)
        }

        if (!state.loaded) return@LazyColumn

        item(key = "heading") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                EText(
                    text = resolveExamTitle(state.title, state.level, s),
                    style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                    color = c.muted,
                )
                EText(
                    text = s["learner.exam.notice_title"],
                    style = TextStyles.H1.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                    color = c.ink,
                )
            }
        }

        item(key = "rules") {
            LearnerSurfaceCard(gap = 10.dp) {
                state.parts.forEach { part ->
                    NoticeBulletRow(
                        boldPrefix = resolvePartTitle(part.partKind, part.index, s, part.customTitle),
                        body = s.format("learner.exam.minutes_unit", part.durationMinutes),
                    )
                }
                if (state.parts.size > 1) {
                    NoticeBulletRow(body = s["learner.exam.notice_no_return"])
                }
                NoticeBulletRow(body = s["learner.exam.notice_timing"])
                if (state.hasListening) {
                    NoticeBulletRow(body = s["learner.exam.notice_recording"])
                }
                NoticeBulletRow(body = s["learner.exam.notice_score"])
            }
        }

        item(key = "step-sound") {
            LearnerSurfaceCard(gap = 14.dp) {
                NoticeStepHeader(number = "1", title = s["learner.exam.sound_check"])
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LearnerPillCta(
                        text = s[if (soundPlayed) "learner.exam.play_again" else "learner.exam.play_test_sound"],
                        style = LearnerPillStyle.Outline,
                        onClick = playTestSound,
                    )
                    LearnerThinBar(
                        progress = soundProgress,
                        modifier = Modifier.weight(1f),
                        tone = LearnerBarTone.Brand,
                    )
                }
                val canToggle = soundPlayed || soundConfirmed
                Row(
                    modifier = Modifier
                        .alpha(if (canToggle) 1f else 0.45f)
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (canToggle) {
                                Modifier.clickable(role = Role.Checkbox) { soundConfirmed = !soundConfirmed }
                            } else {
                                Modifier
                            },
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val boxShape = RoundedCornerShape(6.dp)
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(boxShape)
                            .background(if (soundConfirmed) c.brand else c.card, boxShape)
                            .border(1.5.dp, if (soundConfirmed) c.brand else c.line, boxShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (soundConfirmed) {
                            EIcon(EIcons.Check, c.onBrand, size = 13.dp)
                        }
                    }
                    EText(text = s["learner.exam.can_hear"], style = TextStyles.Body, color = c.ink)
                }
            }
        }

        item(key = "step-download") {
            val downloadTitle = s[
                if (state.hasListening) "learner.exam.download_recording" else "learner.exam.download_images",
            ]
            LearnerSurfaceCard(gap = 12.dp) {
                NoticeStepHeader(number = "2", title = downloadTitle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LearnerThinBar(
                        progress = downloadProgress,
                        modifier = Modifier.weight(1f),
                        tone = if (downloadReady) LearnerBarTone.Green else LearnerBarTone.Brand,
                    )
                    val loadedMb = if (downloadReady) state.estimatedMediaMb else "0.8"
                    EText(
                        text = s.format("learner.exam.download_size", loadedMb, state.estimatedMediaMb),
                        style = TextStyles.Small.copy(fontSize = 12.sp),
                        color = c.muted,
                    )
                }
                if (downloadReady) {
                    EText(
                        text = s["learner.exam.downloaded"],
                        style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ok,
                    )
                }
            }
        }

        item(key = "start-action") {
            LearnerTactileButton(
                text = s["learner.exam.start"],
                enabled = stepsReady,
                fullWidth = true,
                onClick = onStartExam,
            )
        }
    }
}

@Composable
private fun NoticeBulletRow(body: String, boldPrefix: String? = null) {
    val c = LocalTokens.current.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(c.brand, CircleShape),
        )
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (boldPrefix != null) {
                EText(text = boldPrefix, style = TextStyles.Body.copy(fontWeight = FontWeight.Bold), color = c.ink)
            }
            EText(text = body, style = TextStyles.Body, color = c.ink2)
        }
    }
}

@Composable
private fun NoticeStepHeader(number: String, title: String) {
    val c = LocalTokens.current.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier.size(24.dp).clip(CircleShape).background(c.brandSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            EText(text = number, style = TextStyles.Small.copy(fontWeight = FontWeight.Bold), color = c.brand)
        }
        EText(text = title, style = TextStyles.H2.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold), color = c.ink)
    }
}
