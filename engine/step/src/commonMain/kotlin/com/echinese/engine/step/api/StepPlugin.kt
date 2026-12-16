package com.echinese.engine.step.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.echinese.core.model.Keyed
import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** 步骤的播放模式（封闭集合）。同一个插件在四种模式下复用，差别只看 [StepHost.mode]。 */
enum class StepMode {
    /** 学习：即时反馈、XP、可跳过。 */
    Learn,
    /** 复习 / 错题 / 生词：和学习相同，但不发 XP 奖励。 */
    Review,
    /** 考试：不显示对错和动效，交卷后统一出分。 */
    Exam,
    /** 后台预览：不上报事件。 */
    Preview,
}

/** 步骤所处阶段：作答中 → 已检查（显示对错）；考试交卷后为只读。 */
enum class StepPhase { Answering, Checked, Locked }

/** 插件看到的状态。[response] 是插件自己上报过的作答；[result] 只在 Checked / Locked 时可能有值。 */
@Immutable
data class StepUiState<R>(
    val response: R? = null,
    val phase: StepPhase = StepPhase.Answering,
    val result: ScoreResult? = null,
)

/**
 * ★ 步骤插件：一种交互 = 一个插件。展示类（词卡）和作答类（单选）用同一个接口。
 *
 * 插件**只负责**自己的界面和作答状态；**不负责**判分、计时、进度、上报、「检查/继续」按钮、反馈浮层。
 * 新增题型 = 新建一个实现 + 在 shell 的 Plugins.kt 注册一行，引擎和页面都不改。
 *
 * @param P 插件自己的 payload 类型（由 [decode] 从 Step.payload 解析）
 * @param R 插件自己的作答类型（由 [encodeResponse] 转成判分规则认识的 JSON）
 */
interface StepPlugin<P : Any, R : Any> : Keyed {
    /** 能处理的最高 payload 版本；Step.version 更高时视为不支持，按降级链处理。 */
    val version: Int get() = 1

    /** 是否需要作答。false（词卡、讲解卡）时引擎直接显示「继续」。 */
    val answerable: Boolean

    val supportedModes: Set<StepMode> get() = StepMode.entries.toSet()

    /** 需要的宿主能力，如 "audio"、"record"。宿主不具备时按不支持处理。 */
    val capabilities: Set<String> get() = emptySet()

    /**
     * 点选即提交：学习 / 复习模式下作答一变成非空，引擎立即判分（不显示「检查」按钮）。
     * 只适合「选一个就是最终答案」的题型（单选、判断）；多选、排序、书写保持 false。考试模式忽略本开关。
     */
    val submitOnSelect: Boolean get() = false

    /**
     * 把判分结果里的标准答案（ScoreResult 的 detail.expected，与作答同构）转成给人看的文字，
     * 例如单选把选项 id「b」转成选项内容「米饭 mǐfàn」。返回 null 时引擎按通用规则显示。
     */
    fun answerText(payload: P, expected: JsonElement): String? = null

    /**
     * 检查前还差的作答项数（XLG-CC-6）：例如多选按 selectCount 还要选几项。
     * 返回 > 0 时引擎把「检查」按钮显示为「还要选 N 项」并禁用；null 或 0 表示可以检查。
     * 插件只报数量，文案和按钮状态由引擎负责。
     */
    fun pendingCheckCount(payload: P, response: R?): Int? = null

    /** 解析 payload；数据不合法时抛 [PayloadException]，由引擎降级。 */
    fun decode(payload: JsonObject): P

    fun encodeResponse(response: R): JsonObject

    /** 用于恢复草稿、考试回看。 */
    fun decodeResponse(json: JsonObject): R

    @Composable
    fun Content(payload: P, state: StepUiState<R>, host: StepHost)
}

class PayloadException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)
