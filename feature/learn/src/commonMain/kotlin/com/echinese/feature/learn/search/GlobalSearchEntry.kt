package com.echinese.feature.learn.search

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.cms.CmsFeedbackRequest
import com.echinese.core.designsystem.components.learner.FigmaCompactFeedCard
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerMiniCard
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.learner.coverArtForCourse
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Web `#/search` 三合一公开全局搜索与田字格词典页（接入 `/v1/discovery/public/search`、`search_hot` 热搜与缺词建议上报）。
 */
class GlobalSearchEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.GlobalSearchRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val skinTier: Int = 1
    override val hasCustomTopBar: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.GlobalSearchRoute
        val settings by repos.settings.settings.collectAsState()
        val session by repos.account.session.collectAsState()
        val signedIn = session != null && session?.guest == false
        val scope = rememberCoroutineScope()
        val staticCatalog by produceState(GlobalSearchStaticCatalog(), repos, signedIn, settings.uiLang) {
            value = loadGlobalSearchStaticCatalog(repos, signedIn, settings.uiLang)
        }
        GlobalSearchScreen(
            initialQuery = r.query,
            repos = repos,
            staticCatalog = staticCatalog,
            starredIds = settings.starredVocabIds,
            signedIn = signedIn,
            audio = audio,
            onToggleStar = { id, sourceCourseId ->
                scope.launch {
                    val wasStarred = id in settings.starredVocabIds
                    repos.settings.update { cur ->
                        val next = if (wasStarred) cur.starredVocabIds - id else cur.starredVocabIds + id
                        cur.copy(starredVocabIds = next)
                    }
                    if (signedIn) {
                        if (wasStarred) {
                            safeSearchLoad { repos.cloudLearning?.deleteVocab(id) }
                        } else {
                            safeSearchLoad { repos.cloudLearning?.saveVocab(entryId = id, sourceCourseId = sourceCourseId) }
                        }
                    }
                }
            },
            nav = nav,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlobalSearchScreen(
    initialQuery: String,
    repos: Repositories,
    staticCatalog: GlobalSearchStaticCatalog,
    starredIds: Set<String>,
    signedIn: Boolean,
    audio: AudioPlayer?,
    onToggleStar: (String, String?) -> Unit,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val scope = rememberCoroutineScope()
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var tab by rememberSaveable { mutableStateOf("all") }
    var levelFilter by rememberSaveable { mutableStateOf("") }
    var recentList by remember { mutableStateOf(readRecentSearches()) }
    var liveResult by remember { mutableStateOf(LivePublicSearchResultUi()) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query, levelFilter, explainLang, staticCatalog) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            liveResult = LivePublicSearchResultUi()
            return@LaunchedEffect
        }
        delay(220)
        recentList = pushRecentSearch(trimmed)
        liveResult = executeUnifiedPublicSearch(
            repos = repos,
            query = trimmed,
            levelFilter = levelFilter.ifBlank { null },
            explainLang = explainLang,
            strings = s,
            staticCatalog = staticCatalog,
        )
    }

    val isBlankQuery = query.isBlank()
    val hotChips = remember(staticCatalog.hotChips, s) {
        staticCatalog.hotChips.ifEmpty {
            (0..3).map { idx -> SearchHotChipUi(s["learner.search.hot.$idx"], s["learner.search.hot.$idx"]) }
        }
    }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize()) {
            GlobalSearchMobileHeader(
                query = query,
                onQueryChange = { query = it },
                onClear = { query = "" },
                onCancel = nav::back,
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (isBlankQuery) {
                    item(key = "hot_chips") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LearnerSectionHead(title = str("learner.search.hot_label"))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                hotChips.forEach { chip ->
                                    LearnerFilterPill(
                                        text = chip.label,
                                        active = false,
                                        small = true,
                                        softActive = true,
                                        onClick = { query = chip.query },
                                    )
                                }
                            }
                        }
                    }
                    if (recentList.isNotEmpty()) {
                        item(key = "recent_chips") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                LearnerSectionHead(
                                    title = str("learner.search.recent_label"),
                                    actionLabel = str("learner.search.clear_recent"),
                                    onAction = { recentList = clearRecentSearches() },
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    recentList.forEach { item ->
                                        LearnerFilterPill(text = item, active = false, small = true, onClick = { query = item })
                                    }
                                }
                            }
                        }
                    }
                    item(key = "vocab_shortcut") {
                        LearnerMiniCard(onClick = { nav.go(Route.VocabBookRoute) }) {
                            EText(text = str("learner.vocab.title"), style = TextStyles.Body.copy(fontWeight = FontWeight.Bold), color = c.ink)
                            EText(text = str("learner.search.open_vocab_book"), style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold), color = c.brand)
                        }
                    }
                } else {
                    item(key = "filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "all" to "learner.search.tab_all",
                                    "dict" to "learner.search.tab_dict",
                                    "courses" to "learner.search.tab_courses",
                                    "exams" to "learner.search.tab_exams",
                                ).forEach { (k, labelKey) ->
                                    LearnerFilterPill(text = str(labelKey), active = tab == k, onClick = { tab = k })
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    "" to str("learner.search.level_all"),
                                    "level:l0" to "L0",
                                    "level:hsk30-1" to "HSK 1",
                                    "level:hsk30-2" to "HSK 2",
                                    "level:hsk30-3" to "HSK 3",
                                ).forEach { (lvlKey, label) ->
                                    LearnerFilterPill(
                                        text = label,
                                        active = levelFilter == lvlKey,
                                        small = true,
                                        softActive = true,
                                        onClick = { levelFilter = lvlKey },
                                    )
                                }
                            }
                        }
                    }

                    val showDict = (tab == "all" || tab == "dict") && liveResult.dict.isNotEmpty()
                    val showCourses = (tab == "all" || tab == "courses") && liveResult.courses.isNotEmpty()
                    val showExams = (tab == "all" || tab == "exams") && liveResult.exams.isNotEmpty()

                    if (!showDict && !showCourses && !showExams) {
                        item(key = "empty") {
                            LearnerSurfaceCard(gap = 10.dp) {
                                EText(text = s.format("learner.search.empty", query), style = TextStyles.Small, color = c.muted)
                                LearnerPillCta(
                                    text = str("learner.search.report_gap"),
                                    style = LearnerPillStyle.Soft,
                                    onClick = {
                                        val gapWord = query.trim()
                                        scope.launch {
                                            safeSearchLoad { repos.learningPaths?.reportSearchGap(gapWord, explainLang) }
                                            safeSearchLoad {
                                                repos.cms?.submitFeedback(
                                                    CmsFeedbackRequest(
                                                        category = "suggestion",
                                                        sourceKind = "search",
                                                        locale = explainLang,
                                                        message = "Search gap: $gapWord",
                                                    ),
                                                )
                                            }
                                            toastMsg = s["learner.search.report_sent"]
                                        }
                                    },
                                )
                            }
                        }
                    }

                    if (showDict) {
                        item(key = "dict_head") { LearnerSectionHead(title = str("learner.search.sec_dict")) }
                        items(liveResult.dict, key = { it.id }) { item ->
                            MiZiGeDictionaryCard(
                                entry = item,
                                starred = item.id in starredIds,
                                onPlayAudio = if (audio != null && item.audio != null) ({ audio.play(item.audio) }) else null,
                                onToggleStar = { onToggleStar(item.id, item.sourceCourseId) },
                                onOpenSourceCourse = item.sourceCourseId?.let { cid -> { nav.go(Route.CourseRoute(cid)) } },
                            )
                        }
                    }

                    if (showCourses) {
                        item(key = "courses_head") { LearnerSectionHead(title = str("learner.search.sec_courses")) }
                        item(key = "courses_grid") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                liveResult.courses.chunked(2).forEach { pair ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        pair.forEach { course ->
                                            FigmaCompactFeedCard(
                                                title = course.title[explainLang].ifBlank { course.title[s.lang] }.ifBlank { course.id },
                                                signalLabel = course.levelLabel ?: "HSK ${course.level.coerceAtLeast(1)}",
                                                footerMeta = str("learner.search.open_course"),
                                                coverUrl = course.coverUrl,
                                                coverArt = coverArtForCourse(course.id, course.level, course.track),
                                                onClick = { nav.go(Route.CourseRoute(course.id)) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        if (pair.size == 1) Box(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    if (showExams) {
                        item(key = "exams_head") { LearnerSectionHead(title = str("learner.search.sec_exams")) }
                        items(liveResult.exams, key = { "exam:${it.id}" }) { exam ->
                            LearnerMiniCard(onClick = {
                                if (exam.isOnline && signedIn) nav.go(Route.OnlineExamRoute(exam.id))
                                else nav.go(Route.ExamDetailRoute(exam.id))
                            }) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LearnerSoftTag(text = exam.levelLabel, tone = if (exam.isOnline) LearnerTagTone.Brand else LearnerTagTone.Gold)
                                    EText(
                                        text = exam.title[s.lang].ifBlank { exam.title[explainLang] }.ifBlank { exam.id },
                                        style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                                        color = c.ink,
                                    )
                                }
                                EText(text = str("learner.search.open_exam"), style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold), color = c.brand)
                            }
                        }
                    }
                }
            }
        }
        Toast(message = toastMsg.orEmpty(), visible = toastMsg != null, onDismiss = { toastMsg = null })
    }
}
