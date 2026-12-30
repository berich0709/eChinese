package com.echinese.shell

import com.echinese.core.designsystem.components.learner.LearnerFeedbackStrings
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.StringTable
import com.echinese.core.designsystem.slot.BookType
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.model.ext.AuthProvider
import com.echinese.engine.lesson.LessonStrings
import com.echinese.engine.lesson.ui.done.LessonDoneStrings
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
import com.echinese.feature.account.login.AccountRecoveryStrings
import com.echinese.feature.account.login.AccountStrings
import com.echinese.feature.account.login.LoginEntry
import com.echinese.feature.account.login.providers.EmailProvider
import com.echinese.feature.account.login.providers.GoogleProvider
import com.echinese.feature.account.onboard.CloudPlacementStrings
import com.echinese.feature.account.onboard.GoalPlanEntry
import com.echinese.feature.account.onboard.OnboardStrings
import com.echinese.feature.account.onboard.PlacementBook
import com.echinese.feature.account.onboard.PlacementIntroEntry
import com.echinese.feature.account.onboard.PlacementResultEntry
import com.echinese.feature.account.onboard.ZeroStartEntry
import com.echinese.feature.account.onboarding.OnboardingStrings
import com.echinese.feature.account.onboarding.WelcomeEntry
import com.echinese.feature.account.webonboard.LearnerOnboardingStrings
import com.echinese.feature.account.webonboard.OnboardingFlowEntry
import com.echinese.feature.commerce.CommerceStrings
import com.echinese.feature.commerce.unlock.UnlockEntry
import com.echinese.feature.exam.ExamStrings
import com.echinese.feature.exam.books.BooksStrings
import com.echinese.feature.exam.books.DrillsBook
import com.echinese.feature.exam.books.PapersBook
import com.echinese.feature.exam.hall.AttemptReviewEntry
import com.echinese.feature.exam.hall.ExamDetailEntry
import com.echinese.feature.exam.hall.ExamHallStrings
import com.echinese.feature.exam.hall.ExamNoticeEntry
import com.echinese.feature.exam.hall.ExamTab
import com.echinese.feature.exam.hall.LearnerExamStrings
import com.echinese.feature.exam.hall.OnlineExamEntry
import com.echinese.feature.exam.prep.DrillsEntry
import com.echinese.feature.exam.prep.ExamPrepEntry
import com.echinese.feature.exam.prep.ExamPrepStrings
import com.echinese.feature.exam.prep.PaperReportEntry
import com.echinese.feature.exam.prep.PrepStrings
import com.echinese.feature.exam.prep.ScoreEntry
import com.echinese.feature.exam.run.PaperEntry
import com.echinese.feature.learn.LearnStrings
import com.echinese.feature.learn.catalog.CatalogEntry
import com.echinese.feature.learn.catalog.CatalogStrings
import com.echinese.feature.learn.catalog.UnitGuideEntry
import com.echinese.feature.learn.courses.CoursesSquareEntry
import com.echinese.feature.learn.courses.CoursesStrings
import com.echinese.feature.learn.courses.CoursesTab
import com.echinese.feature.learn.courses.LearnerCoursesStrings
import com.echinese.feature.learn.feedback.FeedbackStrings
import com.echinese.feature.learn.feedback.QuestionFeedbackEntry
import com.echinese.feature.learn.home.AskTeacherModule
import com.echinese.feature.learn.home.AskTeacherStrings
import com.echinese.feature.learn.lesson.DemoLessonEntry
import com.echinese.feature.learn.lesson.LessonEntry
import com.echinese.feature.learn.lessonpage.CourseLessonEntry
import com.echinese.feature.learn.lessonpage.LessonPageStrings
import com.echinese.feature.learn.paths.LearningPathEntry
import com.echinese.feature.learn.paths.LearningPathStrings
import com.echinese.feature.learn.search.GlobalSearchEntry
import com.echinese.feature.learn.search.GlobalSearchStrings
import com.echinese.feature.learn.study.HomeV6Strings
import com.echinese.feature.learn.study.LearnerDiscoveryStrings
import com.echinese.feature.learn.study.LearnerHomeStrings
import com.echinese.feature.learn.study.StudyStrings
import com.echinese.feature.learn.study.StudyTab
import com.echinese.feature.practice.discover.AiChatEntry
import com.echinese.feature.practice.discover.AiTextEntry
import com.echinese.feature.practice.discover.DiscoverStrings
import com.echinese.feature.practice.discover.ExploreItemEntry
import com.echinese.feature.practice.discover.ExploreTab
import com.echinese.feature.practice.discover.VideoDemoEntry
import com.echinese.feature.practice.microreview.MicroReviewStrings
import com.echinese.feature.practice.points.PointEntry
import com.echinese.feature.practice.points.PointsEntry
import com.echinese.feature.practice.points.PointsStrings
import com.echinese.feature.practice.reviewtab.MicroReviewEntry
import com.echinese.feature.practice.reviewtab.MistakesEntry
import com.echinese.feature.practice.reviewtab.ReviewMistakesStrings
import com.echinese.feature.practice.reviewtab.ReviewTab
import com.echinese.feature.practice.reviewtab.VocabBookEntry
import com.echinese.feature.practice.reviewtab.VocabBookStrings
import com.echinese.feature.practice.session.ReviewEntry
import com.echinese.feature.practice.session.ReviewStrings
import com.echinese.feature.practice.speaking.SpeakingHubEntry
import com.echinese.feature.practice.speaking.SpeakingHubStrings
import com.echinese.feature.practice.studyroom.BookEntry
import com.echinese.feature.practice.studyroom.DictionaryBook
import com.echinese.feature.practice.studyroom.FavoritesBook
import com.echinese.feature.practice.studyroom.HanziBook
import com.echinese.feature.practice.studyroom.MistakesBook
import com.echinese.feature.practice.studyroom.PinyinBook
import com.echinese.feature.practice.studyroom.StudyRoomStrings
import com.echinese.feature.practice.studyroom.StudyRoomTab
import com.echinese.feature.practice.studyroom.SyllabusBook
import com.echinese.feature.practice.studyroom.WordsBook
import com.echinese.feature.profile.ProfileStrings
import com.echinese.feature.profile.learnerme.FigmaThemeAndNotifStrings
import com.echinese.feature.profile.learnerme.LearnerMeStrings
import com.echinese.feature.profile.learnerme.LearnerMeTab
import com.echinese.feature.profile.learnerme.NotificationsEntry
import com.echinese.feature.profile.learnerme.OfflinePacksEntry
import com.echinese.feature.profile.learnerme.StaticPageEntry
import com.echinese.feature.profile.learnerme.ThemeStoreEntry
import com.echinese.feature.profile.me.MeStrings
import com.echinese.feature.profile.me.MeV6Strings
import com.echinese.feature.profile.me.PurposeEntry
import com.echinese.feature.profile.me.SettingsEntry
import com.echinese.feature.profile.me.SettingsStrings
import com.echinese.feature.profile.me.WeeklyReportEntry
import com.echinese.feature.profile.notifications.NotificationsStrings
import com.echinese.feature.profile.security.AccountSecurityEntry
import com.echinese.feature.profile.security.AccountSecurityExtStrings
import com.echinese.feature.profile.security.AccountSecurityStrings
import com.echinese.interactions.cards.compositecard.CompositeCardPlugin
import com.echinese.interactions.cards.dialogue.DialoguePlugin
import com.echinese.interactions.cards.dialogue.DialogueStrings
import com.echinese.interactions.cards.explaincard.ExplainCardPlugin
import com.echinese.interactions.cards.sentence.SentencePlugin
import com.echinese.interactions.cards.sentence.SentenceStrings
import com.echinese.interactions.cards.wordcard.WordCardPlugin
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
import com.echinese.interactions.objective.writing.WritingPromptPlugin
import com.echinese.interactions.objective.writing.WritingPromptStrings
import com.echinese.interactions.speaking.record.RecordPlugin
import com.echinese.interactions.speaking.record.RecordStrings
import com.echinese.shell.ai.AiSlotStrings
import com.echinese.shell.nav.NavStrings
import com.echinese.shell.scan.ScanEntry
import com.echinese.shell.scan.ScanStrings

