package com.echinese.feature.account.onboard

import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose

/*
 * 首次使用问卷（学习目的）的纯状态与规则：最多 3 项、第一项为主、三步之内只有两步。
 * 不依赖 Compose 和仓库：GoalPlanEntry 只把这里的规则接到界面上，单测直接调用。
 */

/** 问卷里最多同时选中的目的数（协议 Goal.purposes 的上限）。 */
internal const val MAX_PURPOSES = 3

/**
 * 引导的四个步骤：先问目的，再问「完全零基础吗」，然后设等级 / 日期 / 每日分钟，最后做定级测试。
 * 老用户补目的 / 改目标从 Purpose 或 Goal 进入，不会经过 Zero。
 */
internal enum class OnboardStep { Purpose, Zero, Goal, Placement }

/**
 * 问卷的不可变状态。[selected] 的顺序就是目的优先级：第一项是主目的；
 * [limitHit] 表示刚刚尝试选第 4 项，界面据此提示上限。
 */
internal data class PurposeUiState(
    val selected: List<String> = emptyList(),
    val limitHit: Boolean = false,
) {
    /** 没有选任何目的时「继续」不可点。 */
    val canContinue: Boolean get() = selected.isNotEmpty()

    /** 已选满 [MAX_PURPOSES] 项。 */
    val atLimit: Boolean get() = selected.size >= MAX_PURPOSES

    /** 目的在问卷里的顺序（1 起）；没选时为 0。 */
    fun orderOf(purpose: String): Int = selected.indexOf(purpose) + 1

    /** 主目的是考级才问 HSK 级别和考试日期；职场 / 日常生活只问每天分钟。 */
    val needsHskGoal: Boolean get() = Purpose.needsHskGoal(selected)
}

/** 已有目标 → 问卷草稿：只保留客户端认识的目的，顺序（主目的）不变。 */
internal fun purposeUiState(goal: Goal?): PurposeUiState = PurposeUiState(
    selected = goal?.purposes.orEmpty().filter { it in Purpose.ALL }.distinct().take(MAX_PURPOSES),
)

/**
 * 点一张卡片：已选则取消；没选且还有位置就追加（追加到末尾，不改变已有顺序）；
 * 已选满 3 项时忽略这次点击并把 [PurposeUiState.limitHit] 打开，界面提示上限。
 */
internal fun PurposeUiState.toggle(purpose: String): PurposeUiState {
    if (purpose.isBlank()) return this
    return when {
        purpose in selected -> copy(selected = selected - purpose, limitHit = false)
        atLimit -> copy(limitHit = true)
        else -> copy(selected = selected + purpose, limitHit = false)
    }
}

/**
 * 进入 [OnboardStep] 的第一步：目标里已经有目的（包括服务端新增、客户端不认识的值）时直接进目标页，
 * 老用户不会被强制补问卷；没有目的时先问。
 */
internal fun initialOnboardStep(goal: Goal?): OnboardStep =
    if (goal?.purposes.orEmpty().isNotEmpty()) OnboardStep.Goal else OnboardStep.Purpose

/**
 * 选完目的之后的一步：还没有目的的老用户（首次使用）先问零基础，已有目的的补问卷 / 改目标直接进目标页。
 * 以进入页面时的目标为准（不是保存目的后的目标），避免新用户跳过零基础问题。
 */
internal fun stepAfterPurpose(goal: Goal?): OnboardStep =
    if (goal?.purposes.orEmpty().isEmpty()) OnboardStep.Zero else OnboardStep.Goal
