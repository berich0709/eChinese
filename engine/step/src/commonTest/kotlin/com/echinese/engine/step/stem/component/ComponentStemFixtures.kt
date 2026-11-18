package com.echinese.engine.step.stem.component

import com.echinese.core.model.EJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** 与 core/model/src/commonTest/resources/stems/component.json 同构的示例数据。 */
internal object ComponentStemFixtures {
    const val SAMPLE_JSON = """
        {
          "component": "氵",
          "name": "sān diǎn shuǐ",
          "meaning": {
            "id": "air · 三点水",
            "en": "water · 三点水",
            "zh": "水 · 三点水"
          }
        }
    """

    fun data(): ComponentStemData = requireNotNull(ComponentStemData.from(objectOf(SAMPLE_JSON)))

    fun objectOf(json: String): JsonObject = EJson.parseToJsonElement(json).jsonObject
}
