package com.echinese.feature.profile

import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.data.api.ConfigRepository

/**
 * 当前 App 的服务端配置仓库（Y-01），由 shell 根（App）提供；值就是 `repos.config`
 * （先缓存后远端，见 core:data 的 CachedAppConfig）。
 *
 * 为什么需要这个 CompositionLocal：`MeTab` 由 `Plugins.tabs` 注册、构造参数在注册行里固定，
 * 而注册表只允许新增行（`./ci.sh scope` S3），不能在这里给 `MeTab(...)` 加一个 `g.repos.config`。
 * 因此 v2「我的」页通过环境取同一份配置；`ProfileModel` 仍是直接读 `repos.config`。
 * 没有 provider 时（单测 / 截图直接渲染 MeTab）用内置 AppConfig 默认值，行为与原三语列表一致。
 */
val LocalConfigRepository = staticCompositionLocalOf<ConfigRepository?> { null }
