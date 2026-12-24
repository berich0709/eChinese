package com.echinese.feature.account.webonboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.data.settings.OnboardingStore
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Web `#/onboarding` 两步四场景学习引导页（[Route.OnboardingRoute]）：
 * - Step 1：偏好讲解语言胶囊 + 四大场景卡片（课本伴学 / 职场生活 / 自主系统学 / HSK 备考）；
 * - Step 2A：搜索并置顶正在用的课本；
 * - Step 2B：四档行为化中文基础自评 + 一键进入 3 分钟双维摸底。
 */
class OnboardingFlowEntry(
    private val repos: Repositories,
    private val onboarding: OnboardingStore? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.OnboardingRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Onboarding
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val settings by repos.settings.settings.collectAsState()
        val session by repos.account.session.collectAsState()
        val signedIn = session != null && session?.guest == false
        val scope = rememberCoroutineScope()

        var step by remember { mutableStateOf(1) }
        var selectedGoal by remember(settings.primaryGoal) {
            mutableStateOf(settings.primaryGoal.ifBlank { "textbook" })
        }
        var selectedExplainLang by remember(settings.explainLang) {
            mutableStateOf(settings.explainLang.ifBlank { settings.uiLang })
        }
        var textbookQuery by remember { mutableStateOf("") }

        val courses by produceState(initialValue = emptyList<CourseSummary>(), key1 = repos) {
            val slotList = try {
                repos.courses.courses()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            val discovered = try {
                repos.catalog?.catalogCourses().orEmpty().map { dc ->
                    CourseSummary(
                        id = dc.courseId,
                        level = dc.level.coerceAtLeast(1),
                        title = dc.title,
                        version = dc.version,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            value = (discovered + slotList).distinctBy { it.id }
        }

        InterceptBack {
            if (step == 2) {
                step = 1
            } else {
                nav.back()
            }
        }

        val finishAndNavigate: (String, String?, String?, Boolean) -> Unit = { goal, pinnedId, selfLevel, goPlacement ->
            scope.launch {
                repos.settings.update { cur ->
                    cur.copy(
                        primaryGoal = goal,
                        pinnedCourseId = pinnedId ?: cur.pinnedCourseId,
                        currentCourseId = pinnedId ?: cur.currentCourseId,
                        selfAssessedLevel = selfLevel ?: cur.selfAssessedLevel,
                        explainFollowUi = false,
                        explainLang = selectedExplainLang,
                        onboardingCompleted = true,
                    )
                }
                val hskLevel = when (selfLevel) {
                    "intermediate" -> 3
                    "beginner" -> 2
                    else -> 1
                }
                val purpose = when (goal) {
                    "workplace" -> Purpose.WORK
                    "exam" -> Purpose.EXAM
                    else -> Purpose.DAILY
                }
                val existingGoal = repos.study.goal().value
                val nextGoal = (existingGoal ?: Goal(level = hskLevel, dailyMinutes = 15))
                    .copy(level = existingGoal?.level ?: hskLevel, purposes = listOf(purpose))
                runCatching { repos.study.setGoal(nextGoal) }
                if (signedIn) {
                    runCatching {
                        repos.cloudLearning?.updatePreferences(
                            UpdateCloudPreferencesRequestDto(
                                primaryGoal = goal,
                                pinnedCourseId = pinnedId,
                                selfAssessedLevel = selfLevel,
                                explanationLocale = selectedExplainLang,
                                onboardingCompleted = true,
                            ),
                        )
                    }
                }
                runCatching { onboarding?.complete() }

                if (goPlacement) {
                    nav.replaceAll("learn", listOf(Route.QuickCheckRoute()))
                } else {
                    nav.replaceAll("learn", emptyList())
                }
            }
        }

        val skipToHome: () -> Unit = {
            scope.launch {
                runCatching { onboarding?.complete() }
                nav.replaceAll("learn", emptyList())
            }
        }

        if (step == 1) {
            OnboardingStep1View(
                selectedGoal = selectedGoal,
                selectedExplainLang = selectedExplainLang,
                signedIn = signedIn,
                onSelectExplainLang = { lang -> selectedExplainLang = lang },
                onSelectGoalOnly = { goal -> selectedGoal = goal },
                onChooseGoal = { goal ->
                    selectedGoal = goal
                    step = 2
                },
                onOpenLogin = { nav.go(Route.LoginRoute("register_first")) },
                onSkip = skipToHome,
            )
        } else {
            OnboardingStep2View(
                selectedGoal = selectedGoal,
                explainLang = selectedExplainLang,
                courses = courses,
                textbookQuery = textbookQuery,
                onQueryChange = { textbookQuery = it },
                onBackStep = { step = 1 },
                onSwitchToSelf = { selectedGoal = "self" },
                onPickTextbook = { courseId ->
                    finishAndNavigate("textbook", courseId, null, false)
                },
                onPickLevel = { level, goPlacement ->
                    finishAndNavigate(selectedGoal, null, level, goPlacement)
                },
                onSkip = skipToHome,
            )
        }
    }
}
