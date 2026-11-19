package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiScenario

/** 情景对话的一个脚本回合：[goal] 是 1 起的目标序号，回复以 `[goal:N]` 开头（界面据此打勾）。 */
internal data class ScenarioTurn(val goal: Int, val text: LocalizedText)

internal data class ScenarioScript(
    val scenario: AiScenario,
    val turns: List<ScenarioTurn>,
    val wrapUp: LocalizedText,
) {
    /**
     * 用户第 N 句 → 脚本第 N 个回合（历史里用户消息的条数，包含本轮）。
     * 用户句子有常见错误时先返回纠正，界面先显示纠正气泡，再拼接回复。
     */
    fun reply(history: List<AiMessage>, userText: String, lang: LangCode): ScenarioReply {
        val userTurns = history.count { it.role == AiRole.User }
        val index = (userTurns - 1).coerceAtLeast(0)
        val turn = turns.getOrNull(index)
        val text = turn?.text?.get(lang) ?: wrapUp.get(lang)
        val marker = turn?.goal?.takeIf { it > 0 }?.let { "[goal:$it] " }.orEmpty()
        return ScenarioReply(
            correction = detectCorrection(userText, lang),
            text = fitReply(marker + text),
        )
    }
}

internal data class ScenarioReply(val correction: AiCorrection?, val text: String)

/**
 * 演示课程的两个情景：u1 自我介绍（AI 扮新同学）、u2 在饭馆（AI 扮服务员）。
 * opening 是 AI 的第一句（界面从 [AiScenario.opening] 显示），reply 不重复发。
 */
internal object ScenarioScripts {
    private val wrapUp = localized(
        id = "Kita sudah selesai! 我们练完了！Wǒmen liàn wán le! Mau coba lagi? 想再来一次吗？Xiǎng zài lái yí cì ma?",
        en = "We're done! 我们练完了！Wǒmen liàn wán le! Try again? 想再来一次吗？Xiǎng zài lái yí cì ma?",
        zh = "我们练完了！Wǒmen liàn wán le! 想再来一次吗？Xiǎng zài lái yí cì ma?",
    )

    val u1 = ScenarioScript(
        scenario = AiScenario(
            id = "u1",
            title = localized("Perkenalan", "Introducing yourself", "自我介绍"),
            aiRole = localized("Teman baru", "New classmate", "新同学"),
            userRole = localized("Murid", "Student", "学生"),
            goals = listOf(
                localized("Sebutkan namamu", "Say your name", "说出你的名字"),
                localized("Sebutkan asal negaramu", "Say which country you are from", "说出你的国家"),
            ),
            opening = "你好！我叫林安，是新同学。Nǐ hǎo! Wǒ jiào Lín Ān, shì xīn tóngxué. 你叫什么名字？Nǐ jiào shénme míngzi?",
            hskLevel = "HSK 1",
            unitId = "u1",
        ),
        turns = listOf(
            ScenarioTurn(
                goal = 1,
                text = localized(
                    id = "Senang bertemu! 认识你很高兴！Rènshi nǐ hěn gāoxìng! Kamu dari negara mana? 你是哪国人？Nǐ shì nǎ guó rén?",
                    en = "Nice to meet you! 认识你很高兴！Rènshi nǐ hěn gāoxìng! Where are you from? 你是哪国人？Nǐ shì nǎ guó rén?",
                    zh = "认识你很高兴！Rènshi nǐ hěn gāoxìng! 你是哪国人？Nǐ shì nǎ guó rén?",
                ),
            ),
            ScenarioTurn(
                goal = 2,
                text = localized(
                    id = "Aku juga! 我也是！Wǒ yě shì! Kita berteman, ya. 我们做朋友吧。Wǒmen zuò péngyou ba.",
                    en = "Me too! 我也是！Wǒ yě shì! Let's be friends. 我们做朋友吧。Wǒmen zuò péngyou ba.",
                    zh = "我也是！Wǒ yě shì! 我们做朋友吧。Wǒmen zuò péngyou ba.",
                ),
            ),
        ),
        wrapUp = wrapUp,
    )

    val u2 = ScenarioScript(
        scenario = AiScenario(
            id = "u2",
            title = localized("Di restoran", "At the restaurant", "在饭馆"),
            aiRole = localized("Pelayan", "Waiter", "服务员"),
            userRole = localized("Pelanggan", "Customer", "顾客"),
            goals = listOf(
                localized("Pesan satu hidangan", "Order a dish", "点一份菜"),
                localized("Minta secangkir teh", "Ask for a cup of tea", "要一杯茶"),
                localized("Tanyakan harganya", "Ask the price", "问价格"),
            ),
            opening = "欢迎光临！这是菜单。Huānyíng guānglín! Zhè shì càidān. 您想吃什么？Nín xiǎng chī shénme?",
            hskLevel = "HSK 1",
            unitId = "u2",
        ),
        turns = listOf(
            ScenarioTurn(
                goal = 1,
                text = localized(
                    id = "Baik, satu porsi mi. 好的，一份面条。Hǎo de, yí fèn miàntiáo. Mau minum apa? 您想喝点什么？Nín xiǎng hē diǎn shénme?",
                    en = "One bowl of noodles! 好的，一份面条。Hǎo de, yí fèn miàntiáo. Anything to drink? 您想喝点什么？Nín xiǎng hē diǎn shénme?",
                    zh = "好的，一份面条。Hǎo de, yí fèn miàntiáo. 您想喝点什么？Nín xiǎng hē diǎn shénme?",
                ),
            ),
            ScenarioTurn(
                goal = 2,
                text = localized(
                    id = "Satu cangkir teh. 好的，一杯茶。Hǎo de, yì bēi chá. Mau tanya harganya? 您想问价格吗？Nín xiǎng wèn jiàgé ma?",
                    en = "One cup of tea. 好的，一杯茶。Hǎo de, yì bēi chá. Ask me the price! 您想问价格吗？Nín xiǎng wèn jiàgé ma?",
                    zh = "好的，一杯茶。Hǎo de, yì bēi chá. 您想问价格吗？Nín xiǎng wèn jiàgé ma?",
                ),
            ),
            ScenarioTurn(
                goal = 3,
                text = localized(
                    id = "58 yuan. 一共五十八块。Yígòng wǔshíbā kuài. Terima kasih! 谢谢，欢迎再来！Xièxie, huānyíng zàilái!",
                    en = "58 yuan. 一共五十八块。Yígòng wǔshíbā kuài. Thank you, come again! 谢谢，欢迎再来！Xièxie, huānyíng zàilái!",
                    zh = "一共五十八块。Yígòng wǔshíbā kuài. 谢谢，欢迎再来！Xièxie, huānyíng zàilái!",
                ),
            ),
        ),
        wrapUp = wrapUp,
    )

    val all: List<ScenarioScript> = listOf(u1, u2)

    fun scenarios(): List<AiScenario> = all.map { it.scenario }

    fun byId(id: String): ScenarioScript? = all.firstOrNull { it.scenario.id == id }
}
