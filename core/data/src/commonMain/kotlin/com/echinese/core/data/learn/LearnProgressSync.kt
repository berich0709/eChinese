package com.echinese.core.data.learn

import com.echinese.core.data.api.AuthError
import com.echinese.core.data.api.AuthException
import com.echinese.core.data.api.LearnProgressApi
import com.echinese.core.data.study.LessonProgressMerger
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.account.Session
import kotlinx.coroutines.CancellationException

/*
 * 课级进度合并（CT-3 第 ④ 条）：登录后（以及切换账号后）对选课表里的每门课读一次后端进度，
 * 把 completedAt 合并进本机课程进度。这样换手机登录后，课程表能显示哪些课已经学完。
 *
 * - 只补「已完成」，不覆盖本机更新的记录（合并规则见 LessonProgressMerger）；
 * - 单门课失败（离线 / 401）只跳过该课，下次登录或下次启动再补；
 * - 游客不请求。
 */
class LearnProgressSync(
    private val api: LearnProgressApi,
    private val courseIds: () -> List<String>,
    private val merger: LessonProgressMerger,
    private val session: () -> Session?,
) {
    suspend fun sync() {
        val current = session() ?: return
        if (current.guest) return
        // 同步过程中切换账号：不能把上一个账号的进度写进新 owner。
        val expectedOwner = LocalOwner.of(current)
        for (courseId in courseIds().distinct()) {
            if (LocalOwner.of(session()) != expectedOwner) return
            val progress = try {
                api.progress(courseId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: AuthException) {
                // 会话失效 / 网络不通：后面的课不用再问，保留本地进度，下次登录再补。
                if (failure.error == AuthError.Unauthenticated || failure.error == AuthError.Network) return
                null
            } catch (_: Exception) {
                null
            }
            if (progress == null) continue
            if (LocalOwner.of(session()) != expectedOwner) return
            try {
                merger.mergeCompleted(progress)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // 合并失败不影响其它课；本地进度不变。
            }
        }
    }
}
