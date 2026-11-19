package com.echinese.core.data.progress

import app.cash.sqldelight.Query
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * 乐观进度的课程仓库：内容仍来自 [delegate]，显示时把 progress_overlay 里的状态叠加在上面（overlay 优先）。
 *
 * - [completeNode] 只写本地 overlay，不修改 delegate：完成节点先标 Done（星级只升不降），
 *   再按节点的 `unlockHints` 解锁后续节点；已 Done / 已 InProgress 的节点不回退。
 * - overlay 表变化通过 SQLDelight 的查询通知触发 [tree] 重新发射，页面订阅无需重建。
 * - [applyServerStates] 是服务端纠正入口：用 source = server 覆盖同一节点的乐观记录
 *   （目前没有调用方，等联网同步接入）。
 */
class OverlayCourseRepository(
    private val db: EchineseDb,
    private val delegate: CourseRepository,
    private val clock: Clock = defaultProgressClock(),
) : CourseRepository {

    private val overlayQuery = db.progressOverlayQueries.all()
    private val revision = MutableStateFlow(0L)
    private val listener = object : Query.Listener {
        override fun queryResultsChanged() {
            revision.value += 1L
        }
    }

    init {
        overlayQuery.addListener(listener)
    }

    override fun courses(subjectId: String): Flow<List<Course>> = delegate.courses(subjectId)

    override fun tree(courseId: String): Flow<NodeTree> =
        combine(delegate.tree(courseId), revision) { tree, _ -> tree.withOverlay() }

    override suspend fun lesson(lessonId: String): Lesson = delegate.lesson(lessonId)

    override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) {
        val current = tree(courseId).first()
        val starsBefore = (current.states[nodeId] as? NodeState.Done)?.stars ?: 0
        val unlockHints = current.nodes.firstOrNull { it.id == nodeId }?.unlockHints.orEmpty()
        val ts = clock.nowMs()
        db.transaction {
            ProgressOverlay.put(
                db = db,
                nodeId = nodeId,
                state = NodeState.Done(maxOf(starsBefore, stars)),
                source = SOURCE_OPTIMISTIC,
                ts = ts,
            )
            unlockHints.forEach { hint ->
                val state = current.states[hint]
                // 只保护已经完成 / 正在学的节点；锁定的、未知的、尚未下发的都先解锁。
                if (state !is NodeState.Done && state !is NodeState.InProgress) {
                    ProgressOverlay.put(db, hint, NodeState.Available, SOURCE_OPTIMISTIC, ts)
                }
            }
        }
    }

    /**
     * 服务端返回节点状态后调用：同一节点写 source = server，直接覆盖本地乐观记录。
     * progress_overlay 没有 courseId 列（nodeId 全课程唯一），[courseId] 预留给调用方对应课程。
     */
    @Suppress("UNUSED_PARAMETER")
    fun applyServerStates(courseId: String, states: Map<String, NodeState>) {
        if (states.isEmpty()) return
        val ts = clock.nowMs()
        db.transaction {
            states.forEach { (nodeId, state) ->
                ProgressOverlay.put(db, nodeId, state, SOURCE_SERVER, ts)
            }
        }
    }

    private fun NodeTree.withOverlay(): NodeTree {
        val overlay = ProgressOverlay.states(db)
        if (overlay.isEmpty()) return this
        val known = nodes.mapTo(HashSet()) { it.id }
        val applied = overlay.filterKeys { it in known }
        return if (applied.isEmpty()) this else copy(states = states + applied)
    }
}
