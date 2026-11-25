package com.echinese.shell

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.engine.lesson.LessonStrings
import com.echinese.feature.account.onboard.GoalPlanEntry
import com.echinese.feature.account.login.AccountStrings
import com.echinese.feature.account.login.LoginEntry
import com.echinese.feature.account.login.providers.EmailProvider
import com.echinese.feature.account.login.providers.DemoAccountProvider
import com.echinese.feature.account.login.providers.OrgAccountProvider
import com.echinese.feature.account.login.providers.PhoneOtpProvider
import com.echinese.feature.account.onboard.OnboardStrings
import com.echinese.feature.account.onboard.PlanResultEntry
import com.echinese.feature.account.onboarding.OnboardingStrings
import com.echinese.feature.account.onboarding.WelcomeEntry
import com.echinese.feature.commerce.CommerceStrings
import com.echinese.feature.commerce.unlock.UnlockEntry
import com.echinese.feature.exam.ExamStrings
import com.echinese.feature.exam.prep.PrepTab
import com.echinese.feature.exam.prep.DrillsEntry
import com.echinese.feature.exam.prep.PaperReportEntry
import com.echinese.feature.exam.prep.PrepStrings
import com.echinese.feature.exam.prep.ScoreEntry
import com.echinese.feature.exam.quick.QuickCheckEntry
import com.echinese.feature.exam.quick.QuickCheckStrings
import com.echinese.feature.exam.run.PaperEntry
import com.echinese.feature.learn.LearnStrings
import com.echinese.feature.learn.catalog.CatalogEntry
import com.echinese.feature.learn.catalog.CatalogStrings
import com.echinese.feature.learn.catalog.UnitGuideEntry
import com.echinese.feature.learn.study.StudyTab
import com.echinese.feature.learn.lesson.LessonEntry
import com.echinese.feature.learn.lessonpage.CourseLessonEntry
import com.echinese.feature.learn.lessonpage.LessonPageStrings
import com.echinese.feature.learn.study.StudyStrings
import com.echinese.feature.practice.session.ReviewEntry
import com.echinese.feature.practice.session.ReviewStrings
import com.echinese.feature.practice.today.PracticeHomeStrings
import com.echinese.feature.practice.points.PointEntry
import com.echinese.feature.practice.points.PointsEntry
import com.echinese.feature.practice.points.PointsStrings
import com.echinese.feature.profile.ProfileStrings
import com.echinese.feature.profile.me.MeTab
import com.echinese.feature.profile.me.MeStrings
import com.echinese.feature.profile.me.WeeklyReportEntry
import com.echinese.feature.practice.today.PracticeHomeTab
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
import com.echinese.engine.step.stem.text.PromptTextStem
import com.echinese.engine.step.stem.tone.ToneContourOption
import com.echinese.interactions.cards.dialogue.DialoguePlugin
import com.echinese.interactions.cards.dialogue.DialogueStrings
import com.echinese.interactions.cards.explaincard.ExplainCardPlugin
import com.echinese.interactions.cards.sentence.SentencePlugin
import com.echinese.interactions.cards.sentence.SentenceStrings
import com.echinese.interactions.cards.wordcard.WordCardPlugin
import com.echinese.shell.nav.NavStrings
import com.echinese.shell.scan.ScanEntry
import com.echinese.shell.scan.ScanStrings
import com.echinese.interactions.cards.wordcard.WordCardStrings
import com.echinese.interactions.objective.charcompose.CharComposePlugin
import com.echinese.interactions.objective.charcompose.CharComposeStrings
import com.echinese.interactions.objective.choice.SingleChoice
import com.echinese.interactions.objective.componentpick.ComponentPickPlugin
import com.echinese.interactions.objective.componentpick.ComponentPickStrings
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
import com.echinese.interactions.objective.truefalse.TrueFalsePlugin
import com.echinese.interactions.objective.truefalse.TrueFalseStrings
import com.echinese.interactions.speaking.record.RecordPlugin
import com.echinese.interactions.speaking.record.RecordStrings

/**
 * ★ 插件注册表：新增题型、题干块、选项渲染器、文案表都只在这里加一行（只允许新增行，./ci.sh scope 会检查）。
 * 这是唯一同时认识所有插件的地方（规则 R7）。
 */
object Plugins {
    val steps: List<StepPlugin<*, *>> = listOf(
        CharComposePlugin,
        ComponentPickPlugin,
        SingleChoice,
        TrueFalsePlugin,
        FillBlankPlugin,
        MatchPlugin,
        MultiChoicePlugin,
        ReorderPlugin,
        StrokeTracePlugin,
        WordCardPlugin,
        SentencePlugin,
        DialoguePlugin,
        ExplainCardPlugin,
        RecordPlugin,
    )

