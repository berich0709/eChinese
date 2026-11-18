package com.echinese.shell

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepPlugin
import com.echinese.engine.step.fallback.FallbackStrings
import com.echinese.engine.step.stem.builtInOptions
import com.echinese.engine.step.stem.builtInStems
import com.echinese.engine.step.stem.component.ComponentStem
import com.echinese.engine.step.stem.image.ImageOption
import com.echinese.engine.step.stem.image.ImageStem
import com.echinese.engine.step.stem.image.ImageStrings
import com.echinese.engine.step.stem.lookup.LookupStrings
import com.echinese.engine.step.stem.passage.PassageStem
import com.echinese.engine.step.stem.passage.PassageStrings
import com.echinese.engine.step.stem.text.HanziTextStem
import com.echinese.engine.step.stem.tone.ToneContourOption
import com.echinese.interactions.cards.wordcard.WordCardPlugin
import com.echinese.shell.nav.NavStrings
import com.echinese.interactions.cards.wordcard.WordCardStrings
import com.echinese.interactions.objective.charcompose.CharComposePlugin
import com.echinese.interactions.objective.charcompose.CharComposeStrings
import com.echinese.interactions.objective.choice.SingleChoice
import com.echinese.interactions.objective.fillblank.FillBlankPlugin
import com.echinese.interactions.objective.fillblank.FillBlankStrings
import com.echinese.interactions.objective.match.MatchPlugin
import com.echinese.interactions.objective.match.MatchStrings
import com.echinese.interactions.objective.multichoice.MultiChoicePlugin
import com.echinese.interactions.objective.multichoice.MultiChoiceStrings
import com.echinese.interactions.objective.reorder.ReorderPlugin
import com.echinese.interactions.objective.reorder.ReorderStrings
import com.echinese.interactions.objective.stroketrace.StrokeTracePlugin
import com.echinese.interactions.objective.stroketrace.StrokeTraceStrings

/**
 * ★ 插件注册表：新增题型、题干块、选项渲染器、文案表都只在这里加一行（只允许新增行，./ci.sh scope 会检查）。
 * 这是唯一同时认识所有插件的地方（规则 R7）。
 */
object Plugins {
    val steps: List<StepPlugin<*, *>> = listOf(
        CharComposePlugin,
        SingleChoice,
        FillBlankPlugin,
        MatchPlugin,
        MultiChoicePlugin,
        ReorderPlugin,
        StrokeTracePlugin,
        WordCardPlugin,
    )

    val stems: List<StemRenderer> = builtInStems() + listOf(
        ComponentStem,
        HanziTextStem(),
        ImageStem,
        PassageStem,
    )

    val options: List<OptionRenderer> = builtInOptions() + listOf(
        ImageOption,
        ToneContourOption,
    )

    /** 底部 Tab；实际顺序与是否出现由 AppConfig 决定（B-02）。 */
    val tabs: List<TabEntry> = listOf(
    )

    /** 二级页：一种 Route 一个页面。 */
    val screens: List<ScreenEntry> = listOf(
    )

    val strings: List<StringTable> = listOf(
        CharComposeStrings,
        DesignStrings,
        LessonStrings,
        FallbackStrings,
        ReorderStrings,
        FillBlankStrings,
        MatchStrings,
        MultiChoiceStrings,
        StrokeTraceStrings,
        WordCardStrings,
        ImageStrings,
        LookupStrings,
        PassageStrings,
        NavStrings,
    )
}
