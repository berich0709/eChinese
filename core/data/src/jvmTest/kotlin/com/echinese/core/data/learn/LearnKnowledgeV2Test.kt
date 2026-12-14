package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** CT-9 ③：字词快照 v2 的 translations 解析与按界面语言取释义（缺失回退中文 gloss）。 */
class LearnKnowledgeV2Test {

    private val snapshot = EJson.decodeFromString(
        KnowledgeSnapshot.serializer(),
        """
        {
          "schemaVersion": 2,
          "entries": {
            "ke_ni": {
              "category": "term",
              "payload": {
                "text": "你",
                "readings": [{
                  "id": "kg_ni",
                  "pinyin": "nǐ",
                  "senses": [{
                    "id": "kp_ni",
                    "gloss": "称说话的对方。",
                    "pos": "pronoun",
                    "examples": [{"id": "ex_ni", "text": "你好！"}]
                  }]
                }]
              },
              "payloadVersion": 1,
              "seq": 1,
              "subject": "zh",
              "translations": {
                "id": {"seq": 3, "texts": {"kp_ni.gloss": "kamu", "ex_ni.text": "Halo!"}},
                "en": {"seq": 1, "texts": {"kp_ni.gloss": "you"}}
              }
            }
          },
          "media": []
        }
        """.trimIndent(),
    )

    @Test
    fun 字词快照v2解析translations并按界面语言取释义() {
        assertEquals(2, snapshot.schemaVersion)
        val wordId = snapshot.word("ke_ni", "kp_ni", { "u/$it" }, Langs.ID) ?: error("no word")
        assertEquals("kamu", wordId.meaning[Langs.ID])
        assertEquals("称说话的对方。", wordId.meaning[Langs.ZH])
        assertEquals("Halo!", wordId.examples.single().translation?.get(Langs.ID))

        val wordEn = snapshot.word("ke_ni", "kp_ni", { "u/$it" }, Langs.EN) ?: error("no word")
        assertEquals("you", wordEn.meaning[Langs.EN])
        assertEquals("称说话的对方。", wordEn.meaning[Langs.ZH])
        assertNull(wordEn.examples.single().translation)

        val wordZh = snapshot.word("ke_ni", "kp_ni", { "u/$it" }, Langs.ZH) ?: error("no word")
        assertEquals("称说话的对方。", wordZh.meaning[Langs.ZH])
        assertNull(wordZh.examples.single().translation)
    }

    @Test
    fun 没有译文时回退中文gloss() {
        val word = snapshot.word("ke_ni", "kp_ni", { "u/$it" }, "th") ?: error("no word")
        assertEquals("称说话的对方。", word.meaning[Langs.ZH])
        assertEquals("称说话的对方。", word.meaning["th"])
        assertTrue(word.meaning.values.containsKey(Langs.ZH))
    }

    @Test
    fun v2字词快照的schemaVersion被识别() {
        assertTrue(
            (EJson.parseToJsonElement("""{"schemaVersion":2,"entries":{}}""") as kotlinx.serialization.json.JsonObject)
                .supportsLearnClientKnowledge(),
        )
        assertTrue(
            (EJson.parseToJsonElement("""{"schemaVersion":1,"entries":{}}""") as kotlinx.serialization.json.JsonObject)
                .let { !it.supportsLearnClientKnowledge() },
        )
    }
}
