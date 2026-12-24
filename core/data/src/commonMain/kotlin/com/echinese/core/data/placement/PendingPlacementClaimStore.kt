package com.echinese.core.data.placement

import com.echinese.core.data.ai.CloudAiError
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.net.ApiAuth
import com.echinese.core.model.EJson
import com.echinese.core.model.account.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/** 游客完成云端短摸底后暂存的 HMAC 认领凭据（用于登录后幂等合并至账号档案）。 */
@Serializable
data class PendingPlacementClaim(
    val clientAttemptId: String,
    val claimToken: String,
    val attemptId: String? = null,
    val savedAtMs: Long = 0L,
)

/** [PendingPlacementClaimStore.claimPendingIfAny] 的结果。 */
sealed interface CloudPlacementClaimOutcome {
    /** 本地没有待认领记录。 */
    data object None : CloudPlacementClaimOutcome

    /** 当前未登录或为游客，跳过认领并保留本地记录。 */
    data object Skipped : CloudPlacementClaimOutcome

    /** 认领成功（新建或幂等重放），已自动清除本地暂存记录。 */
    data class Claimed(val response: CloudPlacementClaimResponseDto) : CloudPlacementClaimOutcome

    /** 认领失败（网络 / 401 / 409 / 5xx），保留本地记录供下次登录后重试。 */
    data class Failed(val error: CloudAiError) : CloudPlacementClaimOutcome
}

/**
 * 游客云端短摸底 HMAC 认领令牌持久化存储（REQ-023）。
 *
 * - 有数据库时存入 SQLite `kv` 表（键 `placement/pending_claim`），跨进程重启不丢失；
 * - 无数据库（单测 / 预览）自动降级为内存保存；
 * - 游客登录后调用 [claimPendingIfAny] 幂等触发 `POST /v1/learning/placement/claim`：
 *   仅在服务端确认成功后自动清除，失败保留供下次重试。
 */
class PendingPlacementClaimStore(
    private val db: EchineseDb? = null,
    private val api: CloudPlacementApi = NoopCloudPlacementApi,
) {
    private var memoryValue: String? = null
    private var memoryScoreValue: String? = null
    private val _latestScore = MutableStateFlow(readStoredScore())
    val latestScore: StateFlow<CloudPlacementScoreResponseDto?> = _latestScore.asStateFlow()

    fun saveScoreSnapshot(score: CloudPlacementScoreResponseDto) {
        val encoded = EJson.encodeToString(CloudPlacementScoreResponseDto.serializer(), score)
        if (db != null) {
            db.kvQueries.put(KEY_LAST_SCORE, encoded)
        } else {
            memoryScoreValue = encoded
        }
        _latestScore.value = score
    }

    fun loadScoreSnapshot(): CloudPlacementScoreResponseDto? = _latestScore.value ?: readStoredScore()

    fun clearScoreSnapshot() {
        if (db != null) {
            db.kvQueries.remove(KEY_LAST_SCORE)
        } else {
            memoryScoreValue = null
        }
        _latestScore.value = null
    }

    private fun readStoredScore(): CloudPlacementScoreResponseDto? {
        val raw = if (db != null) db.kvQueries.get(KEY_LAST_SCORE).executeAsOneOrNull() else memoryScoreValue
        if (raw.isNullOrBlank()) return null
        return runCatching { EJson.decodeFromString(CloudPlacementScoreResponseDto.serializer(), raw) }.getOrNull()
    }

    fun save(
        clientAttemptId: String,
        claimToken: String,
        attemptId: String? = null,
        savedAtMs: Long = 0L,
    ) {
        val cleanClientId = clientAttemptId.trim()
        val cleanToken = claimToken.trim()
        if (cleanClientId.isEmpty() || cleanToken.isEmpty()) return
        save(
            PendingPlacementClaim(
                clientAttemptId = cleanClientId,
                claimToken = cleanToken,
                attemptId = attemptId?.trim()?.takeIf { it.isNotEmpty() },
                savedAtMs = savedAtMs,
            ),
        )
    }

    fun save(claim: PendingPlacementClaim) {
        val encoded = EJson.encodeToString(PendingPlacementClaim.serializer(), claim)
        if (db != null) {
            db.kvQueries.put(KEY, encoded)
        } else {
            memoryValue = encoded
        }
    }

    fun load(): PendingPlacementClaim? {
        val raw = if (db != null) db.kvQueries.get(KEY).executeAsOneOrNull() else memoryValue
        if (raw.isNullOrBlank()) return null
        return runCatching { EJson.decodeFromString(PendingPlacementClaim.serializer(), raw) }.getOrNull()
    }

    fun clear() {
        if (db != null) {
            db.kvQueries.remove(KEY)
        } else {
            memoryValue = null
        }
    }

    /** 游客登录后幂等认领暂存摸底成绩；成功后自动清除，失败保留下次重试。 */
    suspend fun claimPendingIfAny(session: Session?): CloudPlacementClaimOutcome =
        claimPendingIfAny(session, api)

    suspend fun claimPendingIfAny(
        session: Session?,
        placementApi: CloudPlacementApi,
    ): CloudPlacementClaimOutcome {
        val pending = load() ?: return CloudPlacementClaimOutcome.None
        if (session == null || ApiAuth.bearerToken(session) == null) {
            return CloudPlacementClaimOutcome.Skipped
        }
        val request = CloudPlacementClaimRequestDto(
            clientAttemptId = pending.clientAttemptId,
            guestClaimToken = pending.claimToken,
        )
        return when (val result = placementApi.claim(session, request)) {
            is CloudAiResult.Success -> {
                clear()
                CloudPlacementClaimOutcome.Claimed(result.value)
            }
            is CloudAiResult.Failure -> CloudPlacementClaimOutcome.Failed(result.error)
        }
    }

    internal companion object {
        const val KEY: String = "placement/pending_claim"
        const val KEY_LAST_SCORE: String = "placement/last_score"
    }
}
