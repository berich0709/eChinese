package com.echinese.feature.account.onboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.studyroom.BookSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 书房训练层的「定级测试」书（BookSpec.type = placement）：封面写预计用时，打开直接进定级测试说明页。
 *
 * 跳过回书架；开始后用 [placementLessonRoute] 打开课时页播放 placement 题组，
 * 走完后由课时页交卷进结果页（与首次使用同一条路径）。
 * 封面文案是 [BookStatus.caption]（挂起函数，取不到 LocalStrings），按当前界面语言重建一份文案表。
 */
class PlacementBook(private val repos: Repositories) : BookType {
    override val type: String = BOOK_TYPE

    override suspend fun status(book: BookSpec): BookStatus =
        BookStatus(caption = placementStrings(repos).format("account.onboard.placement.minutes", PLACEMENT_MINUTES))

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        val scope = rememberCoroutineScope()
        val goal by repos.study.goal().collectAsState()
        val purpose = Purpose.primary(goal?.purposes.orEmpty())
        // 开始 / 跳过只处理一次（快速连点不会开两次课）。
        var busy by remember(repos) { mutableStateOf(false) }
        PlacementIntroScreen(
            onboard = false,
            purpose = purpose,
            onBack = { if (!busy) nav.back() },
            onStart = {
                if (!busy) {
                    busy = true
                    scope.launch {
                        val level = repos.study.goal().value?.level ?: DEFAULT_LEVEL
                        val lesson = placementLessonRoute(repos, level, purpose)
                        if (lesson != null) nav.go(lesson) else nav.back()
                        busy = false
                    }
                }
            },
            onSkip = { if (!busy) nav.back() },
        )
    }
}

/** 书的类型 id（与后端 BookSpec.type 一致）。 */
internal const val BOOK_TYPE = "placement"

/** 书封面上的说明：按当前界面语言 + 服务端覆盖表重建一份只含 OnboardStrings 的文案表。 */
private suspend fun placementStrings(repos: Repositories): Strings {
    val lang = repos.settings.settings.value.uiLang
    val overrides = loadOrNull { repos.strings.strings(lang).first() }.orEmpty()
    return Strings(lang, listOf(OnboardStrings), overrides)
}
