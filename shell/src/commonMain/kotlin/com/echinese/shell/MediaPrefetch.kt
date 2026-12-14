package com.echinese.shell

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.LearningEvents
import com.echinese.core.data.api.PlayRepository
import com.echinese.core.data.learn.LearnCourseContent
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.play.Lesson
import com.echinese.core.platform.api.MediaAsset
import com.echinese.core.platform.api.MediaCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * 后端课时的媒体预取接线（docs/sop/24 第 3.5 节，CT-4）。
 *
 * - 打开一节后端课时：预取本课 + 下一课的图片 / 音频（不等下载，播放先开始）；
 * - 完成一节课且「自动下载下一单元」打开：预取下一单元，只在 Wi-Fi 下下载；
 * - 图片交给 Coil 进磁盘缓存，音频 / 视频落本机文件（MediaCache.prefetchAssets）；
 * - 只在播放层 / 事件层做旁路：插件、判分、课时页面不改；平台没实现 MediaCache 时是空操作。
 * 取地址拆成 [LessonMediaSource]，shell 单测用假实现，不联网。
 */

/** 预取需要的媒体：本课 + 下一课、下一单元。实现见 [LearnLessonMediaSource]。 */
interface LessonMediaSource {
    /** 打开 [lessonId] 时要预取的媒体（本课 + 下一课，按 url 去重）。 */
    suspend fun lessonMedia(lessonId: String): List<MediaAsset>

    /** 完成 [lessonId] 后要预取的下一单元媒体（没有下一单元时为空）。 */
    suspend fun nextUnitMedia(lessonId: String): List<MediaAsset>
}

/** 从后端课程内容取地址：本课 / 下一课按课程大纲的顺序，下一单元按单元顺序。 */
internal class LearnLessonMediaSource(
    private val content: LearnCourseContent,
    private val courses: CourseRepository,
) : LessonMediaSource {

    override suspend fun lessonMedia(lessonId: String): List<MediaAsset> {
        val current = content.mediaUrls(lessonId)
        val courseId = content.lessonRef(lessonId)?.courseId ?: return current
        val lessons = orderedLessons(courses.outline(courseId))
        val index = lessons.indexOfFirst { it.id == lessonId }
        val next = lessons.getOrNull(index + 1) ?: return current
        return (current + content.mediaUrls(next.id)).distinctBy { it.url }
    }

    override suspend fun nextUnitMedia(lessonId: String): List<MediaAsset> {
        val courseId = content.lessonRef(lessonId)?.courseId ?: return emptyList()
        val units = courses.outline(courseId).units.sortedBy { it.order }
        val index = units.indexOfFirst { unit -> unit.lessons.any { it.id == lessonId } }
        val next = units.getOrNull(index + 1) ?: return emptyList()
        return content.unitMediaUrls(courseId, next.id).distinctBy { it.url }
    }
}

/**
 * 预取调度：同一节课的「打开」和同一节课的「完成」各只触发一次，重复进入 / 重复完成不重复下载。
 * 下载失败由 [MediaCache.prefetchAssets] 自己跳过；取地址失败时撤掉去重标记，下次还能重试。
 */
