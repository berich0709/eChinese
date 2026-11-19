package com.echinese.core.data.ai

import com.echinese.core.model.LangCode

/** 自由问答的预设意图。 */
internal enum class AiIntent { Meaning, Sentence, Correction, Grammar, Exam, Greeting, General }

/**
 * 关键词路由：中 / 英 / 印尼语都认。
 * 先判断更具体的意图（改句、语法、考试），再判断词义 / 造句，最后才是打招呼，
 * 避免「帮我改句子」被当成「造句」、「HSK 语法」被当成普通问句。
 */
internal fun routeIntent(text: String): AiIntent {
    val t = text.lowercase().trim()
    if (t.isEmpty()) return AiIntent.Greeting
    if (t.hasAny(
            "改", "纠正", "修改", "错误", "对不对",
            "perbaiki", "koreksi", "salah", "correct", "fix", "wrong", "mistake",
        )
    ) {
        return AiIntent.Correction
    }
    if (t.hasAny(
            "语法", "量词", "语序", "句式", "怎么用",
            "tata bahasa", "pola", "urutan", "kata penggolong", "grammar", "pattern", "word order", "measure word",
        )
    ) {
        return AiIntent.Grammar
    }
    if (t.hasAny("考试", "备考", "分数", "hsk", "ujian", "persiapan", "exam", "test", "prepare", "prep")) {
        return AiIntent.Exam
    }
    if (t.hasAny(
            "意思", "词义", "释义", "怎么读", "发音",
            "arti", "maksud", "apa itu", "terjemah", "mean", "meaning", "translate",
        )
    ) {
        return AiIntent.Meaning
    }
    if (t.hasAny("造", "句子", "例句", "例子", "举例", "kalimat", "contoh", "sentence", "example")) return AiIntent.Sentence
    if (t.isGreeting()) return AiIntent.Greeting
    // 用户只发一个词（如「茶」「菜单」）时按问词义处理
    if (findWord(t)?.word == t) return AiIntent.Meaning
    return AiIntent.General
}

private fun String.hasAny(vararg needles: String): Boolean = needles.any { contains(it) }

private val greetingWords = Regex("\\b(hi|hey|hello|halo|hai)\\b")

private fun String.isGreeting(): Boolean =
    hasAny(
        "你好", "您好", "嗨", "哈喽", "老师好", "早上好", "晚上好", "打招呼", "apa kabar",
        "selamat", "good morning", "good evening", "how are you",
    ) || greetingWords.containsMatchIn(this)

/**
 * 演示词库：问词义 / 请造句时从用户句子里找认识的词，给出拼音、释义和一个例句。
 * 以后换成服务端词典 / 模型，接口不变。
 */
internal data class AiWord(
    val word: String,
    val pinyin: String,
    val id: String,
    val en: String,
    val zh: String,
    val example: String,
    val examplePinyin: String,
    /** 讲解用的短例句（中文 + 拼音），保证整条回复不超过 120 字。 */
    val shortExample: String,
) {
    fun meaning(lang: AiLang): String = when (lang) {
        AiLang.Id -> id
        AiLang.En -> en
        AiLang.Zh -> zh
    }
}

internal val aiWords: List<AiWord> = listOf(
    AiWord(
        "服务员", "fúwùyuán", "pelayan", "waiter", "饭馆里招待客人的人",
        "服务员，请给我菜单。", "Fúwùyuán, qǐng gěi wǒ càidān.", "服务员，你好！Fúwùyuán, nǐ hǎo!",
    ),
    AiWord(
        "面条", "miàntiáo", "mi", "noodles", "用面粉做的长条形食物",
        "我想吃面条。", "Wǒ xiǎng chī miàntiáo.", "我吃面条。Wǒ chī miàntiáo.",
    ),
    AiWord(
        "菜单", "càidān", "menu", "menu", "饭馆里写菜的纸",
        "请给我菜单。", "Qǐng gěi wǒ càidān.", "请给我菜单。Qǐng gěi wǒ càidān.",
    ),
    AiWord(
        "米饭", "mǐfàn", "nasi", "rice", "用米做的主食",
        "我要一碗米饭。", "Wǒ yào yì wǎn mǐfàn.", "我吃米饭。Wǒ chī mǐfàn.",
    ),
    AiWord(
        "老师", "lǎoshī", "guru", "teacher", "教书的人",
        "她是我的老师。", "Tā shì wǒ de lǎoshī.", "她是老师。Tā shì lǎoshī.",
    ),
    AiWord(
        "学生", "xuésheng", "murid", "student", "在学校学习的人",
        "我是学生。", "Wǒ shì xuéshēng.", "我是学生。Wǒ shì xuéshēng.",
    ),
    AiWord(
        "朋友", "péngyou", "teman", "friend", "彼此有交情的人",
        "他是我的朋友。", "Tā shì wǒ de péngyou.", "他是我朋友。Tā shì wǒ péngyou.",
    ),
    AiWord(
        "谢谢", "xièxie", "terima kasih", "thank you", "表示感谢",
        "谢谢你！", "Xièxie nǐ!", "谢谢你！Xièxie nǐ!",
    ),
    AiWord(
        "再见", "zàijiàn", "sampai jumpa", "goodbye", "告别时说的话",
        "老师，再见！", "Lǎoshī, zàijiàn!", "再见！Zàijiàn!",
    ),
    AiWord(
        "你好", "nǐ hǎo", "halo", "hello", "问候语，见面时说的话",
        "你好，老师！", "Nǐ hǎo, lǎoshī!", "你好！Nǐ hǎo!",
    ),
    AiWord(
        "茶", "chá", "teh", "tea", "用茶叶泡的饮料",
        "我想喝一杯茶。", "Wǒ xiǎng hē yì bēi chá.", "我喝茶。Wǒ hē chá.",
    ),
    AiWord(
        "杯", "bēi", "cangkir (kata penggolong)", "cup (measure word)", "装饮料的容器，也是量词",
        "一杯茶。", "Yì bēi chá.", "一杯茶。Yì bēi chá.",
    ),
)

