package com.echinese.shell

import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.model.ext.AuthProvider
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.ui.done.LessonDoneStrings
import com.echinese.feature.account.onboard.GoalPlanEntry
import com.echinese.feature.account.login.AccountStrings
import com.echinese.feature.account.login.LoginEntry
import com.echinese.feature.account.login.providers.EmailProvider
import com.echinese.feature.account.login.providers.GoogleProvider
import com.echinese.feature.account.onboard.OnboardStrings
import com.echinese.feature.account.onboard.PlacementBook
import com.echinese.feature.account.onboard.PlacementIntroEntry
import com.echinese.feature.account.onboard.PlacementResultEntry
import com.echinese.feature.account.onboard.ZeroStartEntry
import com.echinese.feature.account.onboarding.OnboardingStrings
import com.echinese.feature.account.onboarding.WelcomeEntry
import com.echinese.feature.commerce.CommerceStrings
import com.echinese.feature.commerce.unlock.UnlockEntry
import com.echinese.feature.exam.ExamStrings
import com.echinese.feature.exam.books.BooksStrings
import com.echinese.feature.exam.books.DrillsBook
import com.echinese.feature.exam.books.PapersBook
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
import com.echinese.feature.practice.discover.AiChatEntry
import com.echinese.feature.practice.discover.AiTextEntry
import com.echinese.feature.practice.discover.DiscoverStrings
import com.echinese.feature.practice.discover.ExploreItemEntry
import com.echinese.feature.practice.discover.ExploreTab
import com.echinese.feature.practice.discover.VideoDemoEntry
import com.echinese.feature.practice.session.ReviewEntry
import com.echinese.feature.practice.session.ReviewStrings
import com.echinese.feature.practice.points.PointEntry
import com.echinese.feature.practice.points.PointsEntry
import com.echinese.feature.practice.points.PointsStrings
import com.echinese.feature.practice.studyroom.BookEntry
import com.echinese.feature.practice.studyroom.DictionaryBook
import com.echinese.feature.practice.studyroom.FavoritesBook
import com.echinese.feature.practice.studyroom.HanziBook
import com.echinese.feature.practice.studyroom.MistakesBook
import com.echinese.feature.practice.studyroom.PinyinBook
import com.echinese.feature.practice.studyroom.StudyRoomStrings
import com.echinese.feature.practice.studyroom.SyllabusBook
import com.echinese.feature.practice.studyroom.StudyRoomTab
import com.echinese.feature.practice.studyroom.WordsBook
import com.echinese.feature.profile.ProfileStrings
import com.echinese.feature.profile.me.MeTab
import com.echinese.feature.profile.me.MeStrings
import com.echinese.feature.profile.me.PurposeEntry
import com.echinese.feature.profile.me.SettingsEntry
import com.echinese.feature.profile.me.SettingsStrings
import com.echinese.feature.profile.me.WeeklyReportEntry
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
import com.echinese.interactions.cards.compositecard.CompositeCardPlugin
import com.echinese.interactions.cards.dialogue.DialoguePlugin
import com.echinese.interactions.cards.dialogue.DialogueStrings
import com.echinese.interactions.cards.explaincard.ExplainCardPlugin
import com.echinese.interactions.cards.sentence.SentencePlugin
import com.echinese.interactions.cards.sentence.SentenceStrings
import com.echinese.interactions.cards.wordcard.WordCardPlugin
import com.echinese.shell.ai.AiSlotStrings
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
        CompositeCardPlugin,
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
    fun homeModules(g: AppGraph): List<HomeModule> = listOf(
        // 「问老师」深链（需求池 18 一期）；AppConfig.support 为空时模块自己隐藏。
        AskTeacherModule(g.repos.config, g.platform.links, g.repos.account, g.repos.study),
    )

    /**
     * 登录方式：邮箱（自有后端，sop/22）与 Google（没配 client id 时自己隐藏）。
     * 手机验证码 / 机构账号 / 演示账号已按 2026-12-02 产品负责人意见下线，以后接时再加行。
     */
    fun authProviders(g: AppGraph): List<AuthProvider> = listOf(
        GoogleProvider(g.platform.social, g.authApi),
        EmailProvider(g.authApi),
    )

    /**
     * 书房里的书（BookType 插件）：积累层三本（错题本 / 生词本 / 收藏）+ 资料层四本（考纲 / 词典 / 拼音表 / 汉字表）
     * + 训练层两本（题型专项 / 模考）；书架上的哪些书、放在哪层由后端配置（BookSpec）决定。
     */
    fun books(g: AppGraph): List<BookType> = listOf(
        MistakesBook(g.repos),
        WordsBook(g.repos, g.platform.clock),
        FavoritesBook(g.repos),
        SyllabusBook(g.repos),
        DictionaryBook(g.repos),
        PinyinBook(g.repos, g.platform.audio),
        HanziBook(g.repos),
        DrillsBook(g.repos),
        PapersBook(g.repos),
        PlacementBook(g.repos),
    )

    /** 底部 Tab；实际顺序与是否出现由 AppConfig 决定（B-02）。 */
    fun tabs(g: AppGraph): List<TabEntry> = listOf(
        // 产品设计 v1 四个 Tab：学习 / 书房 / 探索 / 我的（docs/sop/19）。
        // 练习 Tab 已取消，旧探索 Tab 已下线（B-2），口语 Tab、考试 Tab 已下线（C-1 / B-3）：题型专项 / 模考是书房训练层的书。
        StudyTab(g.repos, g.platform.clock, homeModules(g), g.repos.config),
        // 书房：书桌 + 积累 / 资料 / 训练三层书架（产品设计 v1，docs/sop/19 第 05 节）。
        StudyRoomTab(g.repos, g.reviewItems, books(g)),
        // 探索（产品设计 v1）：AI 老师 + 情景对话 + 内容流；type = explore 由 AppConfig 决定位置。
        // 口语 Tab 已下线，情景对话从探索的「情景对话」进入（C-1）。
        ExploreTab(g.repos, g.ai),
        MeTab(g.repos, g.repos.account, g.repos.settings, g.platform.clock, links = g.platform.links),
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
        PlacementIntroEntry(g.repos),
        PlacementResultEntry(g.repos),
        // 零基础结果页：PlanResultRoute 只给定级结果用（Z-2）。
        ZeroStartEntry(g.repos),
        CatalogEntry(g.repos),
        CourseLessonEntry(g.repos),
        UnitGuideEntry(g.repos, g.platform.audio),
        PointsEntry(g.repos),
        // 书房里的书：BookRoute → 配置里的 BookSpec + 注册的 BookType，找不到时显示「暂不支持」。
        BookEntry(g.repos, books(g)),
        PointEntry(g.repos, g.platform.clock, g.platform.audio),
        ScoreEntry(g.repos, g.platform.clock),
        DrillsEntry(g.repos),
        PaperReportEntry(g.repos, g.paperHistory),
        WeeklyReportEntry(g.repos, g.repos.account, g.platform.share),
        // 学习目的面板（XLG-CS-6）：学习页与「我的」页共用的底部面板。
        PurposeEntry(g.repos),
        // AI 对话（free / ask / scenario/<id>）与探索内容详情（docs/sop/19 第 06 节）。
        AiChatEntry(g.ai, g.repos, g.platform.clock),
        // AI 课文（探索小工具，docs/sop/19 第 06 节）：生成 / 朗读 / 跟读 / 读后题。
        AiTextEntry(g.ai, g.repos, g.platform.audio),
        // 视频 Demo（探索 → Demo）：可点字幕、查词、讲解、总结、生词本（design/video-demo）。
        VideoDemoEntry(g.platform.audio),
        ExploreItemEntry(g.repos),
        // 设置页（我的 → 设置）：7 组；离线与存储跳 StorageRoute（E-1 注册页面）。
        SettingsEntry(g.repos, g.authApi, g.platform.links, g.platform.device.appVersionCode, g.onboarding),
    )

    val strings: List<StringTable> = listOf(
        CharComposeStrings,
        ComponentPickStrings,
        DesignStrings,
        LessonStrings,
        LessonDoneStrings,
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
        AiSlotStrings,
        LearnStrings,
        StudyStrings,
        AskTeacherStrings,
        DiscoverStrings,
        StudyRoomStrings,
        ReviewStrings,
        ExamStrings,
        BooksStrings,
        CommerceStrings,
        ProfileStrings,
        MeStrings,
        SettingsStrings,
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
