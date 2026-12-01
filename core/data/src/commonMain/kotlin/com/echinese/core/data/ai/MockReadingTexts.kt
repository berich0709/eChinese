package com.echinese.core.data.ai

import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.ai.AiTextQuestion
import com.echinese.core.model.ai.AiTextSentence

/**
 * 内置的三篇精选课文（HSK 1 / 3 / 5）：中文固定，拼音逐句给出，翻译按 context.lang 取三语之一。
 * [words] 是课文用词表，knownWordCount 用它和用户学过的词做交集；[newWords] 最多 2 个。
 * 第一篇 [featured] 也是离线 / AI 不可用时的兜底课文。
 */
object MockReadingTexts {
    /** 精选课文（Mock 的第一篇），按讲解语言给翻译，并按 knownWords 算用过的词数。 */
    fun featured(lang: LangCode, knownWords: List<String> = emptyList()): AiText = textAt(0, lang, knownWords)

    /** 指定级别的内置课文（演示 / 截图测试用；级别按最近的一档取）。 */
    fun forLevel(level: Int, lang: LangCode, knownWords: List<String> = emptyList()): AiText =
        textAt(nearestIndex(level), lang, knownWords)

    /** 级别最接近的一篇：HSK 1 / 3 / 5 三档，同距离时取较低的一档。 */
    internal fun nearestIndex(level: Int): Int =
        samples.indices.minByOrNull { kotlin.math.abs(samples[it].level - level) } ?: 0

    /** 第 index 篇（按篇数取模，支持「换一篇」循环）；knownWordCount = 用词表与 knownWords 的交集大小。 */
    internal fun textAt(index: Int, lang: LangCode, knownWords: List<String>): AiText {
        val count = samples.size
        val sample = samples[((index % count) + count) % count]
        val known = knownWords.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        return AiText(
            id = sample.id,
            title = sample.title,
            sentences = sample.sentences.map { it.toSentence(lang.asAiLang()) },
            newWords = sample.newWords,
            questions = sample.questions,
            knownWordCount = sample.words.count { it in known },
        )
    }

