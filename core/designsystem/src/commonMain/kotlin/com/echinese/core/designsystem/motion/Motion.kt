package com.echinese.core.designsystem.motion

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 动效分级（低端机流畅的关键）：由设备档位和省流量设置决定。
 * - Full：完整动效；Reduced：只保留短促的状态过渡；Off：不播放动画，直接显示终态。
 * 业务代码不要自己写持续动画，一律通过设计系统的动效组件，并尊重 [LocalMotion]。
 */
enum class MotionLevel { Full, Reduced, Off }

val LocalMotion = staticCompositionLocalOf { MotionLevel.Full }

/**
 * 设备性能档位。[core:designsystem] 只依赖 `core:model`，不能引用 `core:platform` 的
 * `DeviceTier`；由 shell 在组装时把 `DeviceProfile.tier` 映射成这个档位。
 */
enum class MotionDeviceTier { Low, Mid, High }

/**
 * 按设备档位和省流量设置选择动效档位：
 * - 低端机或开启省流量：关闭动效（Off），对应产品设计 4.3「低端机 / 省流量关闭动效」；
 * - 中端机：只保留短促过渡（Reduced）；
 * - 高端机：完整动效（Full）。
 */
fun motionLevelFor(tier: MotionDeviceTier, dataSaver: Boolean = false): MotionLevel = when {
    dataSaver || tier == MotionDeviceTier.Low -> MotionLevel.Off
    tier == MotionDeviceTier.Mid -> MotionLevel.Reduced
    else -> MotionLevel.Full
}
