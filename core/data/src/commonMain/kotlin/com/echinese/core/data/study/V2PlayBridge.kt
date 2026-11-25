package com.echinese.core.data.study

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.v2.PlayIds
import kotlinx.coroutines.flow.Flow

/*
 * 旧容器兼容层（重构 W-05）：v1 CourseRepository 的外观，播放 id 的展开交给 [LessonAssembler]。
 *
 * 旧容器只留给 W-08 删除；新代码直接使用 ContentPlayRepository。不是播放 id 时原样交给 v1 仓库，
 * 旧课时内容不受影响。
 */
class V2CourseBridge(
    private val delegate: CourseRepository,
    v2: RepositoriesV2,
) : CourseRepository {

    private val assembler = LessonAssembler(v2.courses, v2.syllabus, v2.study)

    /** 被包裹的 v1 仓库：装配本机进度等仍需要原始实例（[delegate] 的别名）。 */
    val v1: CourseRepository get() = delegate

    override fun courses(subjectId: String): Flow<List<Course>> = delegate.courses(subjectId)

    override fun tree(courseId: String): Flow<NodeTree> = delegate.tree(courseId)

    override suspend fun lesson(lessonId: String): Lesson {
        val target = PlayIds.parse(lessonId) ?: return delegate.lesson(lessonId)
        return assembler.assemble(lessonId, target)
    }

    override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) =
        delegate.completeNode(courseId, nodeId, stars)
}
