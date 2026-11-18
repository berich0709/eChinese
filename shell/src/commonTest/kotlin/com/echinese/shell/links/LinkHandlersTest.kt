package com.echinese.shell.links

import com.echinese.core.model.route.Route
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkHandlersTest {
    private val router = LinkRouter(builtInLinkHandlers())

    @Test
    fun `join 支持两种前缀并统一班级码大小写`() {
        assertEquals(Route.JoinClassRoute("HSK4A"), router.route("echinese://join/hsk4a"))
        assertEquals(Route.JoinClassRoute("HSK4A"), router.route("https://echinese.app/join/ hsk4a "))
        assertEquals(Route.JoinClassRoute("HSK4A"), router.route("echinese://join/hsk4a?from=qr"))
    }

    @Test
    fun `redeem 支持两种前缀并统一兑换码大小写`() {
        assertEquals(Route.RedeemRoute("WELCOME20"), router.route("echinese://redeem/welcome20"))
        assertEquals(Route.RedeemRoute("WELCOME20"), router.route("https://echinese.app/redeem/ welcome20 "))
        assertEquals(Route.RedeemRoute("WELCOME20"), router.route("https://echinese.app/redeem/welcome20?src=poster"))
    }

    @Test
    fun `course 支持两种前缀并保留 ID 大小写`() {
        assertEquals(Route.CourseRoute("hsk4"), router.route("echinese://course/hsk4"))
        assertEquals(Route.CourseRoute("Hsk4"), router.route("https://echinese.app/course/Hsk4"))
        assertEquals(Route.CourseRoute("hsk4"), router.route("echinese://course/hsk4?ref=home"))
    }

    @Test
    fun `lesson 支持两种前缀并解析三段 ID`() {
        assertEquals(
            Route.LessonRoute("hsk4", "u3", "ls-u3l1"),
            router.route("echinese://lesson/hsk4/u3/ls-u3l1"),
        )
        assertEquals(
            Route.LessonRoute("Hsk4", "U3", "LS-U3L1"),
            router.route("https://echinese.app/lesson/Hsk4/U3/LS-U3L1?from=class"),
        )
    }

    @Test
    fun `paper 支持两种前缀且缺省为考试模式`() {
        assertEquals(Route.PaperRoute("pp-1"), router.route("echinese://paper/pp-1"))
        assertEquals(Route.PaperRoute("pp-1", "exam"), router.route("https://echinese.app/paper/pp-1"))
    }

    @Test
    fun `paper 的 mode 查询参数进入 Route`() {
        assertEquals(Route.PaperRoute("pp-1", "practice"), router.route("echinese://paper/pp-1?mode=practice"))
        assertEquals(
            Route.PaperRoute("pp-1", "practice"),
            router.route("https://echinese.app/paper/pp-1?from=qr&mode=practice"),
        )
        assertEquals(Route.PaperRoute("pp-1", "exam"), router.route("echinese://paper/pp-1?mode=exam&x=1"))
        assertEquals(Route.PaperRoute("pp-1", "practice"), router.route("echinese://paper/pp-1?mode=practice#top"))
        // mode 为空时按缺省处理
        assertEquals(Route.PaperRoute("pp-1"), router.route("echinese://paper/pp-1?mode="))
    }

    @Test
    fun `assignment 支持两种前缀并保留 ID 大小写`() {
        assertEquals(Route.AssignmentRoute("hw-1"), router.route("echinese://assignment/hw-1"))
        assertEquals(Route.AssignmentRoute("HW-1"), router.route("https://echinese.app/assignment/HW-1?from=class"))
    }

    @Test
    fun `前缀与路径关键字不区分大小写`() {
        assertEquals(Route.JoinClassRoute("ABC"), router.route("ECHINESE://JOIN/abc"))
        assertEquals(Route.RedeemRoute("ABC"), router.route("HTTPS://ECHINESE.APP/REDEEM/abc"))
        assertEquals(Route.CourseRoute("Hsk4"), router.route("https://Echinese.App/Course/Hsk4"))
        assertEquals(
            Route.LessonRoute("c", "n", "l"),
            router.route("eChinese://Lesson/c/n/l"),
        )
    }

    @Test
    fun `多余斜杠不影响路径解析`() {
        assertEquals(Route.JoinClassRoute("ABC"), router.route("echinese:////join//abc/"))
        assertEquals(Route.RedeemRoute("ABC"), router.route("https://echinese.app//redeem//abc//"))
        assertEquals(Route.CourseRoute("c1"), router.route("  echinese:///course//c1/  "))
        assertEquals(
            Route.LessonRoute("c1", "n1", "l1"),
            router.route("https://echinese.app//lesson//c1//n1//l1/"),
        )
        assertEquals(Route.PaperRoute("p1"), router.route("https://echinese.app/paper//p1//?mode="))
        assertEquals(Route.AssignmentRoute("a1"), router.route("echinese:///assignment//a1/"))
    }

    @Test
    fun `非法链接返回 null`() {
        val invalid = listOf(
            "",
            "   ",
            "echinese://",
            "https://echinese.app",
            "https://echinese.app/",
            "https://example.com/join/ABC",
            "https://echinese.app.evil.com/join/ABC",
            "http://echinese.app/join/ABC",
            "echinese:/join/ABC",
            "join/ABC",
            "course/hsk4",
            "echinese://unknown/ABC",
            "https://echinese.app/unknown/ABC",
            "echinese://join",
            "echinese://join/",
            "echinese://join/ABC/extra",
            "echinese://course",
            "echinese://course/ABC/extra",
            "echinese://lesson/course/node",
            "echinese://lesson/course/node/lesson/extra",
            "echinese://paper",
            "echinese://assignment",
            "echinese://?mode=practice",
            "https://echinese.app/?mode=practice",
        )
        for (uri in invalid) {
            assertNull(router.route(uri), "不应解析：$uri")
        }
    }
}
