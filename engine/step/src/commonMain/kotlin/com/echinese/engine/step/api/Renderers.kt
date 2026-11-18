package com.echinese.engine.step.api

import androidx.compose.runtime.Composable
import com.echinese.core.model.Keyed
import com.echinese.core.model.content.StemBlock
import kotlinx.serialization.json.JsonObject

/**
 * 题干块渲染器。[type] 是开放集合：hanzi_text / text / audio / image / component / passage ……
 * 引擎先渲染题干块，再渲染作答插件；作答插件不关心题干是什么。
 */
interface StemRenderer : Keyed {
    @Composable
    fun Render(block: StemBlock, host: StepHost)
}

/** 选项的视觉状态（插件根据作答和判分结果算出）。 */
enum class OptionVisual { Normal, Selected, Right, Wrong, Disabled }

/**
 * 选项渲染器：同一个单选 / 多选插件，选项可以是文字、图片、声调曲线……（payload 里 option.render 指定）。
 * [type] 是开放集合：text / image / tone ……
 */
interface OptionRenderer : Keyed {
    @Composable
    fun Render(option: JsonObject, visual: OptionVisual, host: StepHost)
}
