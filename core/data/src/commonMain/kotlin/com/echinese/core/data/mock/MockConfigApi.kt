package com.echinese.core.data.mock

import com.echinese.core.data.api.ConfigApi
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SkinSpec
import com.echinese.core.model.config.StringBundle
import com.echinese.core.model.config.SupportContact

/*
 * 配置与界面文案的演示实现（Y-01）。
 *
 * - appConfig() 返回内置默认配置（语言仍是 id / en / zh，演示不露泰语），并补一个客服 WhatsApp、
 *   一套服务端下发的「Sunset」皮肤（Y-02：设置页里可以切到它，不用改代码）；
 * - uiStrings("th") 返回一张泰语示例覆盖表：Tab 名、学习首页主要文案、设置页的语言项。
 *   其他语言返回 null（内置三语已经打在包里，不需要覆盖表）；
 * - [version] 模拟服务端文案版本：带相同 knownVersion 读时返回 null（对应 304），改大即可模拟服务端更新；
 * - [failNext] 模拟网络失败，[calls] 供缓存单测计数。
 *
 * 泰语只出现在单测与截图测试里；正式演示的 AppConfig.uiLangs 仍由服务端决定。
 */

/** 演示用泰语语言代码。 */
const val MOCK_THAI_LANG: LangCode = "th"

class MockConfigApi : ConfigApi {

    /** 服务端当前文案版本；与 AppConfig 无关（配置没有版本字段）。 */
    var version: Int = 1

    /** 接下来 [failNext] 次调用抛网络异常（测试离线用）。 */
    var failNext: Int = 0

    /** 接口被调用的次数（配置 + 文案）。 */
    var calls: Int = 0
        private set

    /** 最近一次 uiStrings 收到的 knownVersion，供「版本相同不覆盖」单测断言。 */
    var lastKnownVersion: Int? = null
        private set

    private fun hit() {
        calls++
        if (failNext > 0) {
            failNext--
            error("mock network down")
        }
    }

    override suspend fun appConfig(): AppConfig {
        hit()
        val base = AppConfig()
        return base.copy(
            skins = base.skins + MOCK_SUNSET_SKIN_ID,
            skinThemes = listOf(MOCK_SUNSET_SKIN),
            support = SupportContact(
                whatsapp = MOCK_SUPPORT_WHATSAPP,
                privacyUrl = MOCK_PRIVACY_URL,
                termsUrl = MOCK_TERMS_URL,
            ),
        )
    }

    override suspend fun uiStrings(lang: LangCode, knownVersion: Int?): StringBundle? {
        hit()
        lastKnownVersion = knownVersion
        if (lang != MOCK_THAI_LANG) return null
        if (knownVersion == version) return null
        return StringBundle(lang = MOCK_THAI_LANG, version = version, entries = thaiEntries)
    }

    companion object {
        /** 演示客服号码（国际区号写全）。 */
        const val MOCK_SUPPORT_WHATSAPP: String = "+6281234567890"

        /** 演示用的隐私政策 / 用户协议地址（设置 → 关于与帮助）。 */
        const val MOCK_PRIVACY_URL: String = "https://echinese.app/privacy"
        const val MOCK_TERMS_URL: String = "https://echinese.app/terms"

        /** 演示用的「服务端皮肤」id：不在客户端内置列表里，由 [MOCK_SUNSET_SKIN] 定义。 */
        const val MOCK_SUNSET_SKIN_ID: String = "sunset"

        /** 演示用的 Sunset 皮肤：只给品牌色四件套，其余颜色沿用默认皮肤。 */
        val MOCK_SUNSET_SKIN: SkinSpec = SkinSpec(
            id = MOCK_SUNSET_SKIN_ID,
            name = "Sunset",
            colors = mapOf(
                "brand" to "#E8702A",
                "brandDark" to "#C2541A",
                "brandSoft" to "#FDEBDF",
                "brandInk" to "#A3461A",
            ),
        )

        /** 泰语示例表：只有界面文案，内容（汉字、拼音、释义）不在这里。 */
        internal val thaiEntries: Map<String, String> = mapOf(
            // 底部 Tab
            "learn.tab" to "เรียน",
            "learn.v6.tab" to "หน้าแรก",
            "learn.courses.tab" to "คอร์ส",
            "exam.hall.tab" to "สอบ",
            "practice.tab" to "ฝึก",
            "exam.prep.tab" to "สอบ",
            "profile.me.tab" to "ฉัน",
            // 学习首页
            "learn.study.today.title" to "วันนี้ · {0} นาที",
            "learn.study.today.title_done" to "วันนี้",
            "learn.study.today.start" to "เริ่มเรียนวันนี้",
            "learn.study.today.done" to "งานวันนี้เสร็จแล้ว",
            "learn.study.goal.level" to "HSK {0}",
            "learn.study.goal.exam" to "สอบ {0}",
            "learn.study.goal.exam_today" to "ถึงวันสอบแล้ว",
            "learn.study.goal.set_exam_date" to "ตั้งวันสอบ",
            "learn.study.goal.streak" to "{0} วัน",
            "learn.study.score.estimate" to "คะแนนคาดการณ์ (ประมาณ)",
            "learn.study.score.exact" to "คะแนนคาดการณ์",
            "learn.study.score.max" to "/ {0}",
            "learn.study.score.week" to "สัปดาห์นี้ {0}",
            "learn.study.score.pass" to "ผ่านประมาณ {0} · ขาดอีก {1} คะแนน",
            "learn.study.score.passed" to "ผ่านเกณฑ์แล้ว",
            "learn.study.score.empty" to "เรียนวันนี้ให้จบเพื่อดูคะแนนคาดการณ์",
            "learn.study.continue.label" to "เรียนต่อ · {0}",
            "learn.study.unit.title" to "บทที่ {0} · {1}",
            "learn.study.unit.lesson" to "บทเรียน {0}",
            "learn.study.no_goal.title" to "ตั้งเป้าหมาย เริ่มเพิ่มคะแนน",
            "learn.study.no_goal.subtitle" to "บอกวันสอบของคุณ วันละ 10 นาทีก็เพียงพอ",
            "learn.study.no_goal.action" to "ตั้งเป้าหมาย",
            "learn.home.daily.title" to "ภารกิจวันนี้",
            "learn.home.daily.minutes" to "{0} / {1} นาที",
            "learn.home.review.title" to "ทบทวน",
            "learn.home.review.due" to "{0} รายการครบกำหนด",
            // 设置页 · 语言
            "profile.lang.title" to "ภาษา",
            "profile.lang.ui" to "ภาษาของแอป",
            "profile.lang.ui_desc" to "ภาษาสำหรับปุ่มและเมนู",
            "profile.lang.explain" to "ภาษาในการอธิบาย",
            "profile.lang.explain_desc" to "ภาษาสำหรับคำอธิบายโจทย์และความหมายของคำ",
            "profile.lang.pinyin" to "การแสดงพินอิน",
            "profile.lang.pinyin_desc" to "พินอินเหนือตัวอักษรจีน: ทั้งหมด / เฉพาะคำใหม่ / ซ่อน",
            "profile.lang.pinyin.all" to "ทั้งหมด",
            "profile.lang.pinyin.new_words" to "เฉพาะคำใหม่",
            "profile.lang.pinyin.off" to "ซ่อน",
            "profile.lang.back" to "ย้อนกลับ",
            "profile.me.row.language" to "ภาษา",
            "profile.me.row.sound" to "เสียง",
            "profile.me.row.reminder" to "เตือนความจำการเรียน",
        )
    }
}
