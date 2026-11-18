package com.echinese.shell

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.platform.api.PlatformServices
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog

/** 数据来源：真实后端或 Mock（后端接口就绪前用 Mock）。 */
enum class DataSourceMode { Real, Mock }

/**
 * 手写的依赖图（不引入 KSP / 依赖注入框架：构建快、运行时零开销）。
 * Android 与 iOS 共用；平台服务由各自的壳传进来。
 */
class AppGraph(
    val platform: PlatformServices,
    mode: DataSourceMode = DataSourceMode.Mock,
) {
    val repos: Repositories = when (mode) {
        DataSourceMode.Mock, DataSourceMode.Real -> mockRepositories(platform.clock) // Real 在后端联调时接入
    }
    val catalog = StepCatalog(Plugins.steps, Plugins.stems, Plugins.options)
    val scoring = ScoringEngine(builtInRules())
}
