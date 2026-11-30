package com.echinese.feature.practice.studyroom

import com.echinese.core.model.studyroom.StudyRoomConfig
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * B-1 书页入口：按 bookId 从后端配置找 BookSpec，再找注册的 BookType；
 * 配置里没有、或者客户端没注册这种书时显示「暂不支持」，不崩溃。
 */
class BookEntryTest {
    @Test
    fun 按后端配置找到书和插件() = runBlocking {
        val repos = studyRoomRepositories()
        val open = resolveBook(repos, studyRoomBooks(repos), "words")
        val found = assertIs<OpenBook.Found>(open)
        assertEquals("words", found.spec.id)
        assertEquals("words", found.type.type)
        assertEquals("生词本", found.spec.title["zh"])
    }

    @Test
    fun 客户端没注册这种书时显示暂不支持() = runBlocking {
        val repos = studyRoomRepositories()
        // DEFAULT 里有考纲（syllabus），但 B-1 没有注册它的插件（B-2 才做）。
        assertEquals(OpenBook.Unsupported, resolveBook(repos, studyRoomBooks(repos), "syllabus"))
    }

    @Test
    fun 配置里没有的bookId显示暂不支持() = runBlocking {
        val repos = studyRoomRepositories()
        assertEquals(OpenBook.Unsupported, resolveBook(repos, studyRoomBooks(repos), "no-such-book"))
    }

    @Test
    fun 后端配置取不到时退回内置默认书架() = runBlocking {
        val repos = studyRoomRepositories(configError = IllegalStateException("offline"))
        val found = assertIs<OpenBook.Found>(resolveBook(repos, studyRoomBooks(repos), "mistakes"))
        assertEquals("mistakes", found.spec.id)
    }

    @Test
    fun 后端只下发部分书时其他书不可达() = runBlocking {
        val config = StudyRoomConfig(StudyRoomConfig.DEFAULT.books.filter { it.id == "favorites" })
        val repos = studyRoomRepositories(config = config)
        assertIs<OpenBook.Found>(resolveBook(repos, studyRoomBooks(repos), "favorites"))
        assertEquals(OpenBook.Unsupported, resolveBook(repos, studyRoomBooks(repos), "words"))
    }
}
