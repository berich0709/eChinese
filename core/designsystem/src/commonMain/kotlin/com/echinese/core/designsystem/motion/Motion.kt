package com.echinese.core.designsystem.motion

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 动效分级（低端机流畅的关键）：由设备档位和省流量设置决定。
 * - Full：完整动效；Reduced：只保留短促的状态过渡；Off：不播放动画，直接显示终态。
 * 业务代码不要自己写持续动画，一律通过设计系统的动效组件，并尊重 [LocalMotion]。
 */
enum class MotionLevel { Full, Reduced, Off }

val LocalMotion = staticCompositionLocalOf { MotionLevel.Full }
