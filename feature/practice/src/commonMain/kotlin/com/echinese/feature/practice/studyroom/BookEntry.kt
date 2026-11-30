package com.echinese.feature.practice.studyroom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.studyroom.StudyRoomConfig
import kotlin.reflect.KClass

/**
 * 书房里的一本书（[Route.BookRoute]）：按 bookId 从后端配置（[Repositories.studyRoom]）找书名与类型，
 * 再找注册进来的 [BookType] 插件，交给它画统一模板；找不到时显示「暂不支持」页而不是崩溃。
 *
 * 按原型（docs/sop/19 第 05 节右侧手机图）书的页面没有底部 Tab 栏、底部是固定的「练这些」，
 * 所以 [fullScreen] = true。
 */
class BookEntry(
    private val repos: Repositories,
    private val books: List<BookType>,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.BookRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val bookRoute = route as? Route.BookRoute ?: return
        val opened by produceState<OpenBook?>(initialValue = null, bookRoute.bookId, repos, books) {
            value = resolveBook(repos, books, bookRoute.bookId)
        }
        when (val current = opened) {
            null -> Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
            is OpenBook.Found -> current.type.Content(current.spec, nav)
            OpenBook.Unsupported -> UnsupportedBookPage(onBack = { nav.back() })
        }
    }
}

/** 书页的解析结果：配置和插件都对上才是 [Found]。 */
internal sealed interface OpenBook {
    data class Found(val spec: BookSpec, val type: BookType) : OpenBook

    /** 配置里没有这本书，或者客户端没有注册这种书的插件（B-2 / B-3 才会做）。 */
    data object Unsupported : OpenBook
}

/** 按 bookId 找 BookSpec（后端配置）与 BookType（插件）；配置取不到时用内置默认书架。 */
internal suspend fun resolveBook(repos: Repositories, books: List<BookType>, bookId: String): OpenBook {
    val config = loadStudyRoomOrNull { repos.studyRoom.config() } ?: StudyRoomConfig.DEFAULT
    val spec = config.books.firstOrNull { it.id == bookId } ?: return OpenBook.Unsupported
    val type = books.firstOrNull { it.type == spec.type } ?: return OpenBook.Unsupported
    return OpenBook.Found(spec, type)
}

/** 找不到书时的占位页（文案在 StudyRoomStrings，不使用 shell 的 nav.unsupported）。 */
@Composable
private fun UnsupportedBookPage(onBack: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .padding(t.spacing.page),
        contentAlignment = Alignment.Center,
    ) {
        ECard(
            modifier = Modifier.fillMaxWidth(),
            raised = true,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EText(
                    text = s["studyroom.book.unsupported.title"],
                    style = TextStyles.H1,
                    color = t.colors.ink,
                )
                EText(
                    text = s["studyroom.book.unsupported.body"],
                    style = TextStyles.Body.copy(textAlign = TextAlign.Center),
                    color = t.colors.muted,
                )
                GhostButton(s["studyroom.book.unsupported.back"], onClick = onBack)
            }
        }
    }
}
