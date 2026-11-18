package com.echinese.shell.tabs

import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.model.account.Session

/**
 * 按服务端配置决定底部 Tab：先按 [configOrder] 排列 [registered]，再按 [TabEntry.visible] 过滤。
 *
 * - 配置里出现客户端没注册的 type：忽略；
 * - 客户端注册了但配置里没有的 type：不显示；
 * - 同一个 type 在配置里重复出现：只保留第一次（Tab 不应重复渲染）；
 * - 过滤后为空（配置为空、全是未注册 type、或唯一可见的 Tab 被隐藏）：退回全部已注册且可见的 Tab，
 *   防止配置错误导致 App 没有任何 Tab。
 *
 * 纯函数，不依赖 Compose 和导航状态；语序和兜底规则由 `App` 与单测共用。
 */
fun planTabs(
    registered: List<TabEntry>,
    configOrder: List<String>,
    session: Session?,
): List<TabEntry> {
    val byType = registered.associateBy { it.type }
    val planned = configOrder.distinct().mapNotNull { byType[it] }.filter { it.visible(session) }
    return planned.ifEmpty { registered.filter { it.visible(session) } }
}

/**
 * 当前 Tab 已不在 [planned] 里（例如退出登录后班级 Tab 消失）时，返回应该切换到的 Tab type：
 * 新列表的第一个。当前 Tab 仍在列表里、或列表为空时返回 null，调用方无需切换。
 */
fun fallbackTab(planned: List<TabEntry>, currentTab: String): String? =
    if (planned.any { it.type == currentTab }) null else planned.firstOrNull()?.type
