package com.echinese.feature.learn.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.learner.FigmaCompactFeedCard
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerMiniCard
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.learner.coverArtForCourse
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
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
 * Figma `M-Q1 / M-Q2` 三合一全局搜索与汉外词典田字格页面（[Route.GlobalSearchRoute]）：
 * 输入防抖实时调用 `GET /v1/learning/dictionary`（离线回退内置高频词）+ 匹配课程 + 云端公开考试/本地试卷。
 */
class GlobalSearchEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.GlobalSearchRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val skinTier: Int = 1

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.GlobalSearchRoute
        val settings by repos.settings.settings.collectAsState()
        val session by repos.account.session.collectAsState()
        val signedIn = session != null && session?.guest == false
        val scope = rememberCoroutineScope()
        val staticCatalog by produceState(GlobalSearchStaticCatalog(), repos, signedIn) {
            value = loadGlobalSearchStaticCatalog(repos, signedIn)
        }
        GlobalSearchScreen(
            initialQuery = r.query,
            repos = repos,
            staticCatalog = staticCatalog,
            starredIds = settings.starredVocabIds,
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
private fun GlobalSearchScreen(
    initialQuery: String,
    repos: Repositories,
    staticCatalog: GlobalSearchStaticCatalog,
    starredIds: Set<String>,
    audio: AudioPlayer?,
    onToggleStar: (String) -> Unit,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var tab by rememberSaveable { mutableStateOf("all") }
    var matchedDict by remember { mutableStateOf<List<DictCardUi>>(emptyList()) }

    LaunchedEffect(query, explainLang, staticCatalog.localWords) {
        if (query.isNotBlank()) delay(220)
        matchedDict = queryDictionaryEntries(
            repos = repos,
            query = query,
            explainLang = explainLang,
            strings = s,
            localWords = staticCatalog.localWords,
        )
    }

    val needle = query.trim().lowercase()
    val matchedCourses = remember(staticCatalog.courses, needle, explainLang, s.lang) {
        if (needle.isEmpty()) {
            staticCatalog.courses.take(4)
        } else {
            staticCatalog.courses.filter {
                it.title[explainLang].lowercase().contains(needle) ||
                    it.title[s.lang].lowercase().contains(needle) ||
                    "hsk ${it.level}".contains(needle) ||
                    it.track.lowercase().contains(needle)
            }
        }
    }
    val matchedExams = remember(staticCatalog.exams, needle, explainLang, s.lang) {
        if (needle.isEmpty()) {
            staticCatalog.exams.take(3)
        } else {
            staticCatalog.exams.filter {
                it.title[explainLang].lowercase().contains(needle) ||
                    it.title[s.lang].lowercase().contains(needle) ||
                    it.levelLabel.lowercase().contains(needle)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "top") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LearnerBackLink(text = str("nav.back"), onClick = nav::back)
                val barShape = RoundedCornerShape(LearnerRadiusMd)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(barShape)
                        .background(c.card, barShape)
                        .border(1.5.dp, c.brand.copy(alpha = 0.45f), barShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EIcon(EIcons.Search, c.brand, size = 18.dp)
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            EText(text = str("learner.search.placeholder"), style = TextStyles.Body, color = c.muted, maxLines = 1)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyles.Body.copy(color = c.ink),
                            cursorBrush = SolidColor(c.brand),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(Modifier.clickable(role = Role.Button) { query = "" }.padding(4.dp)) {
                            EIcon(EIcons.X, c.muted, size = 16.dp)
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (0..3).forEach { idx ->
                        val chipText = s["learner.search.hot.$idx"]
                        LearnerFilterPill(
                            text = chipText,
                            active = query == chipText,
                            small = true,
                            softActive = true,
                            onClick = { query = if (query == chipText) "" else chipText },
                        )
                    }
                }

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
                        LearnerFilterPill(
                            text = str(labelKey),
                            active = tab == k,
                            onClick = { tab = k },
                        )
                    }
                }
            }
        }

        val showDict = (tab == "all" || tab == "dict") && matchedDict.isNotEmpty()
        val showCourses = (tab == "all" || tab == "courses") && matchedCourses.isNotEmpty()
        val showExams = (tab == "all" || tab == "exams") && matchedExams.isNotEmpty()

        if (!showDict && !showCourses && !showExams) {
            item(key = "empty") {
                LearnerSurfaceCard {
                    EText(text = s.format("learner.search.empty", query), style = TextStyles.Small, color = c.muted)
                }
            }
        }

        if (showDict) {
            item(key = "dict_head") { LearnerSectionHead(title = str("learner.search.sec_dict")) }
            items(matchedDict, key = { it.id }) { item ->
                MiZiGeDictionaryCard(
                    entry = item,
                    starred = item.id in starredIds,
                    onPlayAudio = if (audio != null && item.audio != null) {
                        { audio.play(item.audio) }
                    } else {
                        null
                    },
                    onToggleStar = { onToggleStar(item.id) },
                )
            }
        }

        if (showCourses) {
            item(key = "courses_head") { LearnerSectionHead(title = str("learner.search.sec_courses")) }
            item(key = "courses_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    matchedCourses.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { course ->
                                FigmaCompactFeedCard(
                                    title = course.title[explainLang].ifBlank { course.title[s.lang] }.ifBlank { course.id },
                                    signalLabel = "HSK ${course.level.coerceAtLeast(1)}",
                                    footerMeta = str("learner.search.open_course"),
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
            items(matchedExams, key = { "exam:${it.id}" }) { exam ->
                LearnerMiniCard(onClick = { nav.go(Route.ExamDetailRoute(exam.id)) }) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LearnerSoftTag(
                            text = exam.levelLabel,
                            tone = if (exam.isOnline) LearnerTagTone.Brand else LearnerTagTone.Gold,
                        )
                        EText(
                            text = exam.title[s.lang].ifBlank { exam.title[explainLang] }.ifBlank { exam.id },
                            style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                            color = c.ink,
                        )
                    }
                    EText(
                        text = str("learner.search.open_exam"),
                        style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                        color = c.brand,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiZiGeDictionaryCard(
    entry: DictCardUi,
    starred: Boolean,
    onPlayAudio: (() -> Unit)?,
    onToggleStar: () -> Unit,
) {
    val c = LocalTokens.current.colors
    LearnerSurfaceCard(gap = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val gridShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier.size(64.dp).clip(gridShape).background(c.gridPaper, gridShape).border(1.5.dp, c.gridBorder, gridShape),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawLine(c.gridLine, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 1.dp.toPx())
                    drawLine(c.gridLine, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.dp.toPx())
                }
                EText(text = entry.singleChar, style = TextStyles.HanziM.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold), color = c.ink)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EText(text = entry.pinyin, style = TextStyles.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = c.brand)
                    if (onPlayAudio != null) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(c.brandSoft, CircleShape)
                                .clickable(role = Role.Button, onClick = onPlayAudio),
                            contentAlignment = Alignment.Center,
                        ) {
                            EIcon(EIcons.Speaker, c.brand, size = 14.dp, contentDescription = str("learner.search.play_audio"))
                        }
                    }
                }
                EText(text = entry.word, style = TextStyles.H2.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold), color = c.ink)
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
    }
}
