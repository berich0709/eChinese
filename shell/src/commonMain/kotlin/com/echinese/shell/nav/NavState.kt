package com.echinese.shell.nav

import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog
import com.echinese.core.designsystem.slot.BackInterceptors
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 导航状态的一份不可变快照。
 *
 * [stacks] 里每个 Tab 各自有一条返回栈；当前 Tab 的栈顶就是正在显示的二级页，
 * 栈为空表示显示该 Tab 的根页。没有走过的 Tab 不产生空条目，[stack] 查询时按空列表处理。
 */
data class NavSnapshot(
    val currentTab: String,
    val stacks: Map<String, List<Route>> = emptyMap(),
) {
    fun stack(tab: String): List<Route> = stacks[tab].orEmpty()

    /** 当前 Tab 的返回栈（根页时为空）。 */
    val stack: List<Route> get() = stack(currentTab)

    /** 当前 Tab 的栈顶；为空表示正在显示根页。 */
    val top: Route? get() = stack.lastOrNull()
}

/**
 * 页面返回拦截器绑定的那一页：Tab + 该页的 Route（Tab 根页为 null）。
 *
 * 导航宿主渲染一页时把页面里的 [com.echinese.core.designsystem.slot.InterceptBack] 登记绑定到这一页
 * （见 NavHost 的 PageBackInterceptors）：页面在退出过渡期间还留在组合里、但已经不在栈顶，
 * 它的拦截器不能再收系统返回。
 */
data class BackPage(val tab: String, val route: Route?)

/**
 * 单个 Activity 内的导航状态机（纯 Kotlin，可在 commonTest 里直接测）。
 *
 * 规则：
 * - [go] 普通 Route 压入当前 Tab 的返回栈；[Route.TabRoute] 等同 [switchTab]。
 * - [backOrExit] 有返回拦截器时先交给它；否则先弹当前 Tab 的二级页；当前 Tab 已在根页且不是首个 Tab 时回到首个 Tab；
 *   首个 Tab 已在根页时返回 false，由平台壳决定是否退出 App。
 * - 返回拦截器按「属于哪一页」登记（[register] 带 [BackPage]）：只有当前显示的页面登记的拦截器才收
 *   系统返回，已经出栈但还留在退出过渡里的页面的拦截器被忽略；应用根部（视频全屏层）不带页面绑定的
 *   拦截器始终有效。后登记的优先。
 *
 * 注意：只读契约 `Navigator.back()` 的返回类型是 Unit，与任务卡要求的 `back(): Boolean`
 * 无法同时存在于一个类上（Kotlin 不允许只改返回类型的覆写）。这里保留 `Navigator` 实现，
 * 布尔结果放在 [backOrExit]；平台返回键应调用它，`Navigator.back()` 只做导航转发。
 * - [switchTab] 保留各 Tab 自己的返回栈；再次点当前 Tab 时清空到根页。
 * - [replaceAll] 一次更新清空所有 Tab 的返回栈，再压入新的栈；[popTo] 在栈里找到目标页后截断。
 *
 * 首个 Tab 固定为 [initialTab]（学习），这是 H-01 返回规则的基准；
 * Tab 是否出现、顺序如何由上层根据 AppConfig 决定（B-02）。
 */
