package com.echinese.core.data.progress

import app.cash.sqldelight.Query
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.LocalProgress
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * 本机进度的数据库版。
 *
 * - [hasProgress]：progress_overlay 里有 Done 节点、learning_event 里有记录，或设定过学习起点；
 *   overlay / 事件表 / kv 变化时通过 SQLDelight 的查询通知立即刷新。
 * - [clear]：清 progress_overlay、全部 learning_event、kv 里 resume/ 开头的课时断点和起点标记；
 *   设置（settings）和会话（session）保留。
 * - [startFrom]：按「单元顺序 + 单元内 order」排列学习节点，之前的写 Done(3)、它本身 Available、之后的锁定；
 *   并记下起点标记（选过起点就不再自动弹快速水平测试）。
 */
class DbLocalProgress(
    private val db: EchineseDb,
    private val courses: CourseRepository,
    private val clock: Clock = defaultProgressClock(),
) : LocalProgress {

    private val overlayQuery = db.progressOverlayQueries.all()
    private val eventQuery = db.learningEventQueries.count()
    private val startedQuery = db.kvQueries.get(STARTED_KEY)
    private val _hasProgress = MutableStateFlow(computeHasProgress())

    override val hasProgress: StateFlow<Boolean> = _hasProgress.asStateFlow()

    private val listener = object : Query.Listener {
        override fun queryResultsChanged() {
            _hasProgress.value = computeHasProgress()
        }
    }

    init {
        overlayQuery.addListener(listener)
        eventQuery.addListener(listener)
        startedQuery.addListener(listener)
    }

    override suspend fun clear() {
        db.transaction {
            ProgressOverlay.clear(db)
            db.learningEventQueries.deleteAll()
            db.kvQueries.remove(STARTED_KEY)
            db.kvQueries.all().executeAsList()
                .filter { it.key.startsWith(RESUME_PREFIX) }
                .forEach { db.kvQueries.remove(it.key) }
        }
        _hasProgress.value = computeHasProgress()
    }

    override suspend fun startFrom(courseId: String, nodeId: String) {
        val tree = courses.tree(courseId).first()
        val ordered = orderedLearningNodes(tree)
        val startIndex = ordered.indexOfFirst { it.id == nodeId }
        if (startIndex < 0) return

        val ts = clock.nowMs()
        db.transaction {
            ordered.forEachIndexed { index, node ->
                val state = when {
                    index < startIndex -> NodeState.Done(START_STARS)
                    index == startIndex -> NodeState.Available
                    else -> NodeState.Locked(LockReason.Prerequisite)
                }
                ProgressOverlay.put(db, node.id, state, SOURCE_OPTIMISTIC, ts)
            }
            db.kvQueries.put(STARTED_KEY, nodeId)
        }
        _hasProgress.value = computeHasProgress()
    }

    private fun computeHasProgress(): Boolean =
        ProgressOverlay.hasDone(db) || eventQuery.executeAsOne() > 0L || startedQuery.executeAsOneOrNull() != null

    /** 单元（group）按 order 深度优先展开，单元内学习节点按 order；没有分组的课程按根节点顺序。 */
    private fun orderedLearningNodes(tree: NodeTree): List<Node> {
        val ordered = mutableListOf<Node>()
        fun visit(parentId: String?) {
            tree.children(parentId).forEach { node ->
                if (node.type == GROUP_NODE_TYPE) visit(node.id) else ordered += node
            }
        }
        visit(null)
        return ordered
    }

    private companion object {
        const val RESUME_PREFIX = "resume/"
        const val STARTED_KEY = "progress/start"
        const val GROUP_NODE_TYPE = "group"
        const val START_STARS = 3
    }
}
