package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.v2.PlayIds
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.Flow

/*
 * V-05：v2 播放 id → v1 课时（docs/sop/09-一课的详细设计.md）。
 *
 * 课时页（engine:lesson）只认 v1 的 [Lesson] 与 [CourseRepository]。M10 过渡期里
 * 页面仍用 v1 的 Route.LessonRoute 播放，但 lessonId 换成 [PlayIds]：
 * - v2:lesson:<lessonId>:<all|section>：整课 5 个环节，或只播一个环节；
 * - v2:today:<yyyy-MM-dd>：今日计划三段依次展开；
 * - v2:items:<key>|<id,id…>：一组题（复习 / 错题 / 分项练习 / 快速测试）。
 *
 * 桥接只负责「内容 → 步骤」：判分、计时、进度、完成页仍由课时页与 AttemptBridge 处理。
 * 不是 v2 播放 id 时原样交给 v1 仓库，v1 内容不受影响。
 */
class V2CourseBridge(
    private val delegate: CourseRepository,
    private val v2: RepositoriesV2,
    /** 播放桥接的时钟：与 v1 仓库的构造方式保持一致；内容展开本身不读时钟。 */
    private val clock: Clock = defaultStudyClock(),
) : CourseRepository {

    /** 被包裹的 v1 仓库：装配本机进度等仍需要原始实例（[delegate] 的别名）。 */
    val v1: CourseRepository get() = delegate

    override fun courses(subjectId: String): Flow<List<Course>> = delegate.courses(subjectId)

    override fun tree(courseId: String): Flow<NodeTree> = delegate.tree(courseId)

    override suspend fun lesson(lessonId: String): Lesson {
        val target = PlayIds.parse(lessonId) ?: return delegate.lesson(lessonId)
        val content = V2PlayContent(v2)
        return when (target) {
            is PlayIds.Target.Lesson -> content.lesson(lessonId, target)
            is PlayIds.Target.Today -> content.today(lessonId, target)
            is PlayIds.Target.Items -> content.items(lessonId, target)
        }
    }

    override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) =
        delegate.completeNode(courseId, nodeId, stars)
}