    val stems: List<StemRenderer> = builtInStems() + listOf(
        ComponentStem,
        HanziTextStem(),
        ImageStem,
        PassageStem,
        PromptTextStem,
    )

    val options: List<OptionRenderer> = builtInOptions() + listOf(
        ImageOption,
        ToneContourOption,
    )

    /**
     * 学习页底部模块（daily_quest / review_due …），需要数据的从 graph 取。
     * v1 学习页删除后旧模块一起删了；v2 首页的模块由后续卡注册，当前为空列表。
     */
    fun homeModules(@Suppress("UNUSED_PARAMETER") g: AppGraph): List<HomeModule> = emptyList()

    /** 登录方式（手机验证码、邮箱、机构账号、Google …）；登录页按注册顺序显示，新增方式只加一行。 */
    fun authProviders(g: AppGraph): List<AuthProvider> = listOf(
        DemoAccountProvider,
        PhoneOtpProvider("whatsapp"),
        PhoneOtpProvider("sms"),
        EmailProvider,
        OrgAccountProvider,
    )

    /** 底部 Tab；实际顺序与是否出现由 AppConfig 决定（B-02）。 */
    fun tabs(g: AppGraph): List<TabEntry> = listOf(
        // 契约 v2（docs/sop/05-产品设计.md D4）：学习 / 练习 / 备考 / 我的。v1 的路径、班级 Tab 已停用。
        StudyTab(g.v2, g.platform.clock, homeModules(g), g.v2.config),
        PracticeHomeTab(g.v2, g.platform.clock),
        PrepTab(g.v2, g.platform.clock),
        MeTab(g.v2, g.v2.account, g.v2.settings, g.platform.clock),
    )

    /** 二级页：一种 Route 一个页面。 */
    fun screens(g: AppGraph): List<ScreenEntry> = listOf(
        // 课时页：学习页、单元页、作业、今天的计划、快速测试共用同一个入口（播放 id 在 lessonId）。
        LessonEntry(g.v2, g.lessons, g.resume, g.platform.clock, g.platform.audio),
        ScanEntry(g.v2.entitlements, g.platform.scanner, g.links),
        UnlockEntry(g.v2.entitlements),
        // 试卷只有一条路径：交卷写 v2 学习记录并跳 P23 报告。
        PaperEntry(g.exams, g.v2),
        // 快速测试仍用旧容器的定级卷 / 课程树（W-05 收口）；其余依赖走 v2。
        QuickCheckEntry(g.repos.papers, g.repos.courses, g.v2.settings, g.exams, g.localProgress),
        // 复习题仍由旧容器的 practiceLesson 编排（W-05 收口），账号 / 设置 / 学习记录走 v2。
        ReviewEntry(g.v2, g.repos.learning, g.lessons, g.platform.clock),
        LoginEntry(g.v2.account, authProviders(g)),
        WelcomeEntry(g.v2.settings),
        GoalPlanEntry(g.v2, g.platform.clock),
        PlanResultEntry(g.v2),
        CatalogEntry(g.v2),
        CourseLessonEntry(g.v2),
        UnitGuideEntry(g.v2, g.platform.audio),
        PointsEntry(g.v2),
        PointEntry(g.v2, g.platform.clock, g.platform.audio),
        ScoreEntry(g.v2, g.platform.clock),
        DrillsEntry(g.v2),
        PaperReportEntry(g.v2, g.paperHistory),
        WeeklyReportEntry(g.v2, g.v2.account, g.platform.share),
    )

    val strings: List<StringTable> = listOf(
        CharComposeStrings,
        ComponentPickStrings,
        DesignStrings,
        LessonStrings,
        FallbackStrings,
        ReorderStrings,
        FillBlankStrings,
        MatchStrings,
        MultiChoiceStrings,
        TrueFalseStrings,
        StrokeTraceStrings,
        WordCardStrings,
        SentenceStrings,
        DialogueStrings,
        ImageStrings,
        LookupStrings,
        PassageStrings,
        NavStrings,
        ScanStrings,
        LearnStrings,
        StudyStrings,
        PracticeHomeStrings,
        ReviewStrings,
        ExamStrings,
        QuickCheckStrings,
        CommerceStrings,
        ProfileStrings,
        MeStrings,
        AccountStrings,
        OnboardingStrings,
        OnboardStrings,
        RecordStrings,
        CatalogStrings,
        LessonPageStrings,
        PointsStrings,
        PrepStrings,
    )
}
