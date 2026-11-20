package com.echinese.core.model.config

import com.echinese.core.model.LangCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 服务端下发的应用配置。Tab 顺序、首页模块、可用语言、皮肤、最低版本都在这里，
 * 换国家、换运营位不需要发版。配置里出现客户端没注册的 id 就忽略。
 */
@Serializable
data class AppConfig(
    /**
     * 底部 Tab 的 type 与顺序。默认「学习 / AI 老师 / 考试 / 班级 / 我的」：
     * 班级只对机构学员可见（由 TabEntry.visible 过滤），练习不再作为 Tab（内容已归位到学习、考试、我的）。
     */
    val tabs: List<String> = listOf("learn", "ai", "exam", "class", "me"),
    /** 学习页首页模块；config 里 "slot": "top" 的放在 HUD 下方通栏（AI 今日建议），其余在底部并排。 */
    val homeModules: List<HomeModuleConfig> = listOf(
        HomeModuleConfig("ai_advice", JsonObject(mapOf("slot" to JsonPrimitive("top")))),
        HomeModuleConfig("daily_quest"),
        HomeModuleConfig("review_due"),
    ),
    val region: String = "id-ID",
    val uiLangs: List<LangCode> = listOf("id", "en", "zh"),
    val explainLangs: List<LangCode> = listOf("id", "en", "zh"),
    val skins: List<String> = listOf("jade", "sky", "batik"),
    val defaultSkin: String = "jade",
    val minVersionCode: Int = 1,
)

@Serializable
data class HomeModuleConfig(val type: String, val config: JsonObject = JsonObject(emptyMap()))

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
