package com.echinese.engine.scoring.rules

/*
 * 中文宽松归一化与纯拼音判定（REQ-013）。
 *
 * - 与原有 4 种后端基础策略（trim / trim-lower / trim-lower-stripPunct / collapse-space）独立；
 * - 支持按策略单独配置或组合（fullwidth_fold / zh_punct_fold / pinyin_toneless / pinyin_numeric）；
 * - 文本输入默认叠加 fullwidth_fold + zh_punct_fold，仅当标准答案本身可判定为纯拼音（不含汉字、
 *   非选项 ID / 英文词）时自动叠加 pinyin_toneless + pinyin_numeric，避免误判汉字错字与英文精确判分。
 */

/** 独立中文归一化策略（可单独配置或与 [TextNormalization] 组合）。 */
internal enum class ChineseNormalization(val id: String) {
    /** 全角 ASCII（字母 / 数字 / 符号）与全角空格折叠为半角。 */
    FullwidthFold("fullwidth_fold"),

    /** 常见中文标点（，。？！；：（）“”‘’ 等）折叠为对应半角标点。 */
    ZhPunctFold("zh_punct_fold"),

    /** 带声调拼音转无调字母，且 ü / v / u: 统一为 v。 */
    PinyinToneless("pinyin_toneless"),

    /** 去掉音节尾声调数字 1-5，且 ü / v / u: 统一为 v。 */
    PinyinNumeric("pinyin_numeric"),
    ;

    companion object {
        fun of(raw: String?): ChineseNormalization? = entries.firstOrNull { it.id == raw?.trim() }
    }
}

/** 单条中文策略归一化（幂等、纯函数）。 */
internal fun normalizeChinese(value: String, strategy: ChineseNormalization): String = when (strategy) {
    ChineseNormalization.FullwidthFold -> foldFullwidth(value)
    ChineseNormalization.ZhPunctFold -> foldZhPunct(value)
    ChineseNormalization.PinyinToneless -> stripPinyinTones(value)
    ChineseNormalization.PinyinNumeric -> stripPinyinNumericTones(value)
}

/** 按给定顺序依次执行多条中文策略（纯函数）。 */
internal fun normalizeChinese(value: String, strategies: Iterable<ChineseNormalization>): String =
    strategies.fold(value) { acc, strategy -> normalizeChinese(acc, strategy) }

/** 全角空格 (\u3000) 与全角 ASCII (\uFF01..\uFF5E) 转为半角。 */
internal fun foldFullwidth(value: String): String = buildString(value.length) {
    for (ch in value) {
        when {
            ch == '\u3000' -> append(' ')
            ch in '\uFF01'..'\uFF5E' -> append((ch.code - FULLWIDTH_OFFSET).toChar())
            else -> append(ch)
        }
    }
}

/** 常见中文全角标点折叠为半角 ASCII 标点，便于中英文标点一致比较。 */
internal fun foldZhPunct(value: String): String = buildString(value.length) {
    for (ch in value) {
        append(ZH_PUNCT_MAP[ch] ?: ch)
    }
}

/** 带声调拼音字母转为无调字母，同时将 ü / u: / u： 统一成 v（保留大小写）。 */
internal fun stripPinyinTones(value: String): String = buildString(value.length) {
    var i = 0
    while (i < value.length) {
        val ch = value[i]
        // 处理 u: / u： / U: / U： 以及 NFD 分解形式 u + \u0308 (+ 可选声调组合符)
        if (ch == 'u' || ch == 'U') {
            val next = value.getOrNull(i + 1)
            if (next == ':' || next == '\uFF1A') {
                append(if (ch == 'u') 'v' else 'V')
                i += 2
                continue
            }
            if (next == '\u0308') {
                append(if (ch == 'u') 'v' else 'V')
                i += 2
                while (i < value.length && value[i] in COMBINING_TONE_MARKS) i++
                continue
            }
        }
        if (ch in COMBINING_TONE_MARKS) {
            i++
            continue
        }
        append(TONE_CHAR_MAP[ch] ?: ch)
        i++
    }
}

/**
 * 去掉拼音音节词尾的声调数字 1-5，并将 ü / u: 统一为 v。
 * 仅删除紧跟在拼音字母之后且后面不是数字的单个 [1-5]，避免误删纯数字或多位编号（如 2024 / a10）。
 */
