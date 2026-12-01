package com.echinese.core.model.explore

import com.echinese.core.model.LocalizedText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 探索的内容流（产品设计 v1，docs/sop/19 第 06 节）：老师视频、阅读、文化、考试资讯；以后教师社区的帖子也进这里。
 * 由后端编排下发；未就绪前用 [ExploreFeed.DEFAULT]。不计分、不影响课程进度。
 */
@Serializable
enum class ExploreKind {
    @SerialName("video") Video,
    @SerialName("reading") Reading,
    @SerialName("culture") Culture,
    @SerialName("exam") ExamNews,
}

/**
 * 一条内容。[purposes] 为空表示所有目的都推荐；[schedulable] 为 true 的视频课可以「加入课程表」（选修课，C 阶段后续卡）。
 * [body] 是阅读 / 文化 / 资讯的正文（段落），视频的简介；[mediaUrl] 视频地址（客户端播放器接入前只显示封面）。
 */
@Serializable
data class ExploreItem(
    val id: String,
    val kind: ExploreKind,
    val title: LocalizedText,
    val author: LocalizedText = LocalizedText.Empty,
    val minutes: Int = 0,
    val body: List<LocalizedText> = emptyList(),
    val mediaUrl: String? = null,
    val purposes: List<String> = emptyList(),
    val minLevel: Int = 0,
    val maxLevel: Int = 9,
    val schedulable: Boolean = false,
)

@Serializable
data class ExploreFeed(val items: List<ExploreItem> = emptyList()) {
    fun itemsFor(purpose: String, level: Int, kind: ExploreKind? = null): List<ExploreItem> =
        items.filter { (it.purposes.isEmpty() || purpose in it.purposes) && level in it.minLevel..it.maxLevel && (kind == null || it.kind == kind) }

    companion object {
        private fun t(id: String, en: String, zh: String) = LocalizedText(mapOf("id" to id, "en" to en, "zh" to zh))
        /** 内置示例内容（后端未就绪时的兜底 / 演示）。 */
        val DEFAULT = ExploreFeed(
            listOf(
                ExploreItem("v-le", ExploreKind.Video, t("Kapan memakai 「了」?", "When to use 了?", "「了」到底什么时候用？"), t("Guru Zhang", "Teacher Zhang", "张老师"), 6,
                    body = listOf(t("Video singkat tentang tiga pemakaian 了.", "A short video on the three uses of 了.", "用 6 分钟讲清「了」的三种用法。")), minLevel = 2, schedulable = true),
                ExploreItem("v-meeting", ExploreKind.Video, t("30 kalimat untuk rapat", "30 phrases for meetings", "开会常用 30 句"), t("Guru Li", "Teacher Li", "李老师"), 8,
                    body = listOf(t("Ungkapan penting saat rapat kantor.", "Key phrases for office meetings.", "开会时最常用的说法。")), purposes = listOf("work"), schedulable = true),
                ExploreItem("c-table", ExploreKind.Culture, t("5 aturan makan orang Tionghoa", "5 dining customs in China", "中国人吃饭时的 5 个规矩"), t("Redaksi", "Editors", "编辑部"), 3,
                    body = listOf(t("Jangan menancapkan sumpit di nasi.", "Don't stand chopsticks in rice.", "筷子不要插在米饭上。"), t("Tuan rumah biasanya memesan.", "The host usually orders.", "一般由主人点菜。"))),
                ExploreItem("r-tones", ExploreKind.Reading, t("20 nada yang sering salah", "20 tones Indonesians often miss", "印尼人最容易读错的 20 个声调"), t("Redaksi", "Editors", "编辑部"), 3,
                    body = listOf(t("Nada ketiga sering dibaca terlalu tinggi.", "The third tone is often read too high.", "第三声常常读得太高。"))),
                ExploreItem("e-dates", ExploreKind.ExamNews, t("Jadwal ujian HSK 2027", "HSK 2027 test dates", "2027 年 HSK 考试时间"), t("Redaksi", "Editors", "编辑部"), 2,
                    body = listOf(t("Pendaftaran dibuka dua bulan sebelum ujian.", "Registration opens two months before.", "考前两个月开放报名。")), purposes = listOf("exam")),
            ),
        )
    }
}
