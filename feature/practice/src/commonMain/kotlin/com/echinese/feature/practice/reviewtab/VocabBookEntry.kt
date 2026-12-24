package com.echinese.feature.practice.reviewtab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.CloudDictionaryItemDto
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.route.Route
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

private data class VocabWordItemUi(
    val id: String,
    val hanzi: String,
    val pinyin: String,
    val meaning: String,
    val example: String = "",
    val due: Boolean,
    val audio: MediaRef? = null,
)

/**
 * Figma `M-R1` 沉浸态 3 分钟纯汉字盲认微复习二级页（[Route.MicroReviewRoute]）：
 * 插件自声明 `shellMode = Immersive`，优先接入真实 FSRS `GET /v1/learning/review/queue` 与幂等离线队列提交。
 */
class MicroReviewEntry(
    private val repos: Repositories,
    private val clock: Clock,
    private val onlineFlow: StateFlow<Boolean>? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.MicroReviewRoute::class
    override val fullScreen: Boolean = true
    override val shellMode: ScreenShellMode = ScreenShellMode.Immersive
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        InterceptBack { nav.back() }
        val model = remember(repos) { ReviewMistakesModel(repos, clock) }
        val data by model.state.collectAsState(initial = model.last)
        val online = onlineFlow?.collectAsState()?.value ?: true
        val scope = rememberCoroutineScope()
        val c = LocalTokens.current.colors

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.card)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LearnerBackLink(text = str("nav.back"), onClick = nav::back)
                LearnerPillCta(
                    text = str("learner.review.tab_mistakes"),
                    style = LearnerPillStyle.Outline,
                    onClick = { nav.go(Route.MistakesRoute()) },
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                ReviewPageScreen(
                    data = data,
                    online = online,
                    clock = clock,
                    nav = nav,
                    onRate = { card, rating, durationMs ->
                        scope.launch { model.submitRating(card, rating, durationMs) }
                    },
                    onSuspend = { card ->
                        scope.launch { model.suspendCard(card) }
                    },
                    onAnotherRound = model::reload,
                )
            }
        }
    }
}

/**
 * Figma `M-R6` 我的生词本（[Route.VocabBookRoute]）：
 * 插件自声明 `shellMode = Browse`、`ownerTab = "me"`，整合云端复习词条 + `starredVocabIds` + `searchDictionary` 释义例句水合。
 */
