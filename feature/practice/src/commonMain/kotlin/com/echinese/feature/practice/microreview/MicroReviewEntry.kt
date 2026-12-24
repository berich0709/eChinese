package com.echinese.feature.practice.microreview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudReviewSync
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.seal.Seal
import com.echinese.core.designsystem.components.seal.SealShape
import com.echinese.core.designsystem.components.seal.SealTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Figma R-03..R-05 全屏沉浸 3 分钟微复习流（[Route.MicroReviewRoute]）：
 * 无底栏、无积压总数恐吓，只显本轮轻量进度；翻面前严格隐拼音防假识字，翻面配朗读与语境例句 + 评分。
 * REQ-022：已登录非游客时优先拉取云端到期 FSRS 队列（带 4 档间隔预览与「暂停此卡」），404/离线自动回退本地队列。
 */
class MicroReviewEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer,
    /** 评分写作答记录的时间（REQ-012）。 */
    private val clock: Clock,
    /** 云端学习接口（REQ-022）；为 null 或离线时 100% 走本地模式。 */
    private val cloudLearning: CloudLearningApi? = null,
    /** 云端复习评分离线补传队列（REQ-022）；为 null 时直连提交或降级本地。 */
    private val cloudReviewSync: CloudReviewSync? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.MicroReviewRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val target = route as Route.MicroReviewRoute
        var loaded by remember(target.source) { mutableStateOf(false) }
        var state by remember(target.source) { mutableStateOf(MicroReviewState()) }
        val scope = rememberCoroutineScope()

        LaunchedEffect(target.source, cloudLearning, cloudReviewSync) {
            val cards = loadMicroReviewCards(repos, target.source, cloudLearning, cloudReviewSync)
            state = MicroReviewState.of(cards)
            loaded = true
        }

        val t = LocalTokens.current
        if (!loaded) {
            Box(Modifier.fillMaxSize().background(t.colors.bg))
            return
        }
        when {
            state.queue.isEmpty() -> MicroReviewEmpty(onBack = nav::back)
            state.finished -> MicroReviewDone(state = state, nav = nav)
            else -> MicroReviewActive(
                state = state,
                onPlay = { card -> card.audio?.let(audio::play) },
                onReveal = { state = state.reveal() },
                onRate = { rating ->
                    val current = state.current
                    val seq = state.index
                    val nowMs = clock.nowMs()
                    state = state.rate(rating)
                    if (current != null) {
                        // REQ-012：同时写作答记录到本地 FSRS，并向云端幂等提交（离线自动入补传队列）。
                        val attempt = microReviewAttempt(current, rating, nowMs, seq, target.source)
                        scope.launch {
                            try {
                                repos.study.record(listOf(attempt))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                            }
                            submitMicroReviewCloud(current, rating, nowMs, seq, cloudLearning, cloudReviewSync)
                        }
                    }
                },
                onSuspend = {
                    val current = state.current
                    state = state.suspendCurrent()
                    if (current != null) {
                        scope.launch {
                            suspendMicroReviewCloud(current, cloudLearning)
                        }
                    }
                },
                onClose = nav::back,
            )
        }
    }
}

