package com.echinese.feature.practice.studyroom

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.BookStatus
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.feature.practice.explore.pinyin.PinyinChartPage

/*
 * 资料层的「拼音表」（BookSpec.type = pinyin）：复用探索页的拼音表（声调 / 声母 / 韵母），
 * 外面套书的统一模板（书名头 + 返回），只查不练，所以不显示底部「练这些」。
 */

/** 拼音表的 id（= StudyRoomConfig.DEFAULT 里的 BookSpec.id）。 */
internal const val PINYIN_BOOK_ID = "pinyin"

/** 资料层的「拼音表」插件：书架上只有一句说明，点开是拼音表。 */
class PinyinBook(
    private val repos: Repositories,
    private val audio: AudioPlayer,
) : BookType {
    override val type = PINYIN_BOOK_ID

    override suspend fun status(book: BookSpec): BookStatus {
        val s = studyRoomStrings(repos)
        return BookStatus(caption = s["studyroom.pinyin.caption"])
    }

    @Composable
    override fun Content(book: BookSpec, nav: Navigator) {
        PinyinBookPage(book = book, audio = audio, onBack = { nav.back() })
    }
}

@Composable
internal fun PinyinBookPage(book: BookSpec, audio: AudioPlayer, onBack: () -> Unit) {
    val s = LocalStrings.current
    BookTemplatePage(
        book = book,
        caption = s["studyroom.pinyin.caption"],
        progress = null,
        rows = emptyList(),
        practiceCount = 0,
        onBack = onBack,
        onPractice = {},
        onPoint = {},
        showPractice = false,
        body = { PinyinChartPage(audio = audio, modifier = Modifier.fillMaxSize()) },
    )
}