private val defaultMeaningWord = aiWords.first { it.word == "菜单" }
private val defaultSentenceWord = aiWords.first { it.word == "茶" }

internal fun findWord(text: String): AiWord? = aiWords.firstOrNull { text.contains(it.word) }

/** 自由问答的预设回复：按意图 + 讲解语言选一套，中文句子都带拼音。 */
internal fun presetReply(intent: AiIntent, userText: String, lang: LangCode): String {
    val l = lang.asAiLang()
    val word = findWord(userText)
    val text = when (intent) {
        AiIntent.Meaning -> meaningReply(word ?: defaultMeaningWord, l)
        AiIntent.Sentence -> sentenceReply(word ?: defaultSentenceWord, l)
        AiIntent.Correction -> correctionReply(l)
        AiIntent.Grammar -> grammarReply(l)
        AiIntent.Exam -> examReply(l)
        AiIntent.Greeting -> greetingReply(l)
        AiIntent.General -> generalReply(l)
    }
    return fitReply(text)
}

private fun meaningReply(w: AiWord, l: AiLang): String = when (l) {
    AiLang.Id ->
        "「${w.word}」${w.pinyin} artinya ${w.meaning(l)}. Contoh: ${w.example} ${w.examplePinyin} Mau tanya kata lain?"
    AiLang.En ->
        "「${w.word}」${w.pinyin} means ${w.meaning(l)}. Example: ${w.example} ${w.examplePinyin} Want to ask about another word?"
    AiLang.Zh ->
        "「${w.word}」${w.pinyin} 的意思是${w.meaning(l)}。例句：${w.example} ${w.examplePinyin} 还想问哪个词？"
}

private fun sentenceReply(w: AiWord, l: AiLang): String = when (l) {
    AiLang.Id ->
        "Contoh: 「${w.word}」${w.pinyin}: ${w.example} ${w.examplePinyin} Artinya: ${w.meaning(l)}. Sekarang coba sendiri."
    AiLang.En ->
        "Example: 「${w.word}」${w.pinyin}: ${w.example} ${w.examplePinyin} It means: ${w.meaning(l)}. Now try your own."
    AiLang.Zh ->
        "用「${w.word}」${w.pinyin} 造句：${w.example} ${w.examplePinyin} 意思是${w.meaning(l)}。你也来造一句吧。"
}

private fun correctionReply(l: AiLang): String = when (l) {
    AiLang.Id ->
        "Kirim kalimatmu, aku perbaiki. Contoh: 「我要茶」→「我要一杯茶。」Wǒ yào yì bēi chá. Ingat kata penggolong 杯!"
    AiLang.En ->
        "Send me your sentence and I'll fix it. Example: 「我要茶」→「我要一杯茶。」Wǒ yào yì bēi chá. Remember the measure word 杯!"
    AiLang.Zh ->
        "把句子发给我，我帮你改。比如：「我要茶」→「我要一杯茶。」Wǒ yào yì bēi chá。别忘了量词「杯」。"
}

private fun grammarReply(l: AiLang): String = when (l) {
    AiLang.Id ->
        "Pola: 主语 + 想 + kata kerja + jumlah + penggolong + kata benda. Contoh: 我想喝一杯茶。Wǒ xiǎng hē yì bēi chá. Jangan hilangkan 杯."
    AiLang.En ->
        "Pattern: subject + 想 + verb + number + measure word + noun. Example: 我想喝一杯茶。Wǒ xiǎng hē yì bēi chá."
    AiLang.Zh ->
        "记住句式：主语 + 想 + 动词 + 数量 + 量词 + 名词。例如：我想喝一杯茶。Wǒ xiǎng hē yì bēi chá。量词不能省。"
}

private fun examReply(l: AiLang): String = when (l) {
    AiLang.Id ->
        "Tips HSK 1: 30 menit sehari, 10 kata baru per minggu, dengar 10 menit. 加油 jiāyóu! Mau rencana 7 hari?"
    AiLang.En ->
        "HSK 1 tip: 30 minutes a day, 10 new words a week, 10 minutes of listening. 加油 jiāyóu! Want a 7-day plan?"
    AiLang.Zh ->
        "备考 HSK 1：每天 30 分钟，每周 10 个新词，听力练 10 分钟。加油 jiāyóu！要我排一个 7 天计划吗？"
}

private fun greetingReply(l: AiLang): String = when (l) {
    AiLang.Id ->
        "Halo! Aku Lin Laoshi. 你好 nǐ hǎo! Mau belajar apa? Tanya arti kata, minta contoh kalimat, atau minta koreksi."
    AiLang.En ->
        "Hi! I'm Lin Laoshi. 你好 nǐ hǎo! What shall we learn? Ask a word, request an example, or ask me to correct a sentence."
    AiLang.Zh ->
        "你好！Nǐ hǎo! 我是林老师。今天想学什么？可以问我词义、让我造个句，或帮你改句子。"
}

private fun generalReply(l: AiLang): String = when (l) {
    AiLang.Id ->
        "Aku bantu arti kata, contoh kalimat, koreksi, tata bahasa, dan HSK. Tanya saja dalam bahasa Indonesia atau Mandarin."
    AiLang.En ->
        "I can help with word meanings, example sentences, corrections, grammar, and HSK prep. Ask in English or Chinese."
    AiLang.Zh ->
        "我可以帮你查词义、造句子、改句子、讲语法、准备 HSK。有问题就问我：Yǒu wèntí jiù wèn wǒ。"
}
