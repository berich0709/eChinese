package com.echinese.shell.nav

import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.route.Route

/**
 * 当前显示的一页（纯数据）。[route] 为 null 表示当前 Tab 的根页。
 *
 * [depth] 是该页在当前 Tab 返回栈里的层数（根页为 0，全屏页按真实栈深计算），
 * 它是判断推入 / 返回的唯一依据；[fullScreen] 只决定 Tab 栏是否出现，不参与方向判断以外的逻辑。
 */
data class NavPage(
    val tab: String,
    val route: Route?,
    val depth: Int,
    val fullScreen: Boolean,
) {
    /** AnimatedContent 的内容 key：路由 + 栈深度（Tab 根页再加 Tab）。 */
    val key: NavPageKey get() = NavPageKey(tab, route, depth)
}

/** 内容 key：同一路由再次进入时深度不同，key 不同，AnimatedContent 才会播放过渡。 */
data class NavPageKey(val tab: String, val route: Route?, val depth: Int)

/** 导航的一帧：[page] 是页面，[sheet] 是盖在它上面的底部面板（没有则为 null）。 */
data class NavFrame(val page: NavPage, val sheet: Route?)

/** 页面切换方向（由前后两帧的栈深与页面类型推导，纯函数，可单测）。 */
enum class NavPageDirection {
    None,

    /** 同层 Tab 切换：只淡入淡出。 */
    Tab,

    /** 推入普通二级页：从右侧滑入。 */
    Push,

    /** 返回普通二级页：推入的反向。 */
    Return,

    /** 推入全屏页（课时、考试）：从底部上滑。 */
    FullScreenIn,

    /** 关闭全屏页：从底部下滑。 */
    FullScreenOut,
}

/** 底部面板方向。 */
enum class NavSheetDirection { None, Open, Close }

/** 一次导航变化的方向；[animated] 为 false 时直接到终态。 */
data class NavTransition(
    val page: NavPageDirection = NavPageDirection.None,
    val sheet: NavSheetDirection = NavSheetDirection.None,
) {
    val animated: Boolean get() = page != NavPageDirection.None || sheet != NavSheetDirection.None
}

/**
 * 页面方向：栈变长为推入，变短为返回；换 Tab 只做淡入淡出。
 * 目标页是全屏页时推入用全屏上滑、返回用下滑；未知页面按全屏页处理（见 [navFrameOf]）。
 */
fun pageDirection(from: NavPage, to: NavPage): NavPageDirection = when {
    from == to -> NavPageDirection.None
    from.tab != to.tab -> NavPageDirection.Tab
    to.depth > from.depth -> {
        if (to.fullScreen) NavPageDirection.FullScreenIn else NavPageDirection.Push
    }

    to.depth < from.depth -> {
        if (from.fullScreen) NavPageDirection.FullScreenOut else NavPageDirection.Return
    }

    // 栈深不变但换了页面（导航状态机目前不会产生，防御性处理成推入）
    from.route != to.route -> {
        if (to.fullScreen) NavPageDirection.FullScreenIn else NavPageDirection.Push
    }

    else -> NavPageDirection.None
}

/** 面板方向：打开或关闭；面板之间直接切换时按打开处理（保持可见）。 */
fun sheetDirection(from: Route?, to: Route?): NavSheetDirection = when {
    from == to -> NavSheetDirection.None
    to != null -> NavSheetDirection.Open
    else -> NavSheetDirection.Close
}

/** 前后两帧的完整过渡方向。 */
fun navTransition(from: NavFrame, to: NavFrame): NavTransition = NavTransition(
    page = pageDirection(from.page, to.page),
    sheet = sheetDirection(from.sheet, to.sheet),
)

/**
 * 过渡需要锁住导航的时长：页面和面板同时变化时取较长的那一个，0 表示直接到终态。
 * 时长只从 [MotionSpec] 读，不在业务代码里写死数值。
 */
fun NavTransition.durationMillis(spec: MotionSpec): Int {
    val pageMillis = when (page) {
        NavPageDirection.None -> 0
        NavPageDirection.Tab -> spec.page.tabFadeMillis
        else -> spec.page.durationMillis
    }
    val sheetMillis = when (sheet) {
        NavSheetDirection.None -> 0
        else -> maxOf(spec.overlay.scrimMillis, spec.overlay.sheetMillis)
    }
    return maxOf(pageMillis, sheetMillis)
}

/**
 * 把 [NavSnapshot] 归一化成可比较的一帧。
 *
 * - 栈顶是 sheet 页时，它盖在下面那一页上：下面那一页照常作为 [NavFrame.page]，栈深减去 sheet 自己；
 * - 没有注册的页面按全屏页处理（与旧的 Tab 栏隐藏规则一致，不会让未知页面露出 Tab 栏）。
 */
fun navFrameOf(snapshot: NavSnapshot, screens: List<ScreenEntry>): NavFrame {
    fun entryOf(route: Route): ScreenEntry? = screens.firstOrNull { it.route.isInstance(route) }

    val top = snapshot.top
    val topEntry = top?.let(::entryOf)
    val sheet = top?.takeIf { topEntry?.sheet == true }
    val pageRoute = if (sheet != null) snapshot.stack.dropLast(1).lastOrNull() else top
    val pageEntry = pageRoute?.let(::entryOf)
    val page = NavPage(
        tab = snapshot.currentTab,
        route = pageRoute,
        depth = snapshot.stack.size - if (sheet != null) 1 else 0,
        fullScreen = pageRoute != null && (pageEntry?.fullScreen ?: true),
    )
    return NavFrame(page = page, sheet = sheet)
}
