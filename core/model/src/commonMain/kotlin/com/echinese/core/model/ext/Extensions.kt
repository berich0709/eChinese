package com.echinese.core.model.ext

import com.echinese.core.model.Keyed
import com.echinese.core.model.account.Session
import com.echinese.core.model.commerce.Access
import com.echinese.core.model.commerce.ContentRef
import com.echinese.core.model.commerce.Offer
import com.echinese.core.model.exam.Group
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.Section
import com.echinese.core.model.route.Route

/*
 * 不带界面的扩展点。每个都是「接口 + 注册表」：新增一种计时方式、登录方式、支付方式、链接，
 * 只新增一个实现并在 shell 注册，不改已有代码。带界面的扩展点在 core:designsystem 的 slot 包。
 */

// ---------- 考试策略 ----------

/** 计时器状态：剩余秒数按分部记录（整卷计时时只有一个键 "paper"）。 */
data class TimerState(val remainingSec: Map<String, Int>, val activeKey: String, val paused: Boolean = false) {
    val remaining: Int get() = remainingSec[activeKey] ?: 0
}

sealed interface TimerOutcome {
    data class Running(val state: TimerState) : TimerOutcome
    /** 当前分部时间到：引擎自动交本分部并进入下一分部。 */
    data class SectionExpired(val state: TimerState, val sectionId: String) : TimerOutcome
    /** 整卷时间到：引擎自动交卷。 */
    data class PaperExpired(val state: TimerState) : TimerOutcome
}

/** 计时策略。[type]：paper_total / per_section / untimed …… */
interface TimingPolicy : Keyed {
    fun initial(paper: Paper): TimerState
    fun onSectionEnter(state: TimerState, section: Section): TimerState
    /** 每秒调用一次。 */
    fun tick(state: TimerState, elapsedSec: Int = 1): TimerOutcome
    /** 练习模式可以暂停，考试模式不行。 */
    fun pausable(practice: Boolean): Boolean = practice
}

/** 题目在试卷中的位置。 */
data class Position(val section: Int, val group: Int, val item: Int)

/** 翻页策略。[type]：free / forward_only / section_locked …… */
interface NavigationPolicy : Keyed {
    /** [submittedSections] 是已经交卷的分部下标。 */
    fun canGo(from: Position, to: Position, submittedSections: Set<Int>): Boolean
    /** 是否按分部交卷（交卷后锁定本分部、开放下一分部）。 */
    val sectionSubmit: Boolean get() = false
    /** 材料音频允许的播放次数；null 不限。默认取题组配置。 */
    fun audioPlays(group: Group): Int? = group.audioPlays
}

// ---------- 账号 ----------

/** 登录表单的种类，决定登录页用哪种输入。 */
enum class AuthKind { Otp, Password, External }

data class AuthInput(val fields: Map<String, String> = emptyMap())

sealed interface AuthStep {
    /** 已发送验证码等，等待用户继续输入。 */
    data class NeedInput(val hintKey: String, val fields: List<String>) : AuthStep
    data class Failed(val messageKey: String) : AuthStep
}

sealed interface AuthResult {
    data class Success(val session: Session) : AuthResult
    data class Failed(val messageKey: String) : AuthResult
    /** 机构账号首次登录需要改密码等。 */
    data class NeedsAction(val action: String) : AuthResult
}

/** 登录方式。[type]：phone_otp / email_otp / email_password / google / org_account / apple …… */
interface AuthProvider : Keyed {
    val kind: AuthKind
    /** 登录页按钮的文案键与图标名。 */
    val labelKey: String
    val icon: String
    /** 本设备 / 本配置下是否可用（如 Google 登录没配 client id、没有 Play 服务）；false 时登录页不显示。 */
    val enabled: Boolean get() = true
    suspend fun start(input: AuthInput): AuthStep
    suspend fun complete(input: AuthInput): AuthResult
}

// ---------- 权益与支付 ----------

/** 权益检查：先查本地缓存的权益和离线许可。客户端只认权益，不认付款方式。 */
interface EntitlementChecker {
    fun access(ref: ContentRef): Access
}

data class PaymentInput(val fields: Map<String, String> = emptyMap())

sealed interface PurchaseResult {
    data object Success : PurchaseResult
    data class Failed(val messageKey: String) : PurchaseResult
    data object Cancelled : PurchaseResult
}

/** 支付 / 开通方式。[type]：redeem_code / play_billing / app_store …… */
interface PaymentProvider : Keyed {
    fun supports(offer: Offer): Boolean
    suspend fun purchase(offer: Offer, input: PaymentInput): PurchaseResult
}

// ---------- 路由 ----------

/** 深度链接、扫码、推送共用：把一个地址解析成 Route；不认识返回 null。 */
fun interface RouteHandler {
    fun match(uri: String): Route?
}

/** 导航。板块之间只通过它跳转，不直接引用彼此的页面。 */
interface Navigator {
    fun go(route: Route)
    fun back()
    fun switchTab(tab: String)

    /**
     * 清空所有 Tab 的返回栈，切到 [tab]，再依次压入 [routes]（一次更新，只播一次过渡）。
     * 终态页（快速测试结果、引导结束）「回首页 / 从首页打开某页」用（缺陷 B-18）。
     * 默认实现拆成 switchTab + go，只为测试桩兼容；shell 的实现必须原子完成并清掉其他 Tab 的栈。
     */
    fun replaceAll(tab: String, routes: List<Route> = emptyList()) {
        switchTab(tab)
        routes.forEach(::go)
    }

    /**
     * 当前 Tab 出栈，直到栈顶满足 [predicate]（[inclusive] 为 true 时连它一起弹掉）；找不到时清到根页。
     * 默认实现只退一级；shell 的实现按栈查找。
     */
    fun popTo(inclusive: Boolean = false, predicate: (Route) -> Boolean) {
        back()
    }
}