internal fun stripPinyinNumericTones(value: String): String {
    val unified = unifyUmlaut(value)
    return buildString(unified.length) {
        for (i in unified.indices) {
            val ch = unified[i]
            if (ch in '1'..'5') {
                val prev = unified.getOrNull(i - 1)
                val next = unified.getOrNull(i + 1)
                if (prev != null && prev.isPinyinLetter() && (next == null || !next.isDigit())) {
                    continue
                }
            }
            append(ch)
        }
    }
}

/** 仅把 ü / Ü / u: / U:（含 NFD）统一成 v / V（不剥声调符号，供 pinyin_numeric 单独使用时复用）。 */
private fun unifyUmlaut(value: String): String = buildString(value.length) {
    var i = 0
    while (i < value.length) {
        val ch = value[i]
        if ((ch == 'u' || ch == 'U') && (value.getOrNull(i + 1) == ':' || value.getOrNull(i + 1) == '\uFF1A')) {
            append(if (ch == 'u') 'v' else 'V')
            i += 2
            continue
        }
        if ((ch == 'u' || ch == 'U') && value.getOrNull(i + 1) == '\u0308') {
            append(if (ch == 'u') 'v' else 'V')
            i += 2
            continue
        }
        when (ch) {
            'ü', 'ǖ', 'ǘ', 'ǚ', 'ǜ' -> append('v')
            'Ü', 'Ǖ', 'Ǘ', 'Ǚ', 'Ǜ' -> append('V')
            else -> append(ch)
        }
        i++
    }
}

/**
 * 判断标准答案文本是否为「纯拼音」（拉丁 / 带调拼音字母，不含汉字、非英文词与选项 ID）。
 *
 * 汉字答案始终返回 false，确保绝不误触发拼音去调；英文词（如 Hello / apple）与选项 ID
 * （如 opt_c1 / A / C）也不通过合法汉语拼音音节校验，保持原有精确判分。
 */
internal fun isPurePinyin(raw: String): Boolean {
    val folded = foldZhPunct(foldFullwidth(raw)).trim()
    if (folded.isEmpty()) return false
    var hasLetter = false
    var hasDiacriticOrUmlaut = false
    for (i in folded.indices) {
        val ch = folded[i]
        if (ch.isHanzi() || ch == '_') return false
        when {
            ch in TONE_CHAR_MAP || ch in COMBINING_TONE_MARKS || ch == '\u0308' -> {
                hasLetter = true
                hasDiacriticOrUmlaut = true
            }
            ch in 'a'..'z' || ch in 'A'..'Z' -> {
                hasLetter = true
                if ((ch == 'u' || ch == 'U') && folded.getOrNull(i + 1) == ':') {
                    hasDiacriticOrUmlaut = true
                }
            }
            ch in '1'..'5' -> {
                val prev = folded.getOrNull(i - 1)
                val next = folded.getOrNull(i + 1)
                if (prev == null || !(prev.isPinyinLetter() || prev == ':') || (next != null && next.isDigit())) {
                    return false
                }
            }
            ch.isDigit() -> return false
            ch.isWhitespace() || ch in ALLOWED_PINYIN_SEPARATORS -> Unit
            else -> return false
        }
    }
    if (!hasLetter) return false
    // 单个无调大写字母（如选择题选项 A / E / O）不当作拼音。
    if (!hasDiacriticOrUmlaut && folded.length == 1 && folded[0] in 'A'..'Z') return false
    if (hasDiacriticOrUmlaut) return true

    val plain = stripPinyinNumericTones(stripPinyinTones(folded)).lowercase()
    val tokens = plain.split(PINYIN_TOKEN_SPLIT).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return false
    return tokens.all { token -> token.all { it in 'a'..'z' } && isValidPinyinSequence(token) }
}

