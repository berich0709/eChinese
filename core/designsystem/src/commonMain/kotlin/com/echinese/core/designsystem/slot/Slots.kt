package com.echinese.core.designsystem.slot

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import com.echinese.core.model.Keyed
import com.echinese.core.model.Registry
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject
import kotlin.reflect.KClass

/*
 * 带界面的扩展点（slot）。放在 core:designsystem，是因为所有板块都能依赖它，
 * 又不会产生「板块依赖板块」（规则 R1）。新增 Tab、首页卡片、节点类型、课程展示方式都只新增实现。
 */

/** 应用壳层四种展示模式：由业务 [ScreenEntry] 自声明，拒绝在 shell 硬编码业务路由。 */
enum class ScreenShellMode { Browse, Reading, Onboarding, Immersive }

/** 底部 Tab。[type]：learn / courses / exam / me ……；顺序和是否出现来自 AppConfig。 */
interface TabEntry : Keyed {
    val labelKey: String
    /** 是否在 Tab 根页展示全局品牌顶栏（移动端「我的」Tab 自带页头，可声明为 false，对齐 Web AppShell）。 */
    val showGlobalTopBar: Boolean get() = true
    @Composable fun Icon(selected: Boolean)
    /** 例如班级 Tab 只对机构学员显示。 */
    fun visible(session: Session?): Boolean = true
    /** 可选角标数字流（如待复习数）；默认不展示角标。 */
    fun badgeCount(): Flow<Int>? = null
    @Composable fun Root(nav: Navigator)
}

/**
 * 二级页：一种 [Route] 对应一个页面（课时页、试卷页、下载管理……）。板块实现，在 shell 的 Plugins.kt 注册一行；
 * 导航宿主按 route 的类型查找，找不到时显示「暂不支持」页而不是崩溃。板块之间跳转只调 [Navigator.go]。
 */
interface ScreenEntry {
    val route: KClass<out Route>
    /** true：盖住底部 Tab 栏（课时、考试作答这类沉浸页）；false：Tab 栏保留。 */
    val fullScreen: Boolean get() = true
    /** 页面自声明的壳层模式；默认根据 [fullScreen] 推导为 Immersive 或 Browse。 */
    val shellMode: ScreenShellMode
        get() = if (fullScreen) ScreenShellMode.Immersive else ScreenShellMode.Browse
    /** Browse 态二级页归属的高亮底部 Tab（如 `"courses"` / `"exam"` / `"me"`）；null 沿用当前栈所在 Tab。 */
    val ownerTab: String? get() = null
    /** 三级皮肤强度：1 = 大厅双主题全表达，2 = 护眼学习纸面，3 = 严肃零干扰考场。 */
    val skinTier: Int get() = if (fullScreen) 2 else 1
    /** 二级页是否自带定制顶栏（如全局搜索自带 `[搜索框] [取消]` 紧凑页头，无需宿主再渲染返回顶栏）。 */
    val hasCustomTopBar: Boolean get() = false
    /**
     * true：底部面板（课程切换、解锁面板）。宿主先照常渲染下面那一页，再把本页画在最上层；
     * Content 自己用 designsystem 的 BottomSheet 画面板，关闭时调 nav.back()。此时 [fullScreen] 不起作用。
     */
    val sheet: Boolean get() = false
    @Composable fun Content(route: Route, nav: Navigator)
}

/** 首页（学习页）上的模块，如底部的今日任务卡、复习卡、运营位。[type] 对应 AppConfig.homeModules。 */
interface HomeModule : Keyed {
    @Composable fun Content(config: JsonObject, nav: Navigator)
}

/**
 * 返回拦截：考试中、课时中按返回键要先弹确认。导航宿主（shell）实现并通过 [LocalBackInterceptors] 提供；
 * 页面用 [InterceptBack] 声明「我在屏幕上时拦截返回」，不依赖平台的 BackHandler（iOS 也能用同一套）。
 */
interface BackInterceptors {
    /** 登记一个拦截器，返回注销函数。后登记的优先。 */
    fun register(onBack: () -> Unit): () -> Unit
}

val LocalBackInterceptors = staticCompositionLocalOf<BackInterceptors?> { null }

/** 本页在组合中且 [enabled] 时，系统返回键交给 [onBack]（例如弹出退出确认），不再直接出栈。 */
@Composable
fun InterceptBack(enabled: Boolean = true, onBack: () -> Unit) {
    val interceptors = LocalBackInterceptors.current ?: return
    val current by rememberUpdatedState(onBack)
    DisposableEffect(interceptors, enabled) {
        val unregister = if (enabled) interceptors.register { current() } else null
        onDispose { unregister?.invoke() }
    }
}


/**
 * 书房里一种书（产品设计 v1，docs/sop/19 第 05 节）。[type] 对应 BookSpec.type；板块实现，在 shell 的 Plugins.kt 注册一行。
 * 书架上的封面用 [status]；点开后的页面由 [Content] 画，必须用书的统一模板（书名和进度 → 章节 → 筛选 → 带掌握度的列表 → 底部「练这些」）。
 */
interface BookType : Keyed {
    /** 封面上的状态。取数在实现里做（挂起），失败时返回 [BookStatus.Empty]。 */
    suspend fun status(book: com.echinese.core.model.studyroom.BookSpec): BookStatus
    @Composable fun Content(book: com.echinese.core.model.studyroom.BookSpec, nav: Navigator)
}

/** 封面状态：一句说明（如「18 道待重做」）、进度 0..1（没有就 null）、是否挂书签（有待办）。 */
data class BookStatus(val caption: String? = null, val progress: Float? = null, val bookmark: Boolean = false) {
    companion object { val Empty = BookStatus() }
}


/** 标记当前二级页顶部已由导航宿主统一渲染单行返回栏，供子页面自动折叠重复的内部返回链接。 */
val LocalHasShellBackBar = staticCompositionLocalOf { false }

/**
 * AI 插槽的显示宿主（产品设计 v1）。页面只写 `AiSlot(slot, payload)`，不关心 AI 怎么取、开没开；
 * 宿主由 shell 实现（读 AppConfig.aiSlots、UserSettings.aiEnabled / aiExpanded，调 AiService.slot，用 AiCard 画），
 * 经 [LocalAiSlotHost] 提供。没有宿主或插槽关闭时什么都不画。
 */
interface AiSlotHost {
    @Composable fun Render(slot: String, payload: JsonObject, title: String?)
}

val LocalAiSlotHost = staticCompositionLocalOf<AiSlotHost?> { null }

/** 在当前位置放一个 AI 插槽（[slot] 见 core:model 的 AiSlots）。 */
@Composable
fun AiSlot(slot: String, payload: JsonObject = JsonObject(emptyMap()), title: String? = null) {
    LocalAiSlotHost.current?.Render(slot, payload, title)
}
