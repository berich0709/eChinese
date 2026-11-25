package com.echinese.core.data.mock

import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.data.api.LearningEvents
import com.echinese.core.data.api.RedeemResult
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.model.EJson
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.commerce.Offer
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/**
 * 学习事件出口的内存实现：只把事件收进 [events]，供引擎单测断言。
 * 正式装配用 `AttemptRecorder`（事件 → 学习记录）；本类不实现任何仓库接口。
 */
class MockLearningRepository : LearningEvents {
    val events = mutableListOf<LearningEvent>()

    override suspend fun record(event: LearningEvent) {
        events += event
    }
}

class MockAccountRepository(private val clock: Clock, initial: Session? = null) : AccountRepository {
    override val session = MutableStateFlow(initial)
    /** 原型里的备考目标：HSK 4，考试日 2027-03-12。 */
    override val goal = MutableStateFlow<LearningGoal?>(LearningGoal(purpose = "exam", targetLevel = "HSK 4", examDateMs = 1_804_809_600_000))
    override suspend fun startGuest(): Session = Session("guest-${clock.nowMs()}", guest = true).also { session.value = it }
    override suspend fun signIn(session: Session) { this.session.value = session }
    override suspend fun signOut() { session.value = null }
    override suspend fun saveGoal(goal: LearningGoal) { this.goal.value = goal }
}

class MockSettingsRepository(initial: UserSettings = UserSettings(currentCourseId = "hsk2")) : SettingsRepository {
    override val settings = MutableStateFlow(initial)
    override suspend fun update(transform: (UserSettings) -> UserSettings) { settings.value = transform(settings.value) }
}

@Serializable
private data class ClassroomData(
    // classroom.json 里的班级、作业、考试、通知、加入码随班级模块删除（标签 class-module-v1），只读兑换码与报价
    val redeemCodes: Map<String, Entitlement>,
    val offers: List<Offer>,
)

private val classroom by lazy { EJson.decodeFromString(ClassroomData.serializer(), MockJson["classroom.json"]) }

class MockEntitlementRepository(initial: List<Entitlement> = emptyList()) : EntitlementRepository {
    override val entitlements = MutableStateFlow(initial)
    override suspend fun offers(ids: List<String>): List<Offer> = classroom.offers.filter { it.id in ids }
    override suspend fun redeem(code: String): RedeemResult {
        val e = classroom.redeemCodes[code.trim().uppercase()] ?: return RedeemResult.Failed("commerce.redeem_invalid")
        entitlements.value = entitlements.value + e
        return RedeemResult.Success(e)
    }
}

/**
 * Mock 配置：与 [AppConfig] 默认值一致 —— Tab 顺序是「学习 / AI 老师 / 考试 / 班级 / 我的」，
 * 练习不再作为 Tab（内容归位到学习、考试、我的）。测试可以传入自己的 AppConfig 覆盖。
 */
class MockConfigRepository(initial: AppConfig = AppConfig()) : ConfigRepository {
    override val config: StateFlow<AppConfig> = MutableStateFlow(initial)
}
