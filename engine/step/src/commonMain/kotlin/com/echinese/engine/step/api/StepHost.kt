package com.echinese.engine.step.api

import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.model.LangCode
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.MediaRef
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder

/**
 * 引擎提供给插件和题干块的能力。插件只能通过它和外部交互（不能直接访问数据层和平台）。
 * 新增能力一律带默认实现，已有插件不用改。
 */
interface StepHost {
    val mode: StepMode

    /** 讲解语言：释义、译文、解析用它取 LocalizedText。界面文案另用 LocalStrings。 */
    val explainLang: LangCode

    val motion: MotionLevel

    /** 拼音显示设置：all / new_words / off。 */
    val pinyinDisplay: String get() = "new_words"

    /**
     * 上报当前作答。null 表示没有可提交的答案（引擎据此禁用「检查」）。
     * 传入的必须是插件自己的作答类型 R。
     */
    fun onResponse(response: Any?)

    /** 请求立即提交（例如配对题全部连完、描红最后一笔完成）。 */
    fun requestSubmit()

    val audio: AudioPlayer
    val recorder: Recorder

    /** 把媒体引用解析成可加载的地址（本地缓存优先）。 */
    fun resolve(ref: MediaRef): String = ref.url

    /** 点字查词：查不到返回 null。 */
    suspend fun lookup(char: String): DictEntry? = null

    /** 记一条学习事件（如 lookup、skip）。Preview 模式下宿主会忽略。 */
    fun event(kind: String, extra: Map<String, String> = emptyMap()) {}

    fun haptic(kind: HapticKind) {}

    /** 按 option.render 查找选项渲染器（text / image / tone ……）；没有返回 null，插件自行降级为文字。 */
    fun optionRenderer(type: String): OptionRenderer? = null
}

enum class HapticKind { Tap, Success, Error }