/** DP 判定一段小写纯字母能否完全切分为合法汉语拼音音节（支持词尾儿化 r）。 */
private fun isValidPinyinSequence(word: String): Boolean {
    val n = word.length
    if (n == 0) return false
    val dp = BooleanArray(n + 1)
    dp[0] = true
    for (i in 0 until n) {
        if (!dp[i]) continue
        val maxEnd = minOf(n, i + MAX_SYLLABLE_LEN)
        for (end in (i + 1)..maxEnd) {
            if (word.substring(i, end) in PINYIN_SYLLABLES) {
                dp[end] = true
                // 儿化音（如 nar / zher / yidianr）：合法音节后可接单个 r。
                if (end < n && word[end] == 'r') dp[end + 1] = true
            }
        }
    }
    return dp[n]
}

private fun Char.isPinyinLetter(): Boolean =
    this in 'a'..'z' || this in 'A'..'Z' || this in TONE_CHAR_MAP

private fun Char.isHanzi(): Boolean =
    this in '\u4E00'..'\u9FFF' || this in '\u3400'..'\u4DBF' || this in '\uF900'..'\uFAFF'

private const val FULLWIDTH_OFFSET = 0xFEE0
private const val MAX_SYLLABLE_LEN = 6
private val PINYIN_TOKEN_SPLIT = Regex("[^a-z]+")
private val COMBINING_TONE_MARKS = setOf('\u0304', '\u0301', '\u030C', '\u0300')
private val ALLOWED_PINYIN_SEPARATORS = setOf(
    '\'', ',', '.', '?', '!', ';', ':', '(', ')', '"', '-', '~', '[', ']', '<', '>',
)

private val ZH_PUNCT_MAP = mapOf(
    '\uFF0C' to ',',
    '\u3001' to ',',
    '\u3002' to '.',
    '\uFF1F' to '?',
    '\uFF01' to '!',
    '\uFF1B' to ';',
    '\uFF1A' to ':',
    '\uFF08' to '(',
    '\uFF09' to ')',
    '\u201C' to '"',
    '\u201D' to '"',
    '\u2018' to '\'',
    '\u2019' to '\'',
    '\u3010' to '[',
    '\u3011' to ']',
    '\u300A' to '<',
    '\u300B' to '>',
    '\u2014' to '-',
    '\uFF0D' to '-',
    '\uFF5E' to '~',
)

private val TONE_CHAR_MAP = mapOf(
    'ā' to 'a', 'á' to 'a', 'ǎ' to 'a', 'à' to 'a',
    'Ā' to 'A', 'Á' to 'A', 'Ǎ' to 'A', 'À' to 'A',
    'ē' to 'e', 'é' to 'e', 'ě' to 'e', 'è' to 'e', 'ê' to 'e', 'ế' to 'e', 'ề' to 'e',
    'Ē' to 'E', 'É' to 'E', 'Ě' to 'E', 'È' to 'E', 'Ê' to 'E',
    'ī' to 'i', 'í' to 'i', 'ǐ' to 'i', 'ì' to 'i',
    'Ī' to 'I', 'Í' to 'I', 'Ǐ' to 'I', 'Ì' to 'I',
    'ō' to 'o', 'ó' to 'o', 'ǒ' to 'o', 'ò' to 'o',
    'Ō' to 'O', 'Ó' to 'O', 'Ǒ' to 'O', 'Ò' to 'O',
    'ū' to 'u', 'ú' to 'u', 'ǔ' to 'u', 'ù' to 'u',
    'Ū' to 'U', 'Ú' to 'U', 'Ǔ' to 'U', 'Ù' to 'U',
    'ǖ' to 'v', 'ǘ' to 'v', 'ǚ' to 'v', 'ǜ' to 'v', 'ü' to 'v',
    'Ǖ' to 'V', 'Ǘ' to 'V', 'Ǚ' to 'V', 'Ǜ' to 'V', 'Ü' to 'V',
    'ń' to 'n', 'ň' to 'n', 'ǹ' to 'n', 'Ń' to 'N', 'Ň' to 'N', 'Ǹ' to 'N',
    'ḿ' to 'm', 'Ḿ' to 'M',
)

