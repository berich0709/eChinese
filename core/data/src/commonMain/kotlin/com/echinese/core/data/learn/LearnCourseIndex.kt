package com.echinese.core.data.learn

/*
 * 后端课程索引（CT-3 学习记录上报）。
 *
 * 课时播放器的事件里只有 lessonId，没有 courseId（engine:lesson 的 EventContext 默认不带）；
 * 上报时用这个索引把课时换回「课程 + 内容版本」。实现见 LearnCourseContent：索引在课程 / 课时
 * 转换时顺便建好，播放中的事件不需要再发起网络请求。
 */
interface LearnCourseIndex {
    /** [courseId] 是否选课表里的后端课程（`cr_` 开头，且出现在本地 / 远端选课表里）。 */
    fun isBackendCourse(courseId: String): Boolean

    /** 课时属于哪门后端课、用的哪套课程包（semver 原文）；不是后端课或还没加载到目录时返回 null。 */
    suspend fun lessonRef(lessonId: String): LearnLessonRef?

    /**
     * 课时开始（PF-2 ⑦）：清掉上一次的版本钉，重新按当前目录版本上报。
     * 实现见 LearnCourseContent；默认空实现，演示 / 测试实现不必关心。
     */
    suspend fun lessonOpened(lessonId: String) {}

    /** 课时结束：释放钉住的版本；下一次学习同一课时按最新内容上报。 */
    suspend fun lessonFinished(lessonId: String) {}

    /** 大纲缓存命中时同步登记该课所有 lessonId → courseId，避免冷启动直开课时回退全库扫描。 */
    suspend fun registerCourseLessons(courseId: String, lessonIds: Collection<String>) {}
}

/** 后端课时 → 课程 + 内容版本。 */
data class LearnLessonRef(
    val courseId: String,
    val lessonId: String,
    /** 课程包的 semver 原文（例如 0.1.0），上报时原样带给后端。 */
    val contentVersion: String,
)

/** 后端内容 id 的固定前缀（docs/sop/24；后端 contentId 规则）。 */
internal const val BACKEND_COURSE_PREFIX = "cr_"
internal const val BACKEND_LESSON_PREFIX = "ls_"
/** 后端内容 id v2 新增前缀（ADR 0023 / packages/edu/model/src/id.ts）：试卷 pp_ / 试卷部分 pt_。 */
internal const val BACKEND_PAPER_PREFIX = "pp_"
internal const val BACKEND_PAPER_PART_PREFIX = "pt_"
