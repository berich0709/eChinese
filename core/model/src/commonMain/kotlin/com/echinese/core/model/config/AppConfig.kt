package com.echinese.core.model.config

import com.echinese.core.model.LangCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * 服务端下发的应用配置。Tab 顺序、首页模块、可用语言、皮肤、最低版本都在这里，
 * 换国家、换运营位不需要发版。配置里出现客户端没注册的 id 就忽略。
 */
@Serializable
data class AppConfig(
    /**
     * 底部 Tab 的 type 与顺序。目标结构（产品设计 v1，docs/sop/19）是「学习 / 书房 / 探索 / 我的」；
     * 过渡期 speak / exam 仍在列表里，书房（studyroom）注册后排第二，阶段 B 结束时 Claude 删掉 speak / exam。
     * 未注册的 type 会被 planTabs 跳过。
     */
    val tabs: List<String> = listOf("learn", "studyroom", "speak", "explore", "exam", "me"),
    /**
     * 按学习目的调整 Tab 顺序（sop/16 §7.3）：键 = Purpose，值 = 该目的下的 Tab 顺序；没有该目的时用 [tabs]。
     * 例：职场把 speak 放第二、exam 放第四。
     */
    val tabsByPurpose: Map<String, List<String>> = mapOf(
        "work" to listOf("learn", "studyroom", "speak", "explore", "exam", "me"),
        "exam" to listOf("learn", "studyroom", "exam", "explore", "speak", "me"),
        "daily" to listOf("learn", "studyroom", "explore", "exam", "speak", "me"),
    ),
    /** AI 插槽开关与能力（产品设计 v1，docs/sop/19 第 08 节）；后端可按人群下发，默认开四个。 */
    val aiSlots: List<com.echinese.core.model.ai.AiSlotConfig> = listOf(
        com.echinese.core.model.ai.AiSlotConfig("step.after_answer", listOf("explain", "similar")),
        com.echinese.core.model.ai.AiSlotConfig("text.sentence", listOf("explain")),
        com.echinese.core.model.ai.AiSlotConfig("session.complete", listOf("summary")),
        com.echinese.core.model.ai.AiSlotConfig("notebook.item", listOf("explain", "similar")),
    ),
    /** 学习页首页模块；config 里 "slot": "top" 的放在 HUD 下方通栏，其余在底部并排。 */
    val homeModules: List<HomeModuleConfig> = listOf(
        // repos 学习首页只渲染这里列出的模块；daily_quest / review_due 是 v1 路径首页的模块（v1 合并时删除），
        // 「今天」卡已覆盖它们。「问老师」深链（需求池 18 一期）：support 为空时模块自己不渲染。
        HomeModuleConfig("ask_teacher"),
    ),
    val region: String = "id-ID",
    val uiLangs: List<LangCode> = listOf("id", "en", "zh"),
    val explainLangs: List<LangCode> = listOf("id", "en", "zh"),
    /** 语言在设置页的显示名（用该语言自己写）；列表里有、这里没有的语言用代码本身显示。 */
    val langNames: Map<LangCode, String> = mapOf("id" to "Bahasa Indonesia", "en" to "English", "zh" to "中文"),
    /**
     * 可选亮色皮肤（按设置页显示顺序）：景德青花、宋瓷霁青、暮山紫靛、暖宣纸墨、活力珊瑚橘。
     * 深色皮肤（dark）不在列表里，由深色模式开关切换（system / light / dark）。
     */
    val skins: List<String> = listOf("porcelain", "celadon", "indigo", "paper", "coral"),
    /** 默认皮肤（首次启动、未知 id 回退）：景德青花。 */
    val defaultSkin: String = "porcelain",
    /**
     * 服务端下发的皮肤定义（需求池 13）：id 与 [skins] 对应；客户端内置没有这个 id 时按 [SkinSpec.colors]
     * 生成 Tokens，解析失败回默认皮肤。内置皮肤（porcelain / celadon / indigo / paper / coral / dark）也可以在这里被覆盖。
     */
    val skinThemes: List<SkinSpec> = emptyList(),
    /** 联系老师 / 客服的渠道（需求池 18 一期：深链到 WhatsApp / LINE，不内置 IM）。都为空时不显示入口。 */
    val support: SupportContact = SupportContact(),
    val minVersionCode: Int = 1,
    /**
     * 选课表（docs/sop/24）：「HSK 级别/学习目的」→ 后端 courseId，键用 [CourseSlots.key]。没写的格子 = 这一格还没有课，
     * 客户端不默认、不退回别的格子。后端课程有了级别 / 目的字段后，这张表由后端查询代替。
     */
    val courseSlots: Map<String, String> = emptyMap(),
)

/** 选课表的键与本地配置解析（docs/sop/24）。 */
object CourseSlots {
    /** 例：key(3, "work") = "3/work"；目的先按 [com.echinese.core.model.study.Purpose.normalize] 归一。 */
    fun key(level: Int, purpose: String): String = "$level/${com.echinese.core.model.study.Purpose.normalize(purpose)}"

    /** 解析本地配置（local.properties 的 COURSE_SLOTS）：「1/exam=cr_a,2/exam=cr_b」。格式不对的项跳过。 */
    fun parse(spec: String): Map<String, String> = spec.split(',', ';')
        .mapNotNull { part ->
            val k = part.substringBefore('=', "").trim()
            val v = part.substringAfter('=', "").trim()
            if (k.isEmpty() || v.isEmpty() || '/' !in k) null else k to v
        }
        .toMap()
}

@Serializable
data class HomeModuleConfig(val type: String, val config: JsonObject = JsonObject(emptyMap()))

/**
 * 一套皮肤的颜色（需求池 13）。[colors] 键 = Palette 字段名（brand / brandDark / brandSoft / brandInk / gold …），
 * 值 = `#RRGGBB` 或 `#AARRGGBB`；没给的字段沿用默认皮肤。
 */
@Serializable
data class SkinSpec(
    val id: String,
    /** 设置页显示名（服务端给，已本地化）；空时显示 id。内置皮肤仍用文案键 profile.skin.<id>。 */
    val name: String = "",
    val colors: Map<String, String> = emptyMap(),
)

/** 联系渠道：国际区号写全的号码（WhatsApp，如 +62812…）、LINE 官方账号 id、邮箱。 */
@Serializable
data class SupportContact(
    val whatsapp: String? = null,
    val line: String? = null,
    val email: String? = null,
    /** 隐私政策、用户协议的网页地址（设置 → 关于与帮助）；为空时不显示那一行。 */
    val privacyUrl: String? = null,
    val termsUrl: String? = null,
) {
    val any: Boolean get() = !whatsapp.isNullOrBlank() || !line.isNullOrBlank() || !email.isNullOrBlank()
}

/** 服务端下发的一种语言的界面文案（需求池 14）。[version] 用于 knownVersion / 304。 */
@Serializable
data class StringBundle(val lang: LangCode, val version: Int = 0, val entries: Map<String, String> = emptyMap())

/** 客户端能力声明：随每次内容请求上报，后台据此过滤或降级内容。 */
@Serializable
data class Capabilities(
    val appVersionCode: Int,
    val steps: Map<String, Int>,
    val stems: List<String>,
    val rules: List<String>,
    val nodes: List<String>,
    val layouts: List<String>,
)