class MediaPrefetch(
    private val source: LessonMediaSource,
    private val media: MediaCache,
    private val scope: CoroutineScope,
    private val autoDownloadNextUnit: () -> Boolean,
    /** 设置页「视频只在 Wi-Fi 下载」（UserSettings.wifiOnlyDownload）：打开课时也按它限制网络。 */
    private val wifiOnlyDownload: () -> Boolean = { false },
) {
    private val triggered = mutableSetOf<String>()
    private val lock = Mutex()

    fun onLessonOpened(lessonId: String) {
        launchOnce("lesson:$lessonId") {
            prefetch(source.lessonMedia(lessonId).distinctBy { it.url }, wifiOnly = wifiOnlyDownload(), includeVideo = false)
        }
    }

    fun onLessonCompleted(lessonId: String) {
        if (!autoDownloadNextUnit()) return
        launchOnce("unit:$lessonId") {
            // 自动下载只在 Wi-Fi 下进行（docs/sop/24 第 3.5 节 / 设置页「自动下载下一单元」）。
            prefetch(source.nextUnitMedia(lessonId).distinctBy { it.url }, wifiOnly = true, includeVideo = true)
        }
    }

    /**
     * 视频整段体积大，只有 [includeVideo]（完成课时后的下一单元）才预取；
     * 打开课时只预取图片 / 音频——当前视频的开头几秒由 VideoPlayer 经 engine.preload 预热。
     * [wifiOnly] 来自设置「视频只在 Wi-Fi 下载」：打开课时也按它限制网络，但不因此改预取的媒体种类。
     */
    private suspend fun prefetch(assets: List<MediaAsset>, wifiOnly: Boolean, includeVideo: Boolean): Int {
        if (assets.isEmpty()) return 0
        val targets = if (includeVideo) assets else assets.filterNot { it.kind == MediaAsset.Kind.VIDEO }
        return media.prefetchAssets(targets, wifiOnly)
    }

    private fun launchOnce(key: String, block: suspend () -> Unit) {
        scope.launch {
            if (!lock.withLock { triggered.add(key) }) return@launch
            try {
                block()
            } catch (e: CancellationException) {
                lock.withLock { triggered.remove(key) }
                throw e
            } catch (_: Exception) {
                // 取地址失败（断网且没有缓存）不打扰学习，下次进入课时再试。
                lock.withLock { triggered.remove(key) }
            }
        }
    }
}

/** 播放 / 学习事件的旁路对：没有配后端课程时就是传入的原对象。 */
class MediaPrefetchWiring(val play: PlayRepository, val events: LearningEvents)

/**
 * AppGraph 的预取接线（CT-4）：配了后端课程时把播放 / 学习事件各包一层旁路；
 * 没配服务器 / 没有后端选课表时原样返回，演示课不多一次取地址。
 */
internal fun wireMediaPrefetch(
    content: LearnCourseContent?,
    courses: CourseRepository,
    media: MediaCache,
    scope: CoroutineScope,
    autoDownloadNextUnit: () -> Boolean,
    play: PlayRepository,
    events: LearningEvents,
    wifiOnlyDownload: () -> Boolean = { false },
): MediaPrefetchWiring {
    val prefetch = content?.let {
        MediaPrefetch(LearnLessonMediaSource(it, courses), media, scope, autoDownloadNextUnit, wifiOnlyDownload)
    } ?: return MediaPrefetchWiring(play, events)
    return MediaPrefetchWiring(
        PrefetchingPlayRepository(play, prefetch, content),
        PrefetchingLearningEvents(events, prefetch),
    )
}

/** 课时播放的旁路：拿到可播放的课时后触发预取 / 钉住上报版本，不改变播放结果与异常。 */
internal class PrefetchingPlayRepository(
    private val delegate: PlayRepository,
    private val prefetch: MediaPrefetch,
    /** PF-2 ⑦：课时开始时钉住当前课程版本；没有后端课程时为 null。 */
    private val content: LearnCourseContent?,
) : PlayRepository {

    override suspend fun lesson(playId: String): Lesson? {
        val lesson = delegate.lesson(playId)
        if (lesson != null) {
            (PlayIds.parse(playId) as? PlayIds.Target.Lesson)?.let { target ->
                try {
                    content?.lessonOpened(target.lessonId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // 钉版本失败不影响播放：上报会退回当前目录版本。
                }
                prefetch.onLessonOpened(target.lessonId)
            }
        }
        return lesson
    }

    override suspend fun paper(paperId: String) = delegate.paper(paperId)
}

/** 学习事件的旁路：完成课时后触发下一单元预取，本机记录 / 上报仍由 delegate 处理。 */
internal class PrefetchingLearningEvents(
    private val delegate: LearningEvents,
    private val prefetch: MediaPrefetch,
) : LearningEvents {

    override suspend fun record(event: LearningEvent) {
        delegate.record(event)
        if (event.kind != EVENT_COMPLETE) return
        val target = PlayIds.parse(event.context.id) as? PlayIds.Target.Lesson ?: return
        prefetch.onLessonCompleted(target.lessonId)
    }

    private companion object {
        /** engine:lesson 完成课时的学习事件 kind（core:data AttemptRecorder 同值）。 */
        const val EVENT_COMPLETE = "complete"
    }
}

private fun orderedLessons(outline: CourseOutline): List<LessonOutline> =
    outline.units.sortedBy { it.order }.flatMap { unit -> unit.lessons.sortedBy { it.order } }
