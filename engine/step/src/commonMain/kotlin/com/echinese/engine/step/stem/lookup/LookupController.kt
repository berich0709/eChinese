package com.echinese.engine.step.stem.lookup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.text.HanziTextChar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** 面板高度还没测量出来时，先按原型 .dict 的高度留出滚动空间。 */
private val DefaultPanelHeight = 380.dp

/**
 * 点字查词的界面状态持有者。由页面 `remember` 一份，题干和面板共享：
 * - 题干里的字被点击 → [onCharTap] 记录 lookup 事件、异步查词、更新选中状态并打开面板；
 * - 课文的小气泡用 [onCharTapOnly] 只查词；用户点「更多」时用 [openPanel] 打开面板；
 * - 页面根部的查词面板读同一份状态，点遮罩 → [dismiss]。
 *
 * 不持有数据层：查询通过 [StepHost.lookup]，这样 engine:step 仍然只依赖接口。
 */
@Stable
class LookupController(private val scope: CoroutineScope) {
    var state by mutableStateOf(LookupUiState())
        private set

    /** 面板实际高度（由 [LookupPanel] 测量后回写），题干据此留出滚动空间。 */
    var panelHeight by mutableStateOf(DefaultPanelHeight)
        private set

    private var lookupJob: Job? = null

    /** 点了一个字：先记事件并立即高亮，再异步取词条，面板随选中状态打开。 */
    fun onCharTap(host: StepHost, index: Int, char: HanziTextChar) {
        startLookup(host, index, char, panelOpen = true)
    }

    /**
     * 只查词、不开面板：课文的点字小气泡用它，用户点气泡里的「更多」再调 [openPanel]。
     * 选中状态和词条都写进同一份 [state]，所以小气泡能显示释义；[LookupUiState.isOpen] 仍为 false。
     */
    fun onCharTapOnly(host: StepHost, index: Int, char: HanziTextChar) {
        startLookup(host, index, char, panelOpen = false)
    }

    /** 把当前选中字的面板打开（课文小气泡的「更多 ›」）；没有选中字时忽略。 */
    fun openPanel() {
        val current = state
        if (current.selection != null && !current.panelOpen) state = current.copy(panelOpen = true)
    }

    private fun startLookup(host: StepHost, index: Int, char: HanziTextChar, panelOpen: Boolean) {
        if (char.isPunctuation) return
        host.event("lookup", mapOf("char" to char.text))
        lookupJob?.cancel()
        state = LookupUiState(selection = LookupSelection(index, char), loading = true, panelOpen = panelOpen)
        lookupJob = scope.launch {
            val entry = runCatching { host.lookup(char.text) }.getOrNull()
            val current = state.selection
            // 连点不同字时，旧请求的结果不能覆盖新的选中项。
            if (current != null && current.index == index && current.char.text == char.text) {
                state = state.copy(entry = entry, loading = false)
            }
        }
    }

    /** 点空白处或主动关闭：取消在途查询并清空选中。 */
    fun dismiss() {
        lookupJob?.cancel()
        lookupJob = null
        state = LookupUiState()
    }

    /** 加入生词本：只有查到考纲考点（[DictEntry.pointId] 非空）时才允许；持久化由宿主的 add_word 事件完成。 */
    fun markAdded() {
        if (state.entry?.pointId != null && state.selection != null) state = state.copy(added = true)
    }

    /** 面板布局完成后回写高度，避免题干留白与面板实际高度不一致。 */
    fun onPanelMeasured(height: Dp) {
        if (height > 0.dp && abs(height.value - panelHeight.value) >= 1f) panelHeight = height
    }
}

/** 页面级 remember：同一个页面里的所有题干共用一个查词状态。 */
@Composable
fun rememberLookupController(): LookupController {
    val scope = rememberCoroutineScope()
    return remember(scope) { LookupController(scope) }
}

/**
 * 页面提供的查词控制器。课时页等页面在根部提供它并挂 [LookupPanelHost]；
 * 题干块和插件读到非 null 时启用点字查词，读到 null 时只显示文字（例如后台预览）。
 */
val LocalLookupController = androidx.compose.runtime.staticCompositionLocalOf<LookupController?> { null }
