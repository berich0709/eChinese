package com.echinese.feature.exam.prep

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.Paper
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.NoopMediaCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

internal enum class PaperLoadStatus { Loading, Ready, Failed }

private data class ExamPrepState(
    val status: PaperLoadStatus = PaperLoadStatus.Loading,
    val paper: Paper? = null,
    val sampleAudio: MediaRef? = null,
    val mediaProgress: PreloadProgress = PreloadProgress(),
    val retryingMedia: Boolean = false,
)

/**
 * Figma M-E2 考前须知、真实媒体预下载与设备试音必检页（[Route.ExamPrepRoute]，REQ-011）。
 * 卡片渲染拆在 [ExamPrepCards.kt] 以保持单文件精简。
 */
class ExamPrepEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer,
    private val media: MediaCache = NoopMediaCache,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.ExamPrepRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val target = route as Route.ExamPrepRoute
        val scope = rememberCoroutineScope()
        var retryPaperKey by remember { mutableStateOf(0) }
        var state by remember(target.paperId) { mutableStateOf(ExamPrepState()) }
        val audioState by audio.state.collectAsState()

        DisposableEffect(target.paperId) {
            onDispose { audio.stop() }
        }

        LaunchedEffect(target.paperId, retryPaperKey) {
            state = ExamPrepState(PaperLoadStatus.Loading)
            val paper = try {
                repos.play.paper(target.paperId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (paper == null) {
                state = ExamPrepState(PaperLoadStatus.Failed)
                return@LaunchedEffect
            }
            val sample = findFirstAudio(paper)
            val assets = paperMediaAssets(paper)
            state = ExamPrepState(
                status = PaperLoadStatus.Ready,
                paper = paper,
                sampleAudio = sample,
                mediaProgress = PreloadProgress(total = assets.size, done = 0),
            )
            if (assets.isNotEmpty()) {
                preloadMedia(
                    assets = assets,
                    fetch = { asset -> prefetchExamAsset(media, asset) },
                    onProgress = { progress -> state = state.copy(mediaProgress = progress) },
                )
            }
        }

        ExamPrepScreen(
            paperId = target.paperId,
            state = state,
            audioState = audioState,
            onPlayTestAudio = { state.sampleAudio?.let(audio::play) },
            onRetryPaper = { retryPaperKey++ },
            onRetryFailedMedia = {
                val failed = state.mediaProgress.failed
                if (failed.isEmpty() || state.retryingMedia) return@ExamPrepScreen
                scope.launch {
                    val total = state.mediaProgress.total
                    val succeededBefore = (total - failed.size).coerceAtLeast(0)
                    state = state.copy(
                        retryingMedia = true,
                        mediaProgress = PreloadProgress(total = total, done = succeededBefore),
                    )
                    preloadMedia(
                        assets = failed,
                        fetch = { asset -> prefetchExamAsset(media, asset) },
                        onProgress = { sub ->
                            state = state.copy(
                                mediaProgress = PreloadProgress(
                                    total = total,
                                    done = succeededBefore + sub.done,
                                    failed = sub.failed,
                                ),
                            )
                        },
                    )
                    state = state.copy(retryingMedia = false)
                }
            },
            onStart = { mode ->
                audio.stop()
                nav.back()
                nav.go(Route.PaperRoute(target.paperId, mode))
            },
            onBack = {
                audio.stop()
                nav.back()
            },
        )
    }
}

@Composable
private fun ExamPrepScreen(
    paperId: String,
    state: ExamPrepState,
    audioState: AudioState,
    onPlayTestAudio: () -> Unit,
    onRetryPaper: () -> Unit,
    onRetryFailedMedia: () -> Unit,
    onStart: (String) -> Unit,
    onBack: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var playedTest by remember(paperId) { mutableStateOf(false) }
    var audioConfirmed by remember(paperId) { mutableStateOf(false) }
    val paper = state.paper
    val hasListening = state.sampleAudio != null
    val totalMinutes = paper?.sections?.mapNotNull { it.durationSec }?.sum()?.takeIf { it > 0 }?.let { (it + 59) / 60 }
        ?: paper?.durationSec?.takeIf { it > 0 }?.let { (it + 59) / 60 }

    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
    ) {
        PrepTopBar(
            title = paper?.title?.get(s.lang)?.ifBlank { s["exam.v6prep.title"] } ?: s["exam.v6prep.title"],
            backLabel = s["exam.prep.back"],
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = t.spacing.page, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "structure") { PrepStructureCard(paper) }
            item(key = "preload") {
                PrepPreloadCard(
                    status = state.status,
                    progress = state.mediaProgress,
                    onRetryPaper = onRetryPaper,
                    onRetryFailedMedia = onRetryFailedMedia,
                )
            }
            item(key = "audio-check") {
                PrepAudioCheckCard(
                    paperReady = state.status == PaperLoadStatus.Ready,
                    sampleAudio = state.sampleAudio,
                    audioState = audioState,
                    playedTest = playedTest,
                    audioConfirmed = audioConfirmed,
                    onPlay = {
                        playedTest = true
                        onPlayTestAudio()
                    },
                    onToggleConfirm = { audioConfirmed = !audioConfirmed },
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(t.colors.card)
                .navigationBarsPadding()
                .padding(horizontal = t.spacing.page, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 试卷加载成功即可开考（媒体预下载失败不阻断）；有听力时需勾选试音确认，无听力直接放行。
            val canStart = state.status == PaperLoadStatus.Ready && (!hasListening || audioConfirmed)
            ExamButton(
                text = totalMinutes?.let { s.format("exam.v6prep.start_exam", it) }
                    ?: s["exam.v6prep.start_exam_plain"],
                onClick = { if (canStart) onStart("exam") },
                primary = true,
                modifier = Modifier.fillMaxWidth().alpha(if (canStart) 1f else 0.45f),
            )
            LineButton(
                text = s["exam.v6prep.start_practice"],
                onClick = { if (state.status == PaperLoadStatus.Ready) onStart("practice") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
