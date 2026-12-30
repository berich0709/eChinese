package com.echinese.core.data.learn

import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.course.Material
import com.echinese.core.platform.api.MediaAsset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LearnDialogueAdapterTest {

    private val annotatedDialogueDoc = """
        {
          "id": "cr_ijcoa5tcf4r9",
          "kind": "course",
          "contentSchemaVersion": 2,
          "title": {"zh-Hans": "5 分钟微课 · 咖啡馆点单"},
          "annotations": {
            "dl_mc1l1ln10000#text": [
              {"kind": "word", "glyphs": [{"base": "您", "annotation": "nín"}, {"base": "好", "annotation": "hǎo"}]},
              {"kind": "plain", "text": "！"}
            ],
            "dl_mc1l1ln20000#text": [
              {"kind": "word", "glyphs": [{"base": "我", "annotation": "wǒ"}, {"base": "要", "annotation": "yào"}]},
              {"kind": "word", "glyphs": [{"base": "冰", "annotation": "bīng"}, {"base": "美", "annotation": "měi"}, {"base": "式", "annotation": "shì"}]},
              {"kind": "plain", "text": "。"}
            ]
          },
          "outline": [
            {
              "id": "ls_mc1l10000000",
              "title": {"zh-Hans": "咖啡馆点单微课"},
              "sections": [
                {
                  "id": "se_mc1l1s10000",
                  "items": [
                    {
                      "id": "cd_mc1l1c40000",
                      "kind": "card",
                      "components": [
                        {
                          "id": "ci_mc1l1c4d0000",
                          "type": "dialogue",
                          "version": 1,
                          "payload": {
                            "title": {
                              "en": "Café Ordering Dialogue",
                              "id": "Dialog Memesan Kopi",
                              "zh-Hans": "咖啡馆点单对话"
                            },
                            "speakers": [
                              {"id": "sp1", "name": {"en": "Barista", "id": "Barista", "zh-Hans": "店员"}, "side": "left"},
                              {"id": "sp2", "name": {"en": "Customer", "id": "Pelanggan", "zh-Hans": "顾客"}, "side": "right"}
                            ],
                            "lines": [
                              {
                                "id": "dl_mc1l1ln10000",
                                "speakerId": "sp1",
                                "text": {"en": "Hello!", "id": "Halo!", "zh-Hans": "您好！"},
                                "audio": {"kind": "media", "id": "media_a1"}
                              },
                              {
                                "id": "dl_mc1l1ln20000",
                                "speakerId": "sp2",
                                "text": {"en": "I want iced Americano.", "id": "Saya mau es Americano.", "zh-Hans": "我要冰美式。"},
                                "audio": {"kind": "media", "id": "media_a2"}
                              }
                            ]
                          }
                        }
                      ]
                    }
                  ]
                }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `服务端dialogue组件适配为dialogue步骤并携带逐字注音与音频媒体`() {
        val doc = EJson.decodeFromString(CourseDocument.serializer(), annotatedDialogueDoc)
        val outline = doc.toCourseOutline("cr_ijcoa5tcf4r9", level = 1, version = 1)
        assertEquals(1, outline.units.single().lessons.single().sections.single().itemCount)

        val converted = doc.convertLesson(
            lessonId = "ls_mc1l10000000",
            version = 1,
            mediaUrl = { id -> "https://14.103.84.225/media/$id" },
            knowledge = emptyMap(),
            uiLang = { Langs.ZH },
        )!!

        assertTrue(converted.skipped.isEmpty(), "dialogue 不应被跳过：${converted.skipped}")
        val item = converted.lesson.sections.single().items.single()
        assertEquals("dialogue", item.type)
        assertEquals("咖啡馆点单对话", item.instruction?.get(Langs.ZH))

        val material = EJson.decodeFromJsonElement(Material.serializer(), item.payload)
        assertEquals("dialogue", material.kind)
        assertEquals(2, material.lines.size)

        val line1 = material.lines[0]
        assertEquals("店员", line1.speaker[Langs.ZH])
        assertEquals("Barista", line1.speaker[Langs.EN])
        assertEquals("您好！", line1.sentence.text)
        assertEquals(listOf("您", "好", "！"), line1.sentence.chars.map { it.c })
        assertEquals(listOf("nín", "hǎo", ""), line1.sentence.chars.map { it.pinyin })
        assertEquals("Halo!", line1.sentence.translation[Langs.ID])
        assertEquals("https://14.103.84.225/media/media_a1", line1.sentence.audio?.url)

        val media = converted.lesson.mediaUrls()
        assertEquals(
            listOf(
                MediaAsset("https://14.103.84.225/media/media_a1", MediaAsset.Kind.AUDIO),
                MediaAsset("https://14.103.84.225/media/media_a2", MediaAsset.Kind.AUDIO),
            ),
            media,
        )
    }

    @Test
    fun `无annotations字段时dialogue仍逐字回退可正常播放且零跳过`() {
        val noAnnJson = annotatedDialogueDoc.replace("\"annotations\":", "\"ignoredAnnotations\":")
        val doc = EJson.decodeFromString(CourseDocument.serializer(), noAnnJson)
        val converted = doc.convertLesson(
            lessonId = "ls_mc1l10000000",
            version = 1,
            mediaUrl = { "https://example.test/$it" },
            knowledge = emptyMap(),
            uiLang = { Langs.EN },
        )!!
        assertTrue(converted.skipped.isEmpty())
        val material = EJson.decodeFromJsonElement(Material.serializer(), converted.lesson.sections.single().items.single().payload)
        assertEquals(listOf("您", "好", "！"), material.lines[0].sentence.chars.map { it.c })
        assertEquals(listOf("", "", ""), material.lines[0].sentence.chars.map { it.pinyin })
    }

    @Test
    fun `dialogue缺少lines时显式返回MissingField跳过原因`() {
        val comp = ComponentInstance(id = "ci_empty", type = "dialogue", version = 1)
        val ctx = LearnAdapterContext(
            lessonId = "ls_1",
            itemId = "ci_empty",
            version = 1,
            mediaUrl = { it },
            uiLang = { Langs.ZH },
        )
        val result = LearnDialogueAdapter.adapt(comp, ctx)
        assertEquals(LearnAdaptation.Skipped(LearnSkipReason.MissingField), result)
    }
}
