package com.echinese.shell

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Step
import com.echinese.core.platform.fake.fakePlatform
import com.echinese.engine.lesson.LessonHost
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.ui.LessonScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * P2：课时走完最后一步时，onFinished 必须在组合生效之后（LaunchedEffect）调用，
 * 不能在组合期直接调用。旧实现会在 LessonScreen 组合过程中同步回调。
 */
@OptIn(ExperimentalTestApi::class)
class LessonScreenFinishTest {

    @Test
    fun `P2 课时完成回调不在组合期直接调用`() =
        withGraph(AppGraph(fakePlatform())) { graph ->
            runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
                val lesson = Lesson("ls-finished", steps = listOf(Step(id = "st-1", type = "not_registered_type")))
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
                val session = LessonSession(
                    lesson,
                    graph.catalog,
                    graph.scoring,
                    graph.repos.events,
                    graph.platform.clock,
                    scope,
                )
                session.next()
                assertTrue(session.state.value.finished, "测试夹具：会话已经走到结束态")
                val host = LessonHost(
                    session,
                    graph.catalog,
                    graph.repos.lookup,
                    "id",
                    MotionLevel.Off,
                    graph.platform.audio,
                    graph.platform.recorder,
                    "off",
                )

                var calls = 0
                var composedSibling = false
                var composedWhenCallback: Boolean? = null
                setContent {
                    PhoneFrame {
                        ETheme(strings = Strings("id", Plugins.strings), motion = MotionLevel.Off) {
                            LessonScreen(
                                session,
                                graph.catalog,
                                host,
                                onClose = {},
                                onFinished = {
                                    calls += 1
                                    composedWhenCallback = composedSibling
                                },
                            )
                            // 同一帧里排在 LessonScreen 后面的组合：组合期直接回调时这里还没执行。
                            composedSibling = true
                        }
                    }
                }
                waitForIdle()

                assertEquals(1, calls, "完成回调只调用一次")
                assertEquals(true, composedWhenCallback, "完成回调必须在组合完成之后调用")
                scope.cancel()
            }
        }
}