@Composable
private fun MicroReviewActive(
    state: MicroReviewState,
    onPlay: (MicroCard) -> Unit,
    onReveal: () -> Unit,
    onRate: (MicroRating) -> Unit,
    onSuspend: () -> Unit,
    onClose: () -> Unit,
) {
    val card = state.current ?: return
    val t = LocalTokens.current
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current

    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = t.spacing.page, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(EIcons.X, s["practice.micro.close"], onClose)
            LinearBar(progress = state.progressFraction, modifier = Modifier.weight(1f), height = 8.dp)
            EText(
                text = "${(state.index + 1).coerceAtMost(state.queue.size)} / ${state.queue.size}",
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
        }

        // 宣纸主词卡
        ECard(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            background = t.colors.gridPaper,
            radius = t.radii.card,
            padding = PaddingValues(24.dp),
        ) {
            Box(Modifier.fillMaxSize()) {
                if (card.cloudReviewItemId != null) {
                    CloudSuspendPill(
                        onSuspend = onSuspend,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    StatusBadge(
                        text = if (card.cloudReviewItemId != null) {
                            s["practice.micro.source_cloud"]
                        } else {
                            s.format("practice.micro.source", card.level)
                        },
                        tone = BadgeTone.Brand,
                    )
                    Spacer(Modifier.height(24.dp))
                    EText(
                        text = card.hanzi,
                        style = TextStyles.HanziXL,
                        color = t.colors.ink,
                        align = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))

                    if (!state.flipped) {
                        EText(
                            text = s["practice.micro.front_hint"],
                            style = TextStyles.Small,
                            color = t.colors.muted,
                            align = TextAlign.Center,
                        )
                    } else {
                        if (card.pinyin.isNotBlank()) {
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(t.radii.pill))
                                    .background(t.colors.brandSoft)
                                    .clickable(role = Role.Button) { onPlay(card) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EIcon(EIcons.Speaker, t.colors.brand, size = 18.dp)
                                EText(card.pinyin, style = TextStyles.H2, color = t.colors.brandInk, maxLines = 1)
                            }
                            Spacer(Modifier.height(14.dp))
                        }
                        val meaningText = card.meaning[explainLang].ifBlank { card.meaning[s.lang] }
                        if (meaningText.isNotBlank()) {
                            EText(
                                text = meaningText,
                                style = TextStyles.Title,
                                color = t.colors.ink,
                                align = TextAlign.Center,
                            )
                        }
                        CloudRemedialHint(card)
                        if (card.exampleText.isNotBlank()) {
                            Spacer(Modifier.height(20.dp))
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(t.radii.md))
                                    .background(t.colors.card)
                                    .border(1.dp, t.colors.line, RoundedCornerShape(t.radii.md))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                EText(s["practice.micro.example"], style = TextStyles.Micro, color = t.colors.muted)
                                EText(card.exampleText, style = TextStyles.Body, color = t.colors.ink)
                                val tr = card.exampleTranslation[explainLang].ifBlank { card.exampleTranslation[s.lang] }
                                if (tr.isNotBlank()) {
                                    EText(tr, style = TextStyles.Small, color = t.colors.muted)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!state.flipped) {
            PrimaryButton(
                text = s["practice.micro.reveal"],
                onClick = onReveal,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            MicroReviewRatingBar(card = card, onRate = onRate)
        }
    }
}

@Composable
private fun MicroReviewDone(state: MicroReviewState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = t.spacing.page, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Seal(text = s["practice.micro.done.seal"], shape = SealShape.Square, tone = SealTone.Pass, size = 84.dp)
        Spacer(Modifier.height(18.dp))
        EText(s["practice.micro.done.title"], style = TextStyles.H2, color = t.colors.ink, align = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        EText(s["practice.micro.done.sub"], style = TextStyles.Body, color = t.colors.muted, align = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        ECard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatCol(state.totalInitial.toString(), s["practice.micro.done.reviewed"])
                StatCol(state.knownCount.toString(), s["practice.micro.done.known"])
                StatCol(state.forgotCount.toString(), s["practice.micro.done.requeue"])
            }
        }
        Spacer(Modifier.height(24.dp))
        PrimaryButton(
            text = s["practice.micro.done.home"],
            onClick = { nav.back() },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        LineButton(
            text = s["practice.micro.done.mistakes"],
            onClick = {
                nav.back()
                nav.go(Route.BookRoute("mistakes"))
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StatCol(value: String, label: String) {
    val t = LocalTokens.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        EText(value, style = TextStyles.H2, color = t.colors.ink)
        EText(label, style = TextStyles.Micro, color = t.colors.muted)
    }
}

@Composable
private fun MicroReviewEmpty(onBack: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .padding(horizontal = t.spacing.page),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EText(s["practice.micro.empty.title"], style = TextStyles.H2, color = t.colors.ink, align = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        EText(s["practice.micro.empty.sub"], style = TextStyles.Body, color = t.colors.muted, align = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        PrimaryButton(text = s["practice.micro.empty.action"], onClick = onBack)
    }
}
