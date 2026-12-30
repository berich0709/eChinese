package com.echinese.feature.account.onboarding

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 新手引导欢迎页文案（前缀 onboarding.）。
 *
 * 汉字「你好」和拼音属于品牌画面，也放在这里，避免界面代码里出现硬编码文案；
 * 语言名称用各自语言的写法（endonym），三份文案表里相同。
 */
object OnboardingStrings : StringTable {
    override val prefix = "onboarding."
    override val id = mapOf(
        "onboarding.brand" to "eChinese",
        "onboarding.brand_mark" to "e",
        "onboarding.hero.hanzi" to "你好",
        "onboarding.hero.pinyin" to "nǐ hǎo",
        "onboarding.hero.hsk" to "HSK 1–9",
        "onboarding.hero.xp" to "+10 XP",
        "onboarding.hero.skills" to "Dengar · Bicara · Baca · Tulis",
        "onboarding.title" to "Belajar Mandarin dengan seru, siap ujian HSK",
        "onboarding.subtitle" to "Dari HSK 1 hingga 9 · cukup 10 menit sehari",
        "onboarding.lang_label" to "Bahasa aplikasi",
        "onboarding.lang.id" to "Bahasa Indonesia",
        "onboarding.lang.en" to "English",
        "onboarding.lang.zh" to "中文",
        "onboarding.start" to "Mulai belajar",
        "onboarding.chime.hello" to "Halo! Aku Chime, teman AI yang siap menemanimu belajar Mandarin setiap hari.",
    )
    override val en = mapOf(
        "onboarding.brand" to "eChinese",
        "onboarding.brand_mark" to "e",
        "onboarding.hero.hanzi" to "你好",
        "onboarding.hero.pinyin" to "nǐ hǎo",
        "onboarding.hero.hsk" to "HSK 1–9",
        "onboarding.hero.xp" to "+10 XP",
        "onboarding.hero.skills" to "Listen · Speak · Read · Write",
        "onboarding.title" to "Learn Mandarin the fun way, ready for the HSK",
        "onboarding.subtitle" to "From HSK 1 to 9 · just 10 minutes a day",
        "onboarding.lang_label" to "App language",
        "onboarding.lang.id" to "Bahasa Indonesia",
        "onboarding.lang.en" to "English",
        "onboarding.lang.zh" to "中文",
        "onboarding.start" to "Start learning",
        "onboarding.chime.hello" to "Hi! I'm Chime, your AI study buddy — let's make Mandarin fun together!",
    )
    override val zh = mapOf(
        "onboarding.brand" to "eChinese",
        "onboarding.brand_mark" to "e",
        "onboarding.hero.hanzi" to "你好",
        "onboarding.hero.pinyin" to "nǐ hǎo",
        "onboarding.hero.hsk" to "HSK 1–9",
        "onboarding.hero.xp" to "+10 XP",
        "onboarding.hero.skills" to "听 · 说 · 读 · 写",
        "onboarding.title" to "轻松学中文，从容备考 HSK",
        "onboarding.subtitle" to "从 HSK 1 到 9 · 每天只要 10 分钟",
        "onboarding.lang_label" to "界面语言",
        "onboarding.lang.id" to "Bahasa Indonesia",
        "onboarding.lang.en" to "English",
        "onboarding.lang.zh" to "中文",
        "onboarding.start" to "开始学习",
        "onboarding.chime.hello" to "嗨！我是小绿芽 Chime，每天陪你轻松学中文、练口语！",
    )
}
