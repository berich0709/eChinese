package com.echinese.shell

import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.DictWord
import com.echinese.core.model.content.Lesson

/*
 * W-08：旧 Mock 内容（core/data 的 MockContent.kt）删除后，shell 的截图测试还需要一小段示例内容。
 * 这里只放测试用最小集：旧协议示例 lesson.json 里的两个步骤（单选 / 阅读），内容逐字保留，
 * 保证 choice_* / lookup_in_lesson 截图不出现非预期差异。
 */

private val SAMPLE_LESSON_JSON = """
{
  "id": "ls-u3-l3",
  "version": 1,
  "title": {
    "id": "Memesan",
    "en": "Ordering",
    "zh": "点菜"
  },
  "steps": [
    {
      "id": "st-choice-1",
      "type": "single_choice",
      "kind": "listening",
      "itemId": "it-1001",
      "itemVersion": 1,
      "skippable": "listening",
      "instruction": {
        "id": "Pilih kata yang Anda dengar",
        "en": "Select the word you hear",
        "zh": "选出你听到的词"
      },
      "stem": [
        {
          "type": "audio",
          "data": {
            "audio": {
              "url": "media/audio/caidan.m4a"
            },
            "slow": true
          }
        }
      ],
      "payload": {
        "layout": "grid2",
        "options": [
          {
            "id": "a",
            "render": "text",
            "text": "米饭",
            "pinyin": "mǐfàn"
          },
          {
            "id": "b",
            "render": "text",
            "text": "菜单",
            "pinyin": "càidān"
          },
          {
            "id": "c",
            "render": "text",
            "text": "服务员",
            "pinyin": "fúwùyuán"
          },
          {
            "id": "d",
            "render": "text",
            "text": "茶",
            "pinyin": "chá"
          }
        ]
      },
      "scoring": {
        "rule": "exact",
        "spec": {
          "answer": "b"
        }
      },
      "explanation": {
        "id": "菜单 càidān = menu",
        "en": "菜单 càidān = menu",
        "zh": "菜单 càidān：菜单"
      },
      "knowledge": [
        "word:菜单",
        "skill:listening"
      ],
      "fallback": []
    },
    {
      "id": "st-passage-1",
      "type": "single_choice",
      "kind": "reading",
      "instruction": {
        "id": "Baca, lalu jawab",
        "en": "Read and answer",
        "zh": "阅读后回答"
      },
      "stem": [
        {
          "type": "passage",
          "data": {
            "sentences": [
              {
                "chars": [
                  {
                    "c": "今",
                    "pinyin": "jīn"
                  },
                  {
                    "c": "天",
                    "pinyin": "tiān"
                  },
                  {
                    "c": "是",
                    "pinyin": "shì"
                  },
                  {
                    "c": "星",
                    "pinyin": "xīng"
                  },
                  {
                    "c": "期",
                    "pinyin": "qī"
                  },
                  {
                    "c": "六",
                    "pinyin": "liù"
                  },
                  {
                    "c": "。"
                  }
                ]
              },
              {
                "chars": [
                  {
                    "c": "小",
                    "pinyin": "xiǎo"
                  },
                  {
                    "c": "明",
                    "pinyin": "míng"
                  },
                  {
                    "c": "和",
                    "pinyin": "hé"
                  },
                  {
                    "c": "妈",
                    "pinyin": "mā"
                  },
                  {
                    "c": "妈",
                    "pinyin": "ma"
                  },
                  {
                    "c": "一",
                    "pinyin": "yì"
                  },
                  {
                    "c": "起",
                    "pinyin": "qǐ"
                  },
                  {
                    "c": "去",
                    "pinyin": "qù"
                  },
                  {
                    "c": "饭",
                    "pinyin": "fàn"
                  },
                  {
                    "c": "馆",
                    "pinyin": "guǎn"
                  },
                  {
                    "c": "吃",
                    "pinyin": "chī"
                  },
                  {
                    "c": "饭",
                    "pinyin": "fàn"
                  },
                  {
                    "c": "。"
                  }
                ]
              },
              {
                "chars": [
                  {
                    "c": "妈",
                    "pinyin": "mā"
                  },
                  {
                    "c": "妈",
                    "pinyin": "ma"
                  },
                  {
                    "c": "要",
                    "pinyin": "yào"
                  },
                  {
                    "c": "了",
                    "pinyin": "le"
                  },
                  {
                    "c": "一",
                    "pinyin": "yì"
                  },
                  {
                    "c": "杯",
                    "pinyin": "bēi"
                  },
                  {
                    "c": "茶",
                    "pinyin": "chá"
                  },
                  {
                    "c": "。"
                  }
                ]
              }
            ]
          }
        },
        {
          "type": "hanzi_text",
          "data": {
            "chars": [
              {
                "c": "妈",
                "pinyin": "mā"
              },
              {
                "c": "妈",
                "pinyin": "ma"
              },
              {
                "c": "要",
                "pinyin": "yào"
              },
              {
                "c": "了",
                "pinyin": "le"
              },
              {
                "c": "什",
                "pinyin": "shén"
              },
              {
                "c": "么",
                "pinyin": "me"
              },
              {
                "c": "？"
              }
            ]
          }
        }
      ],
      "payload": {
        "layout": "list",
        "options": [
          {
            "id": "A",
            "render": "text",
            "text": "一碗面条"
          },
          {
            "id": "B",
            "render": "text",
            "text": "一杯茶"
          },
          {
            "id": "C",
            "render": "text",
            "text": "一杯咖啡"
          },
          {
            "id": "D",
            "render": "text",
            "text": "米饭"
          }
        ]
      },
      "scoring": {
        "rule": "exact",
        "spec": {
          "answer": "B"
        }
      },
      "knowledge": [
        "skill:reading"
      ]
    }
  ]
}
""".trimIndent()

/** 旧协议示例课时：整课只留截图测试用到的两步（st-choice-1 / st-passage-1）。 */
internal val sampleLesson: Lesson = EJson.decodeFromString(Lesson.serializer(), SAMPLE_LESSON_JSON)

/** 旧 Mock 词典里的「茶」词条（查词面板截图用；正式实现是 SyllabusLookup 查考纲考点）。 */
internal val sampleDictionary: DictionaryRepository = object : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = if (char == "茶") TEA else null

    private val TEA = DictEntry(
        char = "茶",
        pinyin = "chá",
        meaning = LocalizedText.of(Langs.ID to "teh", Langs.EN to "tea", Langs.ZH to "茶"),
        words = listOf(
            DictWord("喝茶", "hē chá", LocalizedText.of(Langs.ID to "minum teh", Langs.EN to "drink tea", Langs.ZH to "喝茶")),
            DictWord("茶馆", "cháguǎn", LocalizedText.of(Langs.ID to "kedai teh", Langs.EN to "teahouse", Langs.ZH to "茶馆")),
            DictWord("红茶", "hóngchá", LocalizedText.of(Langs.ID to "teh hitam", Langs.EN to "black tea", Langs.ZH to "红茶")),
        ),
    )
}
