package com.echinese.shell

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.LearnProgressApi
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.learn.DbLearnEventQueue
import com.echinese.core.data.learn.LearnCourseIndex
import com.echinese.core.data.learn.LearnEventQueue
import com.echinese.core.data.learn.LearnEventReporter
import com.echinese.core.data.learn.LearnEventUploader
import com.echinese.core.data.learn.LearnProgressSync
import com.echinese.core.data.learn.MemoryLearnEventQueue
import com.echinese.core.data.net.createLearnProgressApi
import com.echinese.core.data.study.LessonProgressMerger
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * 后端学习记录接线（CT-3）：把队列、上传、课级进度同步组装在一起，AppGraph 只保留一行调用。
 *
 * - 配了服务器（apiConfig.enabled）且课程来源支持 LearnCourseIndex 时才启用；
 * - 游客 / 未登录：不建队列、不请求后端；本地学习记录照旧；
 * - [onSignedIn]：登录 / 切换账号后补课级进度并上传该账号队列；
 * - [onForeground]：App 回到前台时只上传（进度在登录时补）；
 * - 课时结束由 AttemptRecorder 调 LearnEventReporter.uploadAfterLesson。
 */
class LearnReporting(
    db: EchineseDb?,
    apiConfig: ApiConfig,
    content: ContentApi,
    private val localSlots: Map<String, String>,
    private val remoteSlots: () -> Map<String, String>,
    study: LessonProgressMerger,
    owner: () -> String,
    private val session: () -> Session?,
    clock: Clock,
    private val scope: CoroutineScope,
    /** 调试包上传结果日志（tag EchinesePerf，release 壳传 [NoopPerfLog]）。 */
    private val perf: PerfLog = NoopPerfLog,
    /** 单测可注入；默认按 [apiConfig] 创建（未配置后端时为 null）。 */
    progressApi: LearnProgressApi? = null,
) {
    private val queue: LearnEventQueue = db?.let { DbLearnEventQueue(it) } ?: MemoryLearnEventQueue()
    private val api = progressApi ?: if (apiConfig.enabled) createLearnProgressApi(apiConfig, session, perf) else null
    private val uploader = api?.let {
        LearnEventUploader(it, queue, owner, { session()?.guest == false }, perf)
    }

    /** 学习事件上报器；没有后端课程来源时为 null（演示内容 / 未配服务器）。 */
    val reporter: LearnEventReporter? = (content as? LearnCourseIndex)?.let { index ->
        LearnEventReporter(
            index = index,
            queue = queue,
            owner = owner,
            clock = clock,
            uploader = uploader,
            uploadScope = scope,
        )
    }

    private val progressSync = api?.let { LearnProgressSync(it, ::courseIds, study, session) }

    /** P0-1 ②：关闭上报 / 进度共用的 HTTP 客户端（AppGraph.close 调用）。 */
    fun close() {
        api?.close()
    }

    /** 登录 / 切换账号：课级进度 + 待发队列。 */
    fun onSignedIn() {
        if (session()?.guest != false) return
        progressSync?.let { sync -> scope.launch { sync.sync() } }
        uploader?.let { up -> scope.launch { up.upload() } }
    }

    /** App 回到前台：只补发队列。 */
    fun onForeground() {
        val up = uploader ?: return
        scope.launch { up.upload() }
    }

    /** 挂起等待当前待发学习事件排空（供进入微复习 / 错题本前同步冲刷）。 */
    suspend fun flushNow() {
        uploader?.upload()
    }

    private fun courseIds(): List<String> =
        (remoteSlots() + localSlots).values
            .map { it.trim() }
            .filter { it.startsWith("cr_") }
            .distinct()
}