class NavState(
    val initialTab: String = LEARN_TAB,
    /**
     * 调试包的返回拦截器日志出口（tag EchinesePerf）：登记 / 注销 / backOrExit 时打印当前登记表，
     * 见 [logBack]。正式包与单测默认 [NoopPerfLog]（Android 壳只在 DEBUG 传实现）。
     */
    private val perf: PerfLog = NoopPerfLog,
) : Navigator, BackInterceptors {
    /** 一条返回拦截器登记：[page] 为 null 表示应用根部（如视频全屏层），不看当前显示的是哪一页。 */
    private class Registration(val page: BackPage?, val onBack: () -> Unit)

    private val registrations = mutableListOf<Registration>()

    /** [BackInterceptors]：不带页面绑定的登记（应用根部，如视频全屏层），系统返回始终交给它。 */
    override fun register(onBack: () -> Unit): () -> Unit = add(page = null, onBack = onBack)

    /**
     * 页面内登记：只有 [page] 是当前显示的页面时，系统返回才交给 [onBack]。
     * 返回注销函数；页面离开组合时注销（[com.echinese.core.designsystem.slot.InterceptBack] 做这件事）。
     */
    fun register(page: BackPage, onBack: () -> Unit): () -> Unit = add(page = page, onBack = onBack)

    private fun add(page: BackPage?, onBack: () -> Unit): () -> Unit {
        val registration = Registration(page, onBack)
        registrations += registration
        logBack("register")
        return {
            registrations.remove(registration)
            logBack("unregister")
        }
    }

    /**
     * XLG-FX-9 ①：返回拦截器的登记 / 注销 / backOrExit 都打一行
     * `back registrations=N pages=[tab/route…] event=…`（Android 调试包 tag = EchinesePerf）。
     *
     * pages 里每一项是属于哪一页的登记：页面绑定是 `tab/Route`（Route 带参数，能看出是哪一课），
     * Tab 根页是 `tab/tab`，应用根部（视频全屏层，不带页面绑定）是 `root`。登记数长期不回到 0
     * 或留着已经离开的页面，就是页面组合没有释放（真机用日志核对）。
     */
    private fun logBack(event: String) {
        // 正式包 / 没注入日志出口：连字符串都不拼（低端机每次返回、每次登记都不做多余工作）。
        if (perf === NoopPerfLog) return
        val pages = registrations.joinToString(",") { registration ->
            val page = registration.page ?: return@joinToString "root"
            val route = page.route
            if (route == null) "${page.tab}/tab" else "${page.tab}/$route"
        }
        perf.log("back registrations=${registrations.size} pages=[$pages] event=$event")
    }

    private val _state = MutableStateFlow(NavSnapshot(initialTab))
    val state: StateFlow<NavSnapshot> = _state.asStateFlow()

    /** 当前不可变快照。 */
    val snapshot: NavSnapshot get() = _state.value
    val currentTab: String get() = snapshot.currentTab
    val stacks: Map<String, List<Route>> get() = snapshot.stacks

    /** 当前 Tab 的返回栈。 */
    val stack: List<Route> get() = snapshot.stack
    val top: Route? get() = snapshot.top

    fun stack(tab: String): List<Route> = snapshot.stack(tab)

    /**
     * 从保存的快照恢复（Z-1：Activity 重建 / 进程恢复后回到上次停留的二级页）。
     * [snapshot] 里的 currentTab 必须一起恢复，否则返回时会因为当前 Tab 是学习而直接退出。
     */
    fun restore(snapshot: NavSnapshot) {
        val tab = snapshot.currentTab.ifBlank { initialTab }
        _state.value = NavSnapshot(
            currentTab = tab,
            stacks = snapshot.stacks.filterValues { it.isNotEmpty() },
        )
    }

    override fun go(route: Route) {
        if (route is Route.TabRoute) {
            switchTab(route.tab)
            return
        }
        update { current ->
            current.copy(stacks = current.stacks + (current.currentTab to (current.stack + route)))
        }
    }

    /** [com.echinese.core.model.ext.Navigator] 的返回：忽略是否已到根页，交给调用方决定。 */
    /** 页面主动返回（关闭按钮、确认退出后）：直接出栈，不经过返回拦截。 */
    override fun back() {
        pop()
    }

    /**
     * 返回上一级。返回 true 表示已经处理（出栈、或从非学习 Tab 回到学习 Tab）；
     * false 表示学习 Tab 已在根页，平台壳可以退出 App。
     */
    fun backOrExit(): Boolean {
        logBack("backOrExit")
        // 页面登记了返回拦截（考试中、课时中）：交给最后登记的那个处理，例如弹确认。
        // 只认当前显示的页面登记的拦截器（或应用根部不带页面绑定的）；页面在退出过渡期间还留在组合里，
        // 但已经出栈 —— 它的拦截器必须忽略，否则返回键会被交给一个正在离开的页面。
        val page = currentPage()
        registrations.lastOrNull { it.page == null || it.page == page }?.let { it.onBack(); return true }
        return pop()
    }

    /** 当前显示的页面（Tab + 栈顶 Route；面板页在栈顶时就是面板页）。 */
    private fun currentPage(): BackPage = BackPage(currentTab, top)

    /** 出栈规则：二级页回上一级；非首个 Tab 的根页回首个 Tab；首个 Tab 根页返回 false。 */
    private fun pop(): Boolean {
        val current = _state.value
        if (current.stack.isNotEmpty()) {
            update { it.copy(stacks = it.stacks + (it.currentTab to it.stack.dropLast(1))) }
            return true
        }
        if (current.currentTab != initialTab) {
            switchTab(initialTab)
            return true
        }
        return false
    }

    override fun switchTab(tab: String) {
        update { current ->
            val targetStack = if (tab == current.currentTab) emptyList() else current.stack(tab)
            current.copy(currentTab = tab, stacks = current.stacks + (tab to targetStack))
        }
    }

    /**
     * 终态页「回首页 / 从首页打开某页」：清空所有 Tab 的返回栈，切到 [tab] 并依次压入 [routes]。
     *
     * 只做一次 [update]：导航宿主按前后两个快照只算一次过渡，不会连播「回首页 + 开课」两次动画。
     * [routes] 里的 [Route.TabRoute] 会改变当前 Tab，与 [tab] 冲突，这里直接过滤掉。
     */
    override fun replaceAll(tab: String, routes: List<Route>) {
        update {
            NavSnapshot(
                currentTab = tab,
                stacks = mapOf(tab to routes.filterNot { route -> route is Route.TabRoute }),
            )
        }
    }

    /**
     * 当前 Tab 回退到栈顶满足 [predicate] 的那一页（[inclusive] 为 true 时连它一起弹掉）；
     * 找不到时清到根页。其他 Tab 的栈不动。
     */
    override fun popTo(inclusive: Boolean, predicate: (Route) -> Boolean) {
        update { current ->
            val stack = current.stack
            val index = stack.indexOfLast(predicate)
            val kept = when {
                index < 0 -> emptyList()
                inclusive -> stack.take(index)
                else -> stack.take(index + 1)
            }
            current.copy(stacks = current.stacks + (current.currentTab to kept))
        }
    }

    private inline fun update(block: (NavSnapshot) -> NavSnapshot) {
        _state.value = block(_state.value)
    }

    companion object {
        /** 学习 Tab 的 type（各板块注册 TabEntry 时也使用这个值）。 */
        const val LEARN_TAB: String = "learn"
    }
}
