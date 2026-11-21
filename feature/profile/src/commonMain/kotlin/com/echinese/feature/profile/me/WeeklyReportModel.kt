package com.echinese.feature.profile.me

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.model.v2.WeeklyReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** 周报页的不可变状态；[report] 为 null 表示取不到（离线 / 没有目标），界面给一句说明。 */
internal data class WeeklyReportUiState(
    val loaded: Boolean = false,
    val report: WeeklyReport? = null,
    /** 账号昵称；服务端周报里的 displayName 为空时用它，仍为空则显示「游客」。 */
    val accountName: String = "",
)

/**
 * P25 周报：[week] 由路由传入（YYYY-Www），数据来自 StudyRepository.weeklyReport。
 * 名字优先用服务端周报里的 displayName，其次用账号昵称（与 P24 头部一致）。
 */
internal class WeeklyReportModel(
    private val repos: RepositoriesV2,
    private val account: AccountRepository,
    private val week: String,
) {
    val state: Flow<WeeklyReportUiState> = account.session.map { session ->
        WeeklyReportUiState(
            loaded = true,
            report = loadReport(week),
            accountName = session?.displayName.orEmpty(),
        )
    }.distinctUntilChanged()

    private suspend fun loadReport(week: String): WeeklyReport? = try {
        repos.study.weeklyReport(week)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
