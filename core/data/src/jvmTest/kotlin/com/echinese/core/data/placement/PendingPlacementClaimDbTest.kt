package com.echinese.core.data.placement

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudAiError
import com.echinese.core.data.ai.CloudAiErrorKind
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import com.echinese.core.model.account.Session
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** REQ-023：PendingPlacementClaimStore 基于真实 SQLite kv 表的持久化与认领清除测试。 */
class PendingPlacementClaimDbTest {

    @Test
    fun kv持久化跨实例恢复并在认领成功后清除() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(driver)
        val db = createDatabase(driver)

        val store = PendingPlacementClaimStore(db)
        store.save(
            clientAttemptId = "cli-att-1001",
            claimToken = "hmac_01234567890123456789012345678901",
            attemptId = "pla_000000000009",
            savedAtMs = 42_000L,
        )

        // 模拟进程重启新建实例：应从 SQLite kv 完整恢复
        val reloaded = PendingPlacementClaimStore(db).load()
        assertNotNull(reloaded)
        assertEquals("cli-att-1001", reloaded.clientAttemptId)
        assertEquals("hmac_01234567890123456789012345678901", reloaded.claimToken)
        assertEquals("pla_000000000009", reloaded.attemptId)

        val fakeApi = object : CloudPlacementApi {
            override suspend fun activePackage(subject: String, session: Session?) = error("unused")
            override fun mediaUrl(configId: String, assetId: String) = ""
            override suspend fun fetchMedia(configId: String, assetId: String, rangeHeader: String?) = error("unused")
            override suspend fun route(request: CloudPlacementRouteRequestDto, session: Session?) = error("unused")
            override suspend fun score(request: CloudPlacementScoreRequestDto, session: Session?) = error("unused")
            override suspend fun claim(
                session: Session?,
                request: CloudPlacementClaimRequestDto,
            ): CloudAiResult<CloudPlacementClaimResponseDto> = CloudAiResult.Success(
                CloudPlacementClaimResponseDto(
                    attemptId = "pla_000000000009",
                    claimed = true,
                    attempt = CloudPlacementAttemptSummaryDto(id = "pla_000000000009"),
                ),
            )

            override suspend fun attempts(session: Session?, subject: String?, cursor: String?, limit: Int) = error("unused")
            override suspend fun attemptDetail(session: Session?, attemptId: String, locale: String?) = error("unused")
            override suspend fun diagnose(
                session: Session?,
                attemptId: String,
                locale: String,
                retryFailed: Boolean,
            ): CloudAiResult<CloudAiDiagnosticReportDto> = CloudAiResult.Failure(CloudAiError(CloudAiErrorKind.NotFound, 404))
        }

        val outcome = PendingPlacementClaimStore(db, fakeApi).claimPendingIfAny(
            Session(userId = "u-1", accessToken = "tok.sig"),
        )
        assertIs<CloudPlacementClaimOutcome.Claimed>(outcome)
        assertNull(db.kvQueries.get(PendingPlacementClaimStore.KEY).executeAsOneOrNull())
        assertNull(PendingPlacementClaimStore(db).load())
    }
}
