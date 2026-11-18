package com.echinese.engine.step.api

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.model.Registry
import com.echinese.core.model.content.StemBlock
import com.echinese.core.model.content.Step

/** 引擎可用的全部插件。由 shell 组装（Plugins.kt），课时播放器和考试引擎共用同一份。 */
class StepCatalog(
    steps: List<StepPlugin<*, *>>,
    stems: List<StemRenderer>,
    options: List<OptionRenderer>,
    /** 宿主具备的能力（例如没有麦克风的环境不提供 "record"）。 */
    val hostCapabilities: Set<String> = setOf("audio", "record"),
) {
    val steps = Registry(steps)
    val stems = Registry(stems)
    val options = Registry(options)
}

/** 一个步骤最终由谁来播放。 */
sealed interface Resolution {
    /** [step] 可能是原步骤，也可能是降级链里的某一个。 */
    data class Playable(val step: Step, val plugin: StepPlugin<*, *>, val payload: Any, val degraded: Boolean) : Resolution

    /** 整条降级链都不支持：学习模式显示「需要更新」并允许跳过，考试模式不允许开考。 */
    data class Unsupported(val step: Step, val reason: String) : Resolution
}

/** 按「原步骤 → fallback 依次」找到第一个能播放的。 */
object StepResolver {
    fun resolve(step: Step, catalog: StepCatalog, mode: StepMode): Resolution {
        val reasons = mutableListOf<String>()
        for (candidate in listOf(step) + step.fallback) {
            val plugin = catalog.steps[candidate.type]
            when {
                plugin == null -> reasons += "${candidate.type}: not registered"
                candidate.version > plugin.version -> reasons += "${candidate.type}: version ${candidate.version} > supported ${plugin.version}"
                mode !in plugin.supportedModes -> reasons += "${candidate.type}: mode $mode not supported"
                !catalog.hostCapabilities.containsAll(plugin.capabilities) -> reasons += "${candidate.type}: missing capabilities ${plugin.capabilities - catalog.hostCapabilities}"
                else -> {
                    val payload = runCatching { plugin.decode(candidate.payload) }
                        .getOrElse { reasons += "${candidate.type}: invalid payload (${it.message})"; null }
                    if (payload != null) return Resolution.Playable(candidate, plugin, payload, degraded = candidate !== step)
                }
            }
        }
        return Resolution.Unsupported(step, reasons.joinToString("; "))
    }

    /** 考试开考前预检：返回不能播放的题目，非空就不允许开考。 */
    fun preflight(steps: List<Step>, catalog: StepCatalog): List<Resolution.Unsupported> =
        steps.map { resolve(it, catalog, StepMode.Exam) }.filterIsInstance<Resolution.Unsupported>()
}

/** 渲染一组题干块；未注册的题干块类型跳过（并上报一次）。 */
@Composable
fun StemColumn(blocks: List<StemBlock>, catalog: StepCatalog, host: StepHost, modifier: Modifier = Modifier) {
    if (blocks.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        blocks.forEach { block ->
            val renderer = catalog.stems[block.type]
            if (renderer != null) renderer.Render(block, host) else host.event("unknown_stem", mapOf("type" to block.type))
        }
    }
}

/**
 * 以类型擦除的方式调用插件（引擎持有的是 StepPlugin<*, *>）。只有这里做不安全转换。
 */
@Suppress("UNCHECKED_CAST")
@Composable
fun RenderStep(playable: Resolution.Playable, response: Any?, phase: StepPhase, result: com.echinese.core.model.score.ScoreResult?, host: StepHost) {
    val plugin = playable.plugin as StepPlugin<Any, Any>
    plugin.Content(playable.payload, StepUiState(response, phase, result), host)
}

/** 类型擦除的作答编码。 */
@Suppress("UNCHECKED_CAST")
fun encodeResponse(plugin: StepPlugin<*, *>, response: Any): kotlinx.serialization.json.JsonObject =
    (plugin as StepPlugin<Any, Any>).encodeResponse(response)
