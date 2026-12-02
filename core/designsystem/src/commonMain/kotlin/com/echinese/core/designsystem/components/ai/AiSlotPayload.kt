package com.echinese.core.designsystem.components.ai

/**
 * AI 插槽 payload 里的客户端约定字段：页面要求「直接展开这个插槽」（例如课时反馈条的「这题不懂」）。
 * 宿主（shell）读到 true 时跳过入口状态，直接请求；其它页面 / 后端可以忽略这个字段。
 * 放在 designsystem 是为了让页面（engine / interactions）和宿主（shell）共用同一个常量。
 */
const val AI_SLOT_PAYLOAD_EXPAND = "expand"
