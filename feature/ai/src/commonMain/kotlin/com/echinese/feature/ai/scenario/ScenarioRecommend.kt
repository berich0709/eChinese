package com.echinese.feature.ai.scenario

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/*
 * 「推荐」角标：学完情景对应的单元（该单元下的里程碑节点 Done）后，AI 老师 Tab 的情景卡片显示推荐。
 * 判定只依赖课程树，不依赖页面：AI 老师 Tab 把 recommendedScenarioIds / rememberRecommendedScenarios
 * 的结果传给情景卡片，再在卡片上放 ScenarioRecommendedBadge()。
 */

/** 单元里程碑是否完成：[unitId] 是单元节点 id，找它下面 type = "milestone" 的节点状态。 */
internal fun unitMilestoneDone(tree: NodeTree, unitId: String?): Boolean {
    val id = unitId?.takeIf { it.isNotBlank() } ?: return false
    return tree.nodes.any { node ->
        node.parentId == id && node.type == MILESTONE_NODE_TYPE && tree.stateOf(node.id) is NodeState.Done
    }
}

/** 应该显示「推荐」角标的情景 id。 */
internal fun recommendedScenarioIds(tree: NodeTree, scenarios: List<AiScenario>): Set<String> =
    scenarios.filter { unitMilestoneDone(tree, it.unitId) }.map { it.id }.toSet()

/**
 * AI 老师 Tab 用：订阅当前课程的树，返回应显示「推荐」角标的情景 id。
 * 情景数据用 Tab 已经加载好的列表；没有当前课程时返回空集合。
 */
@Composable
fun rememberRecommendedScenarios(
    repos: Repositories,
    courseId: String?,
    scenarios: List<AiScenario>,
): Set<String> {
    val treeFlow: Flow<NodeTree?> = remember(repos, courseId) {
        val id = courseId?.takeIf { it.isNotBlank() } ?: return@remember emptyFlow()
        repos.courses.tree(id)
    }
    val tree by treeFlow.collectAsState(initial = null)
    return remember(tree, scenarios) {
        tree?.let { recommendedScenarioIds(it, scenarios) } ?: emptySet()
    }
}

/** 情景卡片上的「推荐」角标（金色胶囊）。 */
@Composable
fun ScenarioRecommendedBadge(modifier: Modifier = Modifier) {
    Chip(
        text = scenarioString("scenario.recommended"),
        modifier = modifier,
        tone = ChipTone.Prem,
        icon = EIcons.Star,
    )
}

private const val MILESTONE_NODE_TYPE = "milestone"
