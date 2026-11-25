package com.echinese.feature.learn.home

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 首页模块的整屏反馈出口。
 *
 * 模块渲染在学习首页的 LazyColumn 里，自己画 [com.echinese.core.designsystem.components.overlay.Toast]
 * 会被列表项裁剪；由宿主在学习首页最外层提供这个回调，模块在深链打开失败时把文案交给宿主显示。
 * 没有宿主时（单测 / 截图直接渲染模块）为 null，模块静默跳过，不崩也不留空提示。
 */
val LocalHomeModuleFeedback = staticCompositionLocalOf<((String) -> Unit)?> { null }
