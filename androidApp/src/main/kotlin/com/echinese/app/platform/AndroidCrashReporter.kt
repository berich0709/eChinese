package com.echinese.app.platform

import android.content.Context
import android.os.Process
import com.echinese.core.platform.api.CrashReporter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * 本地崩溃记录（P-12，不接 Firebase）。
 *
 * - 安装 `Thread.setDefaultUncaughtExceptionHandler`：未捕获异常先把「时间 + 版本 + 异常栈 +
 *   最近 [MAX_BREADCRUMBS] 条 breadcrumbs + 上下文」写到 `filesDir/crash/<时间>.txt`，再交给原 handler；
 * - 崩溃目录最多保留 [MAX_CRASH_FILES] 个报告，旧的按修改时间删除；
 * - 崩溃时额外写一个退出标记，下次启动由 [breadcrumb] 记录「上次异常退出」；
 * - [record] 用于已捕获异常的本地留档，不写退出标记。
 */
class AndroidCrashReporter(context: Context) : CrashReporter, Thread.UncaughtExceptionHandler {
    private val appContext = context.applicationContext
    private val crashDir = File(appContext.filesDir, CRASH_DIR)
    private val lock = Any()
    private val breadcrumbs = ArrayDeque<String>()

    @Volatile
    private var userId: String? = null

    private val previousHandler: Thread.UncaughtExceptionHandler? = Thread.getDefaultUncaughtExceptionHandler()

    init {
        runCatching { crashDir.mkdirs() }
        // Activity 重建时可能再次创建；已有实例挂过钩就不再重复包装，避免同一崩溃写两份。
        if (previousHandler !is AndroidCrashReporter) {
            consumePreviousExitMarker()
            Thread.setDefaultUncaughtExceptionHandler(this)
        }
    }

    override fun record(t: Throwable, context: Map<String, String>) {
        writeReport(t, context, uncaught = false)
    }

    override fun breadcrumb(message: String) {
        synchronized(lock) {
            breadcrumbs.addLast("${formatTime(System.currentTimeMillis())}  $message")
            while (breadcrumbs.size > MAX_BREADCRUMBS) breadcrumbs.removeFirst()
        }
    }

    override fun setUser(id: String?) {
        userId = id
    }

    /** 最近的崩溃报告文件（按修改时间倒序，最多 [MAX_CRASH_FILES] 个），供调试面板只读展示。 */
    fun recentCrashFiles(): List<CrashFile> =
        runCatching {
            crashDir.listFiles { file -> file.isFile && file.name.endsWith(CRASH_SUFFIX) }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
                .take(MAX_CRASH_FILES)
                .map { CrashFile(it.name) }
        }.getOrDefault(emptyList())

    /** 未捕获异常：先写本地报告，再交给安装前的 handler（通常是系统默认 handler）。 */
    override fun uncaughtException(thread: Thread, error: Throwable) {
        writeReport(error, mapOf("thread" to thread.name), uncaught = true)
        val previous = previousHandler
        if (previous != null) {
            previous.uncaughtException(thread, error)
        } else {
            Process.killProcess(Process.myPid())
            exitProcess(EXIT_CODE_CRASH)
        }
    }

    private fun writeReport(t: Throwable, context: Map<String, String>, uncaught: Boolean) {
        synchronized(lock) {
            if (!crashDir.isDirectory && !crashDir.mkdirs()) return
            runCatching {
                val now = System.currentTimeMillis()
                File(crashDir, "${formatFileTime(now)}$CRASH_SUFFIX")
                    .writeText(buildReport(t, context, now), Charsets.UTF_8)
                if (uncaught) File(crashDir, EXIT_MARKER).writeText(now.toString(), Charsets.UTF_8)
                trimReports()
            }
        }
    }

    private fun buildReport(t: Throwable, context: Map<String, String>, nowMs: Long): String = buildString {
        appendLine("time: ${formatDateTime(nowMs)}")
        appendLine("package: ${appContext.packageName}")
        appendLine("versionCode: ${readAppVersionCode(appContext)}")
        appendLine("user: ${userId ?: "-"}")
        appendLine("exception: ${t.javaClass.name}: ${t.message}")
        appendLine()
        appendLine("stack:")
        appendLine(t.stackTraceToString())
        appendLine("breadcrumbs (${breadcrumbs.size}, last $MAX_BREADCRUMBS):")
        breadcrumbs.forEach { appendLine("  $it") }
        if (context.isNotEmpty()) {
            appendLine()
            appendLine("context:")
            context.forEach { (key, value) -> appendLine("  $key=$value") }
        }
    }

    private fun trimReports() {
        val reports = crashDir.listFiles { file -> file.isFile && file.name.endsWith(CRASH_SUFFIX) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        reports.drop(MAX_CRASH_FILES).forEach { runCatching { it.delete() } }
    }

    /** 上次进程是异常退出时，在本次启动的 breadcrumbs 里记一条；标记只消费一次。 */
    private fun consumePreviousExitMarker() {
        val marker = File(crashDir, EXIT_MARKER)
        if (!marker.isFile) return
        marker.delete()
        breadcrumb("上次异常退出")
    }

    private fun formatFileTime(nowMs: Long): String =
        SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date(nowMs))

    private fun formatDateTime(nowMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(nowMs))

    private fun formatTime(nowMs: Long): String =
        SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(nowMs))

    /** 一个本地崩溃报告文件。 */
    data class CrashFile(val name: String)

    private companion object {
        const val CRASH_DIR = "crash"
        const val CRASH_SUFFIX = ".txt"
        const val EXIT_MARKER = ".last_exit"
        const val MAX_BREADCRUMBS = 30
        const val MAX_CRASH_FILES = 5
        const val EXIT_CODE_CRASH = 10
    }
}
