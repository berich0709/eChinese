package com.echinese.feature.ai.scenario

import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ai.AiCorrection
import com.echinese.core.model.ai.AiMessage
import com.echinese.core.model.ai.AiRole
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 情景对话纯逻辑：`[goal:N]` 标记、全部完成判定、完成卡统计、推荐角标、文案表完整性。 */
class ScenarioLogicTest {
    @Test
    fun 目标标记解析_显示时去掉标记与空格() {
        assertEquals("好的，一份面条。", visibleScenarioText("[goal:1] 好的，一份面条。"))
        assertEquals("第一句。第二句。", visibleScenarioText("[goal:1] 第一句。[goal:2] 第二句。"))
        assertEquals("没有标记。", visibleScenarioText("没有标记。"))
    }

    @Test
    fun 流式回复里的半个标记先不显示() {
        assertEquals("", visibleScenarioText("[goa"))
        assertEquals("", visibleScenarioText("[goal:2"))
        assertEquals("", visibleScenarioText("[goal:3] "))
        assertEquals("好的", visibleScenarioText("[goal:1] 好的"))
    }

    @Test
    fun 目标序号解析_重复与非法值() {
        assertEquals(listOf(1, 2), goalNumbers("[goal:1] a [goal:2] b"))
        assertEquals(listOf(3), goalNumbers("[goal:3]"))
        assertEquals(emptyList(), goalNumbers("没有标记"))
        assertEquals(emptyList(), goalNumbers("[goal:x]"))
    }

    @Test
    fun 全部完成判定_每个目标都出现() {
        val messages = listOf(
            assistant("[goal:1] 认识你很高兴！"),
            assistant("[goal:2] 我也是！"),
        )
        assertFalse(isScenarioComplete(messages, 3))
        assertEquals(setOf(1, 2), completedScenarioGoals(messages, 3))
        assertTrue(isScenarioComplete(messages + assistant("[goal:3] 我们练完了！"), 3))
    }

    @Test
    fun 完成判定_忽略用户消息里的标记_重复标记不重复计数() {
        val messages = listOf(
            user("[goal:3] 我自己打的"),
            assistant("[goal:1] a"),
            assistant("[goal:2] b"),
            assistant("[goal:1] 重复"),
            assistant("[goal:9] 越界"),
        )
        assertEquals(setOf(1, 2), completedScenarioGoals(messages, 3))
        assertFalse(isScenarioComplete(messages, 3))
        assertTrue(isScenarioComplete(messages + assistant("[goal:3] c"), 3))
    }

    @Test
    fun 空目标不算完成() {
        assertFalse(isScenarioComplete(listOf(assistant("[goal:1] a")), 0))
        assertTrue(completedScenarioGoals(listOf(assistant("[goal:1] a")), 0).isEmpty())
    }

    @Test
    fun 完成卡统计_句数纠正数用时() {
        val messages = listOf(
            assistant("opening", atMs = 1_000),
            user("我要茶", atMs = 2_000),
            assistant(
                "[goal:1] 好的，一杯茶。",
                atMs = 5_000,
                correction = AiCorrection(original = "我要茶", corrected = "我要一杯茶。"),
            ),
            user("多少钱", atMs = 7_000),
        )
        assertEquals(2, scenarioUserTurns(messages))
        assertEquals(1, scenarioCorrections(messages))
        assertEquals(6_000, scenarioElapsedMs(messages))
        assertEquals("0:06", formatScenarioDuration(scenarioElapsedMs(messages)))
    }

    @Test
    fun 时长格式_分秒与补零() {
        assertEquals("0:00", formatScenarioDuration(0))
        assertEquals("0:09", formatScenarioDuration(9_000))
        assertEquals("1:05", formatScenarioDuration(65_000))
        assertEquals("60:00", formatScenarioDuration(3_600_000))
    }

    @Test
    fun 提示我_取目标的中文说法前两条() {
        assertEquals(listOf("点一份菜", "要一杯茶"), scenarioHints(restaurant()))
        assertEquals(listOf("说出你的名字"), scenarioHints(intro(), limit = 1))
        assertEquals(emptyList(), scenarioHints(restaurant(goals = 0)))
    }

    @Test
    fun 情景文案表三语完整() {
        val problems = ScenarioStrings.problems()
        assertTrue(problems.isEmpty(), problems.joinToString())
    }

    @Test
    fun 单元里程碑完成才显示推荐() {
        val scenarios = listOf(intro(), restaurant())
        val done = tree(NodeState.Done(stars = 3))
        assertEquals(setOf("u2"), recommendedScenarioIds(done, scenarios))

        val available = tree(NodeState.Available)
        assertEquals(emptySet(), recommendedScenarioIds(available, scenarios))

        val inProgress = tree(NodeState.InProgress(progress = 0.5f))
        assertEquals(emptySet(), recommendedScenarioIds(inProgress, scenarios))
    }

    @Test
    fun 没有单元id或没有里程碑节点不推荐() {
        val scenarios = listOf(restaurant(unitId = null))
        assertEquals(emptySet(), recommendedScenarioIds(tree(NodeState.Done(3)), scenarios))

        val noMilestone = NodeTree(courseId = "hsk1", nodes = listOf(Node(id = "u2", type = "group")))
        assertEquals(emptySet(), recommendedScenarioIds(noMilestone, listOf(restaurant())))
    }

    private fun tree(state: NodeState) = NodeTree(
        courseId = "hsk1",
        nodes = listOf(
            Node(id = "u2", type = "group", title = localized("Di restoran", "At the restaurant", "在饭馆")),
            Node(id = "u2c", type = "milestone", parentId = "u2"),
        ),
        states = mapOf("u2c" to state),
    )

    private fun intro() = AiScenario(
        id = "u1",
        title = localized("Perkenalan", "Introducing yourself", "自我介绍"),
        aiRole = localized("Teman baru", "New classmate", "新同学"),
        userRole = localized("Murid", "Student", "学生"),
        goals = listOf(
            localized("Sebutkan namamu", "Say your name", "说出你的名字"),
            localized("Sebutkan asal negaramu", "Say which country you are from", "说出你的国家"),
        ),
        opening = "你好！我叫林安，是新同学。",
        unitId = "u1",
    )

    private fun restaurant(unitId: String? = "u2", goals: Int = 3) = AiScenario(
        id = "u2",
        title = localized("Di restoran", "At the restaurant", "在饭馆"),
        aiRole = localized("Pelayan", "Waiter", "服务员"),
        userRole = localized("Pelanggan", "Customer", "顾客"),
        goals = listOf(
            localized("Pesan satu hidangan", "Order a dish", "点一份菜"),
            localized("Minta secangkir teh", "Ask for a cup of tea", "要一杯茶"),
            localized("Tanyakan harganya", "Ask the price", "问价格"),
        ).take(goals),
        opening = "欢迎光临！这是菜单。",
        unitId = unitId,
    )

    private fun assistant(text: String, atMs: Long = 0, correction: AiCorrection? = null) =
        AiMessage(id = "a$atMs", role = AiRole.Assistant, text = text, atMs = atMs, correction = correction)

    private fun user(text: String, atMs: Long = 0) =
        AiMessage(id = "u$atMs", role = AiRole.User, text = text, atMs = atMs)

    private fun localized(id: String, en: String, zh: String) =
        LocalizedText.of(Langs.ID to id, Langs.EN to en, Langs.ZH to zh)
}
