package com.echinese.engine.lesson

import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Step
import com.echinese.core.platform.fake.FakeClock
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** P2 ④：课时完成写入启动后立刻取消作用域，complete 事件仍要写入。 */
class LessonCompleteRecordTest {

    @Test
    fun `P2 启动完成写入后立刻取消作用域记录仍写入`() = runTest {
        val learning = RecordingEvents()
        val scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        val session = LessonSession(
            Lesson("ls-complete", steps = listOf(Step(id = "st-1", type = "not_registered_type"))),
            StepCatalog(emptyList(), emptyList(), emptyList()),
            ScoringEngine(builtInRules()),
            learning,
            FakeClock(),
            scope,
        )

        session.next()
        assertTrue(session.state.value.finished, "测试夹具：会话已经走到结束态")
        // 写入刚启动（已排队）就取消作用域：ATOMIC 启动 + NonCancellable 保证记录仍写完。
        scope.cancel()
        advanceUntilIdle()

        assertEquals(listOf("complete"), learning.events.map { it.kind })
    }
}