/** 标准现代汉语普通话合法拼音音节表（ü 统一写作 v）。 */
private val PINYIN_SYLLABLES: Set<String> = setOf(
    "a", "o", "e", "ai", "ei", "ao", "ou", "an", "en", "ang", "eng", "er",
    "ba", "bo", "bai", "bei", "bao", "ban", "ben", "bang", "beng", "bi", "bie", "biao", "bian", "bin", "bing", "bu",
    "pa", "po", "pai", "pei", "pao", "pou", "pan", "pen", "pang", "peng", "pi", "pie", "piao", "pian", "pin", "ping", "pu",
    "ma", "mo", "me", "mai", "mei", "mao", "mou", "man", "men", "mang", "meng", "mi", "mie", "miao", "miu", "mian", "min", "ming", "mu", "m",
    "fa", "fo", "fei", "fou", "fan", "fen", "fang", "feng", "fiao", "fu",
    "da", "de", "dai", "dei", "dao", "dou", "dan", "den", "dang", "deng", "dong", "di", "dia", "die", "diao", "diu", "dian", "ding", "du", "duo", "dui", "duan", "dun",
    "ta", "te", "tai", "tei", "tao", "tou", "tan", "tang", "teng", "tong", "ti", "tie", "tiao", "tian", "ting", "tu", "tuo", "tui", "tuan", "tun",
    "na", "ne", "nai", "nei", "nao", "nou", "nan", "nen", "nang", "neng", "nong", "ni", "nie", "niao", "niu", "nian", "nin", "niang", "ning", "nu", "nuo", "nuan", "nun", "nv", "nve", "n", "ng",
    "la", "lo", "le", "lai", "lei", "lao", "lou", "lan", "lang", "leng", "long", "li", "lia", "lie", "liao", "liu", "lian", "lin", "liang", "ling", "lu", "luo", "luan", "lun", "lv", "lve",
    "ga", "ge", "gai", "gei", "gao", "gou", "gan", "gen", "gang", "geng", "gong", "gu", "gua", "guo", "guai", "gui", "guan", "gun", "guang",
    "ka", "ke", "kai", "kei", "kao", "kou", "kan", "ken", "kang", "keng", "kong", "ku", "kua", "kuo", "kuai", "kui", "kuan", "kun", "kuang",
    "ha", "he", "hai", "hei", "hao", "hou", "han", "hen", "hang", "heng", "hong", "hu", "hua", "huo", "huai", "hui", "huan", "hun", "huang", "hm", "hng",
    "ji", "jia", "jie", "jiao", "jiu", "jian", "jin", "jiang", "jing", "jiong", "ju", "jue", "juan", "jun",
    "qi", "qia", "qie", "qiao", "qiu", "qian", "qin", "qiang", "qing", "qiong", "qu", "que", "quan", "qun",
    "xi", "xia", "xie", "xiao", "xiu", "xian", "xin", "xiang", "xing", "xiong", "xu", "xue", "xuan", "xun",
    "zha", "zhe", "zhi", "zhai", "zhei", "zhao", "zhou", "zhan", "zhen", "zhang", "zheng", "zhong", "zhu", "zhua", "zhuo", "zhuai", "zhui", "zhuan", "zhun", "zhuang",
    "cha", "che", "chi", "chai", "chao", "chou", "chan", "chen", "chang", "cheng", "chong", "chu", "chua", "chuo", "chuai", "chui", "chuan", "chun", "chuang",
    "sha", "she", "shi", "shai", "shei", "shao", "shou", "shan", "shen", "shang", "sheng", "shu", "shua", "shuo", "shuai", "shui", "shuan", "shun", "shuang",
    "re", "ri", "rao", "rou", "ran", "ren", "rang", "reng", "rong", "ru", "rua", "ruo", "rui", "ruan", "run",
    "za", "ze", "zi", "zai", "zei", "zao", "zou", "zan", "zen", "zang", "zeng", "zong", "zu", "zuo", "zui", "zuan", "zun",
    "ca", "ce", "ci", "cai", "cao", "cou", "can", "cen", "cang", "ceng", "cong", "cu", "cuo", "cui", "cuan", "cun",
    "sa", "se", "si", "sai", "sao", "sou", "san", "sen", "sang", "seng", "song", "su", "suo", "sui", "suan", "sun",
    "ya", "yo", "ye", "yai", "yao", "you", "yan", "yin", "yang", "ying", "yong", "yi", "yu", "yue", "yuan", "yun",
    "wa", "wo", "wai", "wei", "wan", "wen", "wang", "weng", "wu",
)
