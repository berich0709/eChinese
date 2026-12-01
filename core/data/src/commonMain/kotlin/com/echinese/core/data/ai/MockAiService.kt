package com.echinese.core.data.ai

import com.echinese.core.data.api.AiService
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.ai.AiTextQuestion
import com.echinese.core.model.ai.AiTextSentence
import com.echinese.core.model.ai.AiChunk
import com.echinese.core.model.ai.AiContext
import com.echinese.core.model.ai.AiFailure
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiQuota
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.play.Step
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/**
 * 演示用的 AI 老师（林老师）：预设回复 + 逐字流出，不联网、不加依赖。
 * 接入服务端代理后只替换本类，AiService 契约和界面不动。
 *
 * - 流式方法先检查离线 / 次数：离线第一块 [AiChunk.Failed]（Offline），次数用完是 QuotaExceeded；
 *   成功时若干 Delta（情景对话可能有 Correction），最后 Done。每次成功的流式请求消耗一次 quota。
 * - 情景对话按 `context.scenarioId` 走脚本；opening 由 [scenarios] 提供，reply 不重复发。
 * - thread / append / clearThread 是内存实现，以后换数据库时接口不变。
 *
 * @param online 网络状态（AppGraph 传 platform.device.online）
 * @param clock 注入的时钟；[append] 的消息缺 id / 时间时用它补齐
 * @param limit AI 次数上限；null 表示演示版不限
 */
class MockAiService(
    private val online: StateFlow<Boolean>,
    private val clock: Clock,
    limit: Int? = null,
) : AiService {
    private val _quota = MutableStateFlow(AiQuota(used = 0, limit = limit))
    override val quota: StateFlow<AiQuota> = _quota

    private val threads = MutableStateFlow<Map<String, List<AiMessage>>>(emptyMap())
    private val threadLock = Mutex()
    private val quotaLock = Mutex()
    private var seq = 0

    /** AI 课文每次生成轮换一篇，换一篇再调用时不会拿到同一篇。 */
    private var readingTurn = 0

    override fun reply(history: List<AiMessage>, context: AiContext): Flow<AiChunk> = flow {
        val failure = begin()
        if (failure != null) {
            emit(AiChunk.Failed(failure))
            return@flow
        }
        val userText = lastUserText(history)
        val script = context.scenarioId?.takeIf { it.isNotBlank() }?.let { ScenarioScripts.byId(it) }
        if (script != null) {
            val reply = script.reply(history, userText, context.lang)
            reply.correction?.let { emit(AiChunk.Correction(it)) }
            emitText(reply.text)
        } else {
            emitText(presetReply(routeIntent(userText), userText, context.lang))
        }
    }

    override fun explain(
        step: Step,
        response: JsonObject?,
        answerText: String?,
        context: AiContext,
    ): Flow<AiChunk> = flow {
        val failure = begin()
        if (failure != null) {
            emit(AiChunk.Failed(failure))
            return@flow
        }
        emitText(explainText(step, answerText, context.lang))
    }

    override suspend fun scenarios(courseId: String): List<AiScenario> {
        // 演示内容只有 HSK 1 两个单元；AiScenario 没有 courseId 字段，先统一返回。
        return ScenarioScripts.scenarios()
    }

    /**
     * AI 课文：离线返回 null；按 HSK 级别挑最接近的一篇，之后每次调用轮换到下一篇（「换一篇」）。
     * knownWordCount 只数课文用词表 [MockReadingTexts.samples] 与 knownWords 的交集，不把单字硬凑成词。
     */
    override suspend fun readingText(context: AiContext, knownWords: List<String>): AiText? {
        if (!online.value) return null
        val level = context.hskLevel.orEmpty().filter { it.isDigit() }.toIntOrNull() ?: 1
        val base = MockReadingTexts.nearestIndex(level)
        val index = base + readingTurn
        readingTurn += 1
        return MockReadingTexts.textAt(index, context.lang, knownWords)
    }


    override fun thread(threadId: String): Flow<List<AiMessage>> = threads.map { it[threadId].orEmpty() }

    override suspend fun append(threadId: String, message: AiMessage) {
        threadLock.withLock {
            val stored = normalize(message)
            val current = threads.value[threadId].orEmpty()
            threads.value = threads.value + (threadId to (current + stored).sortedBy { it.atMs })
        }
    }

    override suspend fun clearThread(threadId: String) {
        threadLock.withLock {
            threads.value = threads.value - threadId
        }
    }

    /** 离线 / 次数检查与扣次数放在同一个锁里，避免并发请求超发。 */
    private suspend fun begin(): AiFailure? = quotaLock.withLock {
        when {
            !online.value -> AiFailure.Offline
            quota.value.exhausted -> AiFailure.QuotaExceeded
            else -> {
                _quota.value = quota.value.copy(used = quota.value.used + 1)
                null
            }
        }
    }

    private fun lastUserText(history: List<AiMessage>): String =
        history.lastOrNull { it.role == AiRole.User }?.text.orEmpty()

    private fun normalize(message: AiMessage): AiMessage {
        if (message.id.isNotBlank() && message.atMs > 0) return message
        val now = clock.nowMs()
        return message.copy(
            id = message.id.ifBlank { "m-$now-${seq++}" },
            atMs = if (message.atMs > 0) message.atMs else now,
        )
    }

    /** 每 40ms 发 2–4 个字符，最后发 Done；测试用 TestScope 虚拟时间。 */
    private suspend fun FlowCollector<AiChunk>.emitText(text: String) {
        val safe = fitReply(text)
        var offset = 0
        var index = 0
        while (offset < safe.length) {
            val remaining = safe.length - offset
            val size = when {
                remaining <= 4 -> remaining
                remaining == 5 -> 3
                else -> CHUNK_SIZES[index % CHUNK_SIZES.size]
            }
            delay(CHUNK_DELAY_MS)
            emit(AiChunk.Delta(safe.substring(offset, offset + size)))
            offset += size
            index++
        }
        emit(AiChunk.Done)
    }

    private companion object {
        const val CHUNK_DELAY_MS = 40L
        val CHUNK_SIZES = intArrayOf(3, 2, 4)
    }
}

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