/**
 * ★ 插件注册表：唯一同时认识所有插件的地方（规则 R7）。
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
        WritingPromptPlugin,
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

    fun homeModules(g: AppGraph): List<HomeModule> = listOf(
        AskTeacherModule(g.repos.config, g.platform.links, g.repos.account, g.repos.study),
    )

    fun authProviders(g: AppGraph): List<AuthProvider> = listOf(
        GoogleProvider(g.platform.social, g.authApi),
        EmailProvider(g.authApi),
    )

    fun books(g: AppGraph): List<BookType> = listOf(
        MistakesBook(g.repos, g.repos.cloudLearning),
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

    /** 底部四栏主导航（默认 `首页 / 课程 / 考试 / 我的`，保留书房 / 探索 / 复习供远端配置按需启用）。 */
    fun tabs(g: AppGraph): List<TabEntry> = listOf(
        StudyTab(g.repos, g.platform.clock, homeModules(g), g.repos.config, g.platform.device.online),
        CoursesTab(g.repos),
        ReviewTab(g.repos, g.platform.clock, g.platform.device.online),
        ExamTab(g.repos, g.platform.clock),
        LearnerMeTab(
            repos = g.repos,
            clock = g.platform.clock,
            onlineFlow = g.platform.device.online,
            onboarding = g.onboarding,
            authApi = g.authApi,
            avatarPicker = g.platform.avatarPicker,
            media = g.platform.media,
        ),
        StudyRoomTab(g.repos, g.reviewItems, books(g)),
        ExploreTab(g.repos, g.ai),
    )

    /** 二级页：一种 Route 严格对应一个 ScreenEntry。 */
    fun screens(g: AppGraph): List<ScreenEntry> = listOf(
        LessonEntry(g.repos, g.lessons, g.resume, g.platform.clock, g.platform.audio, g.platform.media, g.platform.recorder),
        ScanEntry(g.repos.entitlements, g.platform.scanner, g.links),
        UnlockEntry(g.repos.entitlements),
        PaperEntry(g.exams, g.repos),
        ReviewEntry(g.repos, g.reviewItems, g.lessons, g.platform.clock),
        LoginEntry(g.repos.account, authProviders(g), g.authApi),
        WelcomeEntry(g.repos.settings, cloudModeEnabled = g.cloudModeEnabled),
        GoalPlanEntry(g.repos, g.platform.clock),
        PlacementIntroEntry(g.repos, g.platform.audio, g.platform.clock),
        PlacementResultEntry(g.repos, g.repos.cloudPlacement),
        ZeroStartEntry(g.repos),
        CatalogEntry(g.repos, g.platform.media),
        CourseLessonEntry(g.repos),
        UnitGuideEntry(g.repos, g.platform.audio),
        PointsEntry(g.repos),
        BookEntry(g.repos, books(g)),
        PointEntry(g.repos, g.platform.clock, g.platform.audio),
        ScoreEntry(g.repos, g.platform.clock),
        DrillsEntry(g.repos),
        PaperReportEntry(g.repos, g.paperHistory),
        WeeklyReportEntry(g.repos, g.repos.account, g.platform.share),
        PurposeEntry(g.repos),
        AiChatEntry(g.ai, g.repos, g.platform.clock),
        AiTextEntry(g.ai, g.repos, g.platform.audio),
        VideoDemoEntry(g.platform.audio),
        ExploreItemEntry(g.repos),
        SettingsEntry(g.repos, g.authApi, g.platform.links, g.platform.device.appVersionCode, g.onboarding),
        AccountSecurityEntry(g.repos.account, g.repos.settings, g.authApi, g.platform.share),
        CoursesSquareEntry(g.repos, g.repos.cms),
        ExamPrepEntry(g.repos, g.platform.audio, g.platform.media),
        OnlineExamEntry(g.exams, g.repos, g.platform.media, g.platform.clock, g.repos.cloudLearningAi),
        QuestionFeedbackEntry(),
        DemoLessonEntry(g.repos, g.lessons),
        MistakesEntry(g.repos, g.platform.clock),
        ExamDetailEntry(g.repos),
        ExamNoticeEntry(g.repos, g.platform.audio),
        AttemptReviewEntry(g.repos),
        OnboardingFlowEntry(g.repos, g.onboarding),
        StaticPageEntry(g.repos),
        GlobalSearchEntry(g.repos, g.platform.audio),
        SpeakingHubEntry(g.repos, g.platform.audio, g.platform.recorder),
        MicroReviewEntry(g.repos, g.platform.clock, g.platform.device.online),
        VocabBookEntry(g.repos, g.platform.clock, g.platform.audio),
        ThemeStoreEntry(g.repos),
        LearningPathEntry(g.repos),
        NotificationsEntry(g.repos, g.platform.clock),
        OfflinePacksEntry(g.repos, g.platform.media),
    )

    val strings: List<StringTable> = listOf(
        CharComposeStrings,
        ComponentPickStrings,
        DesignStrings,
        LearnerFeedbackStrings,
        LessonStrings,
        LessonDoneStrings,
        FallbackStrings,
        ReorderStrings,
        FillBlankStrings,
        MatchStrings,
        MultiChoiceStrings,
        TrueFalseStrings,
        WritingPromptStrings,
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
        HomeV6Strings,
        CoursesStrings,
        ExamHallStrings,
        ExamPrepStrings,
        MeV6Strings,
        AccountSecurityStrings,
        NotificationsStrings,
        MicroReviewStrings,
        FeedbackStrings,
        AccountSecurityExtStrings,
        AccountRecoveryStrings,
        LearnerHomeStrings,
        LearnerDiscoveryStrings,
        LearningPathStrings,
        LearnerCoursesStrings,
        ReviewMistakesStrings,
        LearnerExamStrings,
        LearnerMeStrings,
        LearnerOnboardingStrings,
        CloudPlacementStrings,
        GlobalSearchStrings,
        SpeakingHubStrings,
        VocabBookStrings,
        FigmaThemeAndNotifStrings,
    )
}
