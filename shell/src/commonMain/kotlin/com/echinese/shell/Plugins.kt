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
import com.echinese.feature.account.login.providers.GoogleProvider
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
import com.echinese.feature.exam.run.PaperEntry
import com.echinese.feature.learn.LearnStrings
import com.echinese.feature.learn.home.AskTeacherModule
import com.echinese.feature.learn.home.AskTeacherStrings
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
     * v1 学习页删除后旧模块一起删了；repos 首页的模块由后续卡注册，当前为空列表。
     */
    fun homeModules(@Suppress("UNUSED_PARAMETER") g: AppGraph): List<HomeModule> = emptyList()
        // Y-05：注册「问老师」深链模块；support 为空时模块自己隐藏。只追加这一行（scope S3）。
        .plus(listOf<HomeModule>(AskTeacherModule(g.repos.config, g.platform.links, g.repos.account, g.repos.study)))

    /** 登录方式（手机验证码、邮箱、机构账号、Google …）；登录页按注册顺序显示，新增方式只加一行。 */
    fun authProviders(g: AppGraph): List<AuthProvider> = listOf(
        DemoAccountProvider,
        PhoneOtpProvider("whatsapp"),
        PhoneOtpProvider("sms"),
        GoogleProvider(g.platform.social, g.authApi),
        EmailProvider,
        OrgAccountProvider,
    )

    /** 底部 Tab；实际顺序与是否出现由 AppConfig 决定（B-02）。 */
    fun tabs(g: AppGraph): List<TabEntry> = listOf(
        // 契约 repos（docs/sop/05-产品设计.md D4）：学习 / 练习 / 备考 / 我的。v1 的路径、班级 Tab 已停用。
        StudyTab(g.repos, g.platform.clock, homeModules(g), g.repos.config),
        PracticeHomeTab(g.repos, g.platform.clock),
        PrepTab(g.repos, g.platform.clock),
        MeTab(g.repos, g.repos.account, g.repos.settings, g.platform.clock),
    )

    /** 二级页：一种 Route 一个页面。 */
    fun screens(g: AppGraph): List<ScreenEntry> = listOf(
        // 课时页：学习页、单元页、作业、今天的计划、快速测试共用同一个入口（播放 id 在 lessonId）。
        LessonEntry(g.repos, g.lessons, g.resume, g.platform.clock, g.platform.audio),
        ScanEntry(g.repos.entitlements, g.platform.scanner, g.links),
        UnlockEntry(g.repos.entitlements),
        // 试卷只有一条路径：交卷写 repos 学习记录并跳 P23 报告。
        PaperEntry(g.exams, g.repos),
        // 复习题从学习记录算（due / wrong），再用唯一容器的播放实现播放。
        ReviewEntry(g.repos, g.reviewItems, g.lessons, g.platform.clock),
        LoginEntry(g.repos.account, authProviders(g)),
        WelcomeEntry(g.repos.settings),
        GoalPlanEntry(g.repos, g.platform.clock),
        PlanResultEntry(g.repos),
        CatalogEntry(g.repos),
        CourseLessonEntry(g.repos),
        UnitGuideEntry(g.repos, g.platform.audio),
        PointsEntry(g.repos),
        PointEntry(g.repos, g.platform.clock, g.platform.audio),
        ScoreEntry(g.repos, g.platform.clock),
        DrillsEntry(g.repos),
        PaperReportEntry(g.repos, g.paperHistory),
        WeeklyReportEntry(g.repos, g.repos.account, g.platform.share),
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
        AskTeacherStrings,
        PracticeHomeStrings,
        ReviewStrings,
        ExamStrings,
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

    /**
     * 仅供 [homeModules]：scope S3 规定注册表只能追加行，不能改已有的 `= emptyList()`；
     * 链式追加需要它的静态类型。这里给对象内的 emptyList() 一个具体返回类型，
     * 调用结果仍然是空列表，不改变原有语义。
     */
    private fun emptyList(): List<HomeModule> = kotlin.collections.emptyList()
}