    internal val samples: List<ReadingSample> = listOf(
        ReadingSample(
            id = "reading-hsk1-day",
            level = 1,
            title = "我叫安妮",
            sentences = listOf(
                ReadingSentence(
                    "你好！我叫安妮，我是印尼人。",
                    "Nǐ hǎo! Wǒ jiào Ānní, wǒ shì Yìnní rén.",
                    localized(
                        "Halo! Namaku Annie, aku orang Indonesia.",
                        "Hello! My name is Annie, I'm Indonesian.",
                        "你好！我叫安妮，我是印尼人。",
                    ),
                ),
                ReadingSentence(
                    "我在北京学习中文。",
                    "Wǒ zài Běijīng xuéxí Zhōngwén.",
                    localized("Aku belajar bahasa Mandarin di Beijing.", "I study Chinese in Beijing.", "我在北京学中文。"),
                ),
                ReadingSentence(
                    "我每天七点起床，八点去学校。",
                    "Wǒ měi tiān qī diǎn qǐchuáng, bā diǎn qù xuéxiào.",
                    localized(
                        "Setiap hari aku bangun jam tujuh dan pergi ke sekolah jam delapan.",
                        "I get up at seven and go to school at eight every day.",
                        "我每天七点起床，八点去学校。",
                    ),
                ),
                ReadingSentence(
                    "我喜欢喝茶，也喜欢吃中国菜。",
                    "Wǒ xǐhuan hē chá, yě xǐhuan chī Zhōngguó cài.",
                    localized(
                        "Aku suka minum teh dan juga suka makan masakan Tionghoa.",
                        "I like drinking tea and eating Chinese food.",
                        "我喜欢喝茶，也喜欢吃中国菜。",
                    ),
                ),
                ReadingSentence(
                    "周末我和朋友一起去公园。",
                    "Zhōumò wǒ hé péngyou yìqǐ qù gōngyuán.",
                    localized(
                        "Akhir pekan aku pergi ke taman bersama teman-temanku.",
                        "On weekends I go to the park with my friends.",
                        "周末我和朋友一起去公园。",
                    ),
                ),
            ),
            newWords = listOf("起床", "公园"),
            words = listOf(
                "你好", "我", "叫", "安妮", "是", "印尼人", "在", "北京", "学习", "中文",
                "每天", "七点", "起床", "八点", "去", "学校", "喜欢", "喝", "茶", "也",
                "吃", "中国", "菜", "周末", "和", "朋友", "一起", "公园",
            ),
            questions = listOf(
                AiTextQuestion("安妮是哪国人？", listOf("印尼人", "中国人", "北京人"), 0),
                AiTextQuestion("安妮每天几点起床？", listOf("六点", "七点", "八点"), 1),
            ),
        ),
        ReadingSample(
            id = "reading-hsk3-meal",
            level = 3,
            title = "安妮的第一顿中国饭",
            sentences = listOf(
                ReadingSentence(
                    "安妮第一次去中国饭馆。",
                    "Ānní dì yī cì qù Zhōngguó fànguǎn.",
                    localized(
                        "Annie pergi ke restoran Tionghoa untuk pertama kalinya.",
                        "Annie went to a Chinese restaurant for the first time.",
                        "安妮第一次去中国饭馆。",
                    ),
                ),
                ReadingSentence(
                    "服务员问她要点什么，她看了看菜单，说：「我要一份炒饭，不要太辣。」",
                    "Fúwùyuán wèn tā yào diǎn shénme, tā kàn le kàn càidān, shuō: 「Wǒ yào yí fèn chǎofàn, bú yào tài là.」",
                    localized(
                        "Pelayan bertanya mau pesan apa. Dia melihat menu lalu berkata, \"Saya mau satu porsi nasi goreng, jangan terlalu pedas.\"",
                        "The waiter asked what she would like. She looked at the menu and said, \"I'd like a portion of fried rice, not too spicy.\"",
                        "服务员问她要点什么，她看了看菜单，说：「我要一份炒饭，不要太辣。」",
                    ),
                ),
                ReadingSentence(
                    "菜很快就来了，又好吃又便宜。",
                    "Cài hěn kuài jiù lái le, yòu hǎochī yòu piányi.",
                    localized(
                        "Makanannya cepat datang, enak, dan murah.",
                        "The food came quickly and was tasty and cheap.",
                        "菜很快就来了，又好吃又便宜。",
                    ),
                ),
                ReadingSentence(
                    "安妮吃得很开心。",
                    "Ānní chī de hěn kāixīn.",
                    localized("Annie makan dengan sangat senang.", "Annie ate happily.", "安妮吃得很开心。"),
                ),
            ),
            newWords = listOf("菜单", "便宜"),
            words = listOf(
                "安妮", "第一次", "去", "中国", "饭馆", "服务员", "问", "她", "要点", "什么",
                "看", "菜单", "说", "我", "一份", "炒饭", "不要", "太", "辣", "菜",
                "很快", "就", "来", "又", "好吃", "便宜", "开心", "吃",
            ),
            questions = listOf(
                AiTextQuestion("安妮点了什么？", listOf("炒饭", "面条", "饺子"), 0),
                AiTextQuestion("这顿饭怎么样？", listOf("又贵又难吃", "又好吃又便宜", "太辣了"), 1),
                AiTextQuestion("安妮第一次去哪儿吃饭？", listOf("中国饭馆", "学校食堂", "朋友家"), 0),
            ),
        ),
        ReadingSample(
            id = "reading-hsk5-pay",
            level = 5,
            title = "手机支付",
            sentences = listOf(
                ReadingSentence(
                    "在中国，越来越多的人用手机付钱。",
                    "Zài Zhōngguó, yuè lái yuè duō de rén yòng shǒujī fù qián.",
                    localized(
                        "Di Tiongkok, semakin banyak orang membayar dengan ponsel.",
                        "In China, more and more people pay with their phones.",
                        "在中国，越来越多的人用手机付钱。",
                    ),
                ),
                ReadingSentence(
                    "去商店买东西的时候，只要拿出手机扫一下二维码，就可以付款。",
                    "Qù shāngdiàn mǎi dōngxi de shíhou, zhǐyào ná chū shǒujī sǎo yíxià èrwéimǎ, jiù kěyǐ fùkuǎn.",
                    localized(
                        "Saat berbelanja di toko, cukup keluarkan ponsel dan pindai kode QR untuk membayar.",
                        "When shopping in a store, you just take out your phone and scan a QR code to pay.",
                        "去商店买东西的时候，只要拿出手机扫一下二维码，就可以付款。",
                    ),
                ),
                ReadingSentence(
                    "手机支付不但方便，而且很快，所以连卖菜的老人也在用。",
                    "Shǒujī zhīfù búdàn fāngbiàn, érqiě hěn kuài, suǒyǐ lián mài cài de lǎorén yě zài yòng.",
                    localized(
                        "Pembayaran lewat ponsel tidak hanya praktis, tetapi juga cepat, jadi orang tua yang berjualan sayur pun memakainya.",
                        "Mobile payment is not only convenient but also fast, so even elderly vegetable sellers use it.",
                        "手机支付不但方便，而且很快，所以连卖菜的老人也在用。",
                    ),
                ),
                ReadingSentence(
                    "不过，出门前最好确认手机有电，不然就麻烦了。",
                    "Búguò, chūmén qián zuìhǎo quèrèn shǒujī yǒu diàn, bùrán jiù máfan le.",
                    localized(
                        "Namun, sebelum keluar rumah sebaiknya pastikan ponselmu ada baterai, kalau tidak akan merepotkan.",
                        "But before going out, make sure your phone has battery; otherwise it will be a hassle.",
                        "不过，出门前最好确认手机有电，不然就麻烦了。",
                    ),
                ),
            ),
            newWords = listOf("二维码", "支付"),
            words = listOf(
                "在中国", "越来越", "人", "用", "手机", "付钱", "去", "商店", "买东西", "时候",
                "只要", "拿出", "扫", "二维码", "付款", "支付", "不但", "方便", "而且", "很快",
                "所以", "连", "卖菜", "老人", "也", "在", "不过", "出门", "前", "最好",
                "确认", "有电", "不然", "麻烦",
            ),
            questions = listOf(
                AiTextQuestion("在中国，人们用什么付钱？", listOf("现金", "手机", "银行卡"), 1),
                AiTextQuestion("手机支付有什么好处？", listOf("又方便又快", "可以打折", "不用排队"), 0),
                AiTextQuestion("出门前要确认什么？", listOf("手机有电", "带了现金", "天气很好"), 0),
            ),
        ),
    )
}

/** 一篇内置课文的原始数据：标题和中文固定，翻译三语，问题只在中文里判分。 */
internal data class ReadingSample(
    val id: String,
    val level: Int,
    val title: String,
    val sentences: List<ReadingSentence>,
    val newWords: List<String>,
    val words: List<String>,
    val questions: List<AiTextQuestion>,
)

internal data class ReadingSentence(
    val zh: String,
    val pinyin: String,
    val translation: LocalizedText,
) {
    fun toSentence(lang: AiLang): AiTextSentence = AiTextSentence(
        zh = zh,
        pinyin = pinyin,
        translation = translation.get(lang.code),
    )
}
