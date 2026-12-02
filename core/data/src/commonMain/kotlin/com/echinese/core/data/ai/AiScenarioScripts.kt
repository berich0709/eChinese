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
 * 演示课程按 sop/21 第 03 节分六个大类：自我介绍、餐饮、购物、出行、家庭日常、职场沟通（u1–u6）。
 * opening 是 AI 的第一句（界面从 [AiScenario.opening] 显示），reply 不重复发；每个脚本的回合数等于目标数。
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
            category = "self_intro",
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
            category = "food",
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

    val u3 = ScenarioScript(
        scenario = AiScenario(
            id = "u3",
            title = localized("Di toko", "At the shop", "在商店"),
            aiRole = localized("Penjual", "Shop assistant", "店员"),
            userRole = localized("Pembeli", "Customer", "顾客"),
            goals = listOf(
                localized("Tanya harganya", "Ask the price", "问价格"),
                localized("Pilih warna", "Choose a colour", "选颜色"),
            ),
            opening = "欢迎！你想买什么？Huānyíng! Nǐ xiǎng mǎi shénme?",
            hskLevel = "HSK 1",
            unitId = "u3",
            category = "shopping",
        ),
        turns = listOf(
            ScenarioTurn(
                goal = 1,
                text = localized(
                    id = "Kemeja ini 80 yuan. 这件衬衫八十块。Zhè jiàn chènshān bāshí kuài. Mau warna apa? 你要什么颜色？Nǐ yào shénme yánsè?",
                    en = "This shirt is 80 yuan. 这件衬衫八十块。Zhè jiàn chènshān bāshí kuài. What colour? 你要什么颜色？Nǐ yào shénme yánsè?",
                    zh = "这件衬衫八十块。Zhè jiàn chènshān bāshí kuài. 你要什么颜色？Nǐ yào shénme yánsè?",
                ),
            ),
            ScenarioTurn(
                goal = 2,
                text = localized(
                    id = "Biru, ini dia. 蓝色的，给你。Lánsè de, gěi nǐ. Terima kasih! 谢谢！Xièxie!",
                    en = "Blue, here you go. 蓝色的，给你。Lánsè de, gěi nǐ. Thank you! 谢谢！Xièxie!",
                    zh = "蓝色的，给你。Lánsè de, gěi nǐ. 谢谢！Xièxie!",
                ),
            ),
        ),
        wrapUp = wrapUp,
    )

    val u4 = ScenarioScript(
        scenario = AiScenario(
            id = "u4",
            title = localized("Menanyakan arah", "Asking the way", "问路"),
            aiRole = localized("Orang lokal", "Local", "路人"),
            userRole = localized("Turis", "Tourist", "游客"),
            goals = listOf(
                localized("Tanya stasiun", "Ask for the station", "问车站在哪"),
                localized("Ucapkan terima kasih", "Say thanks", "道谢"),
            ),
            opening = "你好，需要帮忙吗？Nǐ hǎo, xūyào bāngmáng ma?",
            hskLevel = "HSK 2",
            unitId = "u4",
            category = "transport",
        ),
        turns = listOf(
            ScenarioTurn(
                goal = 1,
                text = localized(
                    id = "Jalan terus, stasiun di kanan. 一直往前走，车站在右边。Yìzhí wǎng qián zǒu, chēzhàn zài yòubiān.",
                    en = "Go straight, the station is on the right. 一直往前走，车站在右边。Yìzhí wǎng qián zǒu, chēzhàn zài yòubiān.",
                    zh = "一直往前走，车站在右边。Yìzhí wǎng qián zǒu, chēzhàn zài yòubiān.",
                ),
            ),
            ScenarioTurn(
                goal = 2,
                text = localized(
                    id = "Sama-sama, hati-hati di jalan! 不客气，路上小心！Bú kèqi, lùshang xiǎoxīn!",
                    en = "You're welcome, take care! 不客气，路上小心！Bú kèqi, lùshang xiǎoxīn!",
                    zh = "不客气，路上小心！Bú kèqi, lùshang xiǎoxīn!",
                ),
            ),
        ),
        wrapUp = wrapUp,
    )

    val u5 = ScenarioScript(
        scenario = AiScenario(
            id = "u5",
            title = localized("Di rumah", "At home", "在家里"),
            aiRole = localized("Ibu", "Mother", "妈妈"),
            userRole = localized("Anak", "Child", "孩子"),
            goals = listOf(
                localized("Sebutkan anggota keluarga", "Name your family", "说说家人"),
                localized("Tanya pekerjaan", "Ask about work", "问工作"),
            ),
            opening = "回来啦！今天学校怎么样？Huílái la! Jīntiān xuéxiào zěnmeyàng?",
            hskLevel = "HSK 2",
            unitId = "u5",
            category = "family",
        ),
        turns = listOf(
            ScenarioTurn(
                goal = 1,
                text = localized(
                    id = "Bagus. Ayahmu bekerja di mana? 很好。你爸爸在哪里工作？Hěn hǎo. Nǐ bàba zài nǎlǐ gōngzuò?",
                    en = "Great. Where does your father work? 很好。你爸爸在哪里工作？Hěn hǎo. Nǐ bàba zài nǎlǐ gōngzuò?",
                    zh = "很好。你爸爸在哪里工作？Hěn hǎo. Nǐ bàba zài nǎlǐ gōngzuò?",
                ),
            ),
            ScenarioTurn(
                goal = 2,
                text = localized(
                    id = "Dokter. Kalau kamu? 他是医生。你呢？Tā shì yīshēng. Nǐ ne?",
                    en = "He's a doctor. What about you? 他是医生。你呢？Tā shì yīshēng. Nǐ ne?",
                    zh = "他是医生。你呢？Tā shì yīshēng. Nǐ ne?",
                ),
            ),
        ),
        wrapUp = wrapUp,
    )

    val u6 = ScenarioScript(
        scenario = AiScenario(
            id = "u6",
            title = localized("Di kantor", "At the office", "在办公室"),
            aiRole = localized("Rekan kerja", "Colleague", "同事"),
            userRole = localized("Karyawan baru", "New colleague", "新同事"),
            goals = listOf(
                localized("Perkenalkan diri", "Introduce yourself", "自我介绍"),
                localized("Tanya nama rekan", "Ask a colleague's name", "问同事名字"),
            ),
            opening = "早上好！你是新来的同事吗？Zǎoshang hǎo! Nǐ shì xīn lái de tóngshì ma?",
            hskLevel = "HSK 3",
            unitId = "u6",
            category = "work",
        ),
        turns = listOf(
            ScenarioTurn(
                goal = 1,
                text = localized(
                    id = "Selamat bergabung! Saya Manajer Wang. 欢迎加入！我是王经理。Huānyíng jiārù! Wǒ shì Wáng jīnglǐ.",
                    en = "Welcome aboard! I'm Manager Wang. 欢迎加入！我是王经理。Huānyíng jiārù! Wǒ shì Wáng jīnglǐ.",
                    zh = "欢迎加入！我是王经理。Huānyíng jiārù! Wǒ shì Wáng jīnglǐ.",
                ),
            ),
            ScenarioTurn(
                goal = 2,
                text = localized(
                    id = "Senang berkenalan. Ini meja kerjamu. 很高兴认识你。这是你的工位。Hěn gāoxìng rènshi nǐ. Zhè shì nǐ de gōngwèi.",
                    en = "Nice to meet you. This is your desk. 很高兴认识你。这是你的工位。Hěn gāoxìng rènshi nǐ. Zhè shì nǐ de gōngwèi.",
                    zh = "很高兴认识你。这是你的工位。Hěn gāoxìng rènshi nǐ. Zhè shì nǐ de gōngwèi.",
                ),
            ),
        ),
        wrapUp = wrapUp,
    )

    val all: List<ScenarioScript> = listOf(u1, u2, u3, u4, u5, u6)

    fun scenarios(): List<AiScenario> = all.map { it.scenario }

    fun byId(id: String): ScenarioScript? = all.firstOrNull { it.scenario.id == id }
}