class VocabBookEntry(
    private val repos: Repositories,
    private val clock: Clock,
    private val audio: AudioPlayer? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.VocabBookRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val ownerTab: String = "me"
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val model = remember(repos) { ReviewMistakesModel(repos, clock) }
        val data by model.state.collectAsState(initial = model.last)
        val settings by repos.settings.settings.collectAsState()
        val explainLang = LocalExplainLang.current
        val scope = rememberCoroutineScope()

        val hydrated by produceState(
            initialValue = emptyMap<String, CloudDictionaryItemDto>() to emptyMap<String, KnowledgePoint.Word>(),
            key1 = repos,
            key2 = settings.starredVocabIds,
            key3 = explainLang,
        ) {
            val dict = safePracticeCall {
                repos.cloudLearning?.searchDictionary(query = null, locale = explainLang, limit = 50)?.items
            }.orEmpty().associateBy { it.entryId }
            val allIds = (settings.starredVocabIds + data.roundCards.map { it.pointId } + data.mistakes.map { it.pointId }).toList()
            val words = if (allIds.isNotEmpty()) {
                safePracticeCall { repos.syllabus.pointsByIds(allIds) }
                    .orEmpty()
                    .filterIsInstance<KnowledgePoint.Word>()
                    .associateBy { it.id }
            } else {
                emptyMap()
            }
            value = dict to words
        }

        VocabBookScreen(
            data = data,
            starredIds = settings.starredVocabIds,
            cloudDictById = data.dictById + hydrated.first,
            localWordsById = hydrated.second,
            audio = audio,
            onToggleStar = { id ->
                scope.launch {
                    repos.settings.update { cur ->
                        val next = if (id in cur.starredVocabIds) cur.starredVocabIds - id else cur.starredVocabIds + id
                        cur.copy(starredVocabIds = next)
                    }
                }
            },
            nav = nav,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VocabBookScreen(
    data: ReviewMistakesData,
    starredIds: Set<String>,
    cloudDictById: Map<String, CloudDictionaryItemDto>,
    localWordsById: Map<String, KnowledgePoint.Word>,
    audio: AudioPlayer?,
    onToggleStar: (String) -> Unit,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    var filter by rememberSaveable { mutableStateOf("all") }

    val itemsList = remember(data, starredIds, cloudDictById, localWordsById, explainLang, s) {
        val byId = LinkedHashMap<String, VocabWordItemUi>()
        fun exampleOf(id: String): String {
            val d = cloudDictById[id]
            if (d?.exampleHanzi != null) {
                return listOfNotNull(d.exampleHanzi, d.exampleTranslation).filter { it.isNotBlank() }.joinToString(" — ")
            }
            val ex = localWordsById[id]?.examples?.firstOrNull()
            return listOfNotNull(ex?.text, ex?.translation?.get(explainLang)).filter { it.isNotBlank() }.joinToString(" — ")
        }
        data.roundCards.forEach { card ->
            byId[card.pointId] = VocabWordItemUi(
                id = card.pointId,
                hanzi = card.hanzi,
                pinyin = card.pinyin,
                meaning = card.meaning[explainLang].ifBlank { card.meaning[s.lang] }.ifBlank { cloudDictById[card.pointId]?.gloss.orEmpty() },
                example = exampleOf(card.pointId),
                due = true,
                audio = localWordsById[card.pointId]?.audio,
            )
        }
        data.mistakes.forEach { m ->
            if (m.pointId !in byId) {
                byId[m.pointId] = VocabWordItemUi(
                    id = m.pointId,
                    hanzi = m.hanzi,
                    pinyin = m.pinyin,
                    meaning = m.meaning[explainLang].ifBlank { m.meaning[s.lang] }.ifBlank { cloudDictById[m.pointId]?.gloss.orEmpty() },
                    example = exampleOf(m.pointId),
                    due = m.active,
                    audio = localWordsById[m.pointId]?.audio,
                )
            }
        }
        starredIds.forEach { sid ->
            if (sid !in byId) {
                val d = cloudDictById[sid]
                val lw = localWordsById[sid]
                val sampleIdx = sid.removePrefix("dict-").toIntOrNull()?.takeIf { it in 0..3 }
                byId[sid] = VocabWordItemUi(
                    id = sid,
                    hanzi = d?.hanzi ?: lw?.hanzi ?: sampleIdx?.let { s["learner.vocab.sample.$it.hz"] } ?: sid,
                    pinyin = d?.pinyin ?: lw?.pinyin ?: sampleIdx?.let { s["learner.vocab.sample.$it.py"] }.orEmpty(),
                    meaning = d?.gloss ?: lw?.meaning?.get(explainLang) ?: sampleIdx?.let { s["learner.vocab.sample.$it.tr"] }.orEmpty(),
                    example = exampleOf(sid),
                    due = false,
                    audio = lw?.audio,
                )
            }
        }

        if (byId.isNotEmpty()) {
            byId.values.toList()
        } else {
            (0..3).map { idx ->
                VocabWordItemUi(
                    id = "dict-$idx",
                    hanzi = s["learner.vocab.sample.$idx.hz"],
                    pinyin = s["learner.vocab.sample.$idx.py"],
                    meaning = s["learner.vocab.sample.$idx.tr"],
                    due = idx < 2,
                )
            }
        }
    }

    val dueCount = itemsList.count { it.due }
    val starredCount = itemsList.count { it.id in starredIds }
    val filtered = remember(itemsList, filter, starredIds) {
        when (filter) {
            "due" -> itemsList.filter { it.due }
            "starred" -> itemsList.filter { it.id in starredIds }
            else -> itemsList
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "head") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LearnerBackLink(text = str("nav.back"), onClick = nav::back)
                LearnerSoftCard(gap = 10.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        EText(
                            text = str("learner.vocab.title"),
                            style = TextStyles.H1.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold),
                            color = c.ink,
                        )
                        LearnerPillCta(
                            text = str("learner.vocab.start_review"),
                            style = LearnerPillStyle.Solid,
                            onClick = { nav.go(Route.MicroReviewRoute) },
                        )
                    }
                    EText(text = str("learner.vocab.subtitle"), style = TextStyles.Small, color = c.ink2)
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LearnerFilterPill(
                        text = s.format("learner.vocab.filter_all", itemsList.size),
                        active = filter == "all",
                        small = true,
                        onClick = { filter = "all" },
                    )
                    LearnerFilterPill(
                        text = s.format("learner.vocab.filter_due", dueCount),
                        active = filter == "due",
                        small = true,
                        onClick = { filter = "due" },
                    )
                    LearnerFilterPill(
                        text = s.format("learner.vocab.filter_starred", starredCount),
                        active = filter == "starred",
                        small = true,
                        onClick = { filter = "starred" },
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { word ->
            val starred = word.id in starredIds
            LearnerSurfaceCard(gap = 8.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (word.pinyin.isNotBlank()) {
                                EText(text = word.pinyin, style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = c.brand)
                            }
                            if (audio != null && word.audio != null) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(c.brandSoft, CircleShape)
                                        .clickable(role = Role.Button) { audio.play(word.audio) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    EIcon(EIcons.Speaker, c.brand, size = 13.dp, contentDescription = str("learner.vocab.play_audio"))
                                }
                            }
                        }
                        EText(text = word.hanzi, style = TextStyles.H2.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), color = c.ink)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnerSoftTag(
                            text = str(if (word.due) "learner.vocab.tag_due" else "learner.vocab.tag_mastered"),
                            tone = if (word.due) LearnerTagTone.Gold else LearnerTagTone.Green,
                        )
                        LearnerPillCta(
                            text = str(if (starred) "learner.vocab.star" else "learner.vocab.unstar"),
                            style = if (starred) LearnerPillStyle.Soft else LearnerPillStyle.Outline,
                            onClick = { onToggleStar(word.id) },
                        )
                    }
                }
                if (word.meaning.isNotBlank()) {
                    EText(text = word.meaning, style = TextStyles.Small.copy(fontSize = 13.sp), color = c.ink2)
                }
                if (word.example.isNotBlank()) {
                    EText(text = word.example, style = TextStyles.Small.copy(fontSize = 12.sp), color = c.muted)
                }
            }
        }
    }
}
