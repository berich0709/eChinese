package com.echinese.interactions.objective.match

import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 配对的一侧。同一个 payload 里左右两列的 id 全局唯一，因此 [MatchSelection.id] 不会歧义。 */
enum class MatchSide { Left, Right }

/** match 插件的三种布局：pairs = 左右两列配对；pool = 多道问句共用一组回答（句库匹配）；rows = 候选 + 行（新版配对）。 */
enum class MatchLayout { Pairs, Pool, Rows }

/** 当前选中的单元。点另一边时用它组成一对。 */
data class MatchSelection(val side: MatchSide, val id: String)

/** 一对完成配对：[left] 是左列 id，[right] 是右列 id。 */
data class MatchPair(val left: String, val right: String)

/**
 * match 作答。pairs 布局用 [pairs]，编码为 {answer:[[l,r],…]} 交给 set 规则；
 * pool 布局用 [blanks]（按问句顺序，未作答为 null），编码为 {blanks:[…]} 交给 per_blank 规则；
 * rows 布局用 [rows]（行 id → 候选 id，只含非示例行），编码为 {rows:{…}} 交给 per_row 规则。
 */
data class MatchResponse(
    val pairs: List<MatchPair> = emptyList(),
    val blanks: List<String?> = emptyList(),
    val rows: Map<String, String> = emptyMap(),
) {
    /** 有 blanks 就是 pool 作答；pool 没有作答时会由插件上报 null，不会走到编码。 */
    val isPool: Boolean get() = blanks.isNotEmpty()

    /** 有 rows 就是新版 rows 作答；没有作答时会由插件上报 null，不会走到编码。 */
    val isRows: Boolean get() = rows.isNotEmpty()
}

/** 插件自己的界面状态：临时选择、刚点错的两项（用于抖动）和抖动计数。 */
data class MatchUiState(
    val selected: MatchSelection? = null,
    val wrong: Set<String> = emptySet(),
    val shakeTick: Int = 0,
)

/**
 * 一个单元。除 id 外原样保留 JSON，内容交给选项渲染器（text / image / audio / tone …）。
 * [key] 是学习模式的即时反馈用配对键：左右两项 key 相同即为一对；没有 key 时退回检查后判对错。
 */
data class MatchItem(val id: String, val raw: JsonObject) {
    val render: String get() = raw.string("render") ?: "text"
    val text: String? get() = raw.string("text")
    val pinyin: String? get() = raw.string("pinyin")?.takeIf { it.isNotBlank() }
    val key: String? get() = raw.string("key")
}

/**
 * rows 布局的一行：行本身是 [MatchItem]（内容交给选项渲染器），
 * [example] 示例行显示答案、不计分、不编号；[correctCandidateId] 只有示例行带（预填答案）。
 */
data class MatchRow(
    val item: MatchItem,
    val example: Boolean = false,
    val correctCandidateId: String? = null,
) {
    val id: String get() = item.id
}

/**
 * 配对 payload。pairs 布局的 [left] / [right] 是左右两列；
 * pool 布局的 [left] 是问句、[right] 是共用回答（按题目数据给出的顺序展示，不洗牌，保证截图和回看稳定）；
 * rows 布局用 [candidates]（可复用的候选，按作者顺序展示）和 [rows]（每行一个槽位，示例行预填答案）。
 */
data class MatchPayload(
    val left: List<MatchItem> = emptyList(),
    val right: List<MatchItem> = emptyList(),
    val layout: MatchLayout = MatchLayout.Pairs,
    val candidates: List<MatchItem> = emptyList(),
    val rows: List<MatchRow> = emptyList(),
) {
    val isPool: Boolean get() = layout == MatchLayout.Pool

    val isRows: Boolean get() = layout == MatchLayout.Rows

    fun items(side: MatchSide): List<MatchItem> = if (side == MatchSide.Left) left else right

    fun contains(selection: MatchSelection): Boolean = item(selection) != null

    fun item(selection: MatchSelection): MatchItem? = items(selection.side).firstOrNull { it.id == selection.id }

    /** 所有单元都带配对键时，学习模式可以边点边判（考试模式仍然只看 host.mode）。只用于 pairs 布局。 */
    val keyed: Boolean
        get() = layout == MatchLayout.Pairs && left.isNotEmpty() && right.isNotEmpty() &&
            left.all { it.key != null } && right.all { it.key != null }
}

/** 点一个单元之后要做的事：改选择、连成一对、点错抖动，或忽略（已配对 / 数据里没有）。 */
internal sealed interface MatchOutcome {
    data class Select(val selection: MatchSelection?) : MatchOutcome

    data class Connect(val response: MatchResponse) : MatchOutcome

    /** 即时反馈判定 key 不同：不记录这一对，两项抖动后由界面取消选择。 */
    data class Reject(val first: MatchSelection, val second: MatchSelection) : MatchOutcome

    data object Ignore : MatchOutcome
}

/**
 * 配对的纯逻辑（不依赖 Compose，单测直接覆盖）：
 * 选择切换、即时配对键判定、连成一对、全部配对完成的判定，以及从 set 判分结果里读标准答案对。
 *
 * [immediate] 为 true（学习模式 + 数据带 key）时，左右两项 key 不同直接 [MatchOutcome.Reject]，
 * 不产生作答、可以重试；为 false（考试模式或数据没有 key）时只要两边各点一个就形成一对，
 * 对错在检查后由 [expectedPairs]（判分结果 detail.expected）标出。
 */
internal object MatchLogic {
    fun tap(
        payload: MatchPayload,
        response: MatchResponse,
        selected: MatchSelection?,
        tapped: MatchSelection,
        immediate: Boolean = false,
    ): MatchOutcome {
        if (!payload.contains(tapped)) return MatchOutcome.Ignore
        val used = pairedIds(response)
        // 已经配对成功的单元不能再点（原型 .mi.done 也关掉了点击）
        if (tapped.id in used) return MatchOutcome.Ignore
        if (selected == null) return MatchOutcome.Select(tapped)
        // 再点一次已选中的单元 = 取消选择
        if (selected == tapped) return MatchOutcome.Select(null)
        // 同一边再点 = 换选
        if (selected.side == tapped.side) return MatchOutcome.Select(tapped)
        // 选择已经过期（例如草稿恢复）时退回到重新选择，不产生非法作答
        if (!payload.contains(selected) || selected.id in used) return MatchOutcome.Select(tapped)

        if (immediate) {
            val firstKey = payload.item(selected)?.key
            val secondKey = payload.item(tapped)?.key
            if (firstKey != null && secondKey != null && firstKey != secondKey) {
                return MatchOutcome.Reject(selected, tapped)
            }
        }

        val left = if (selected.side == MatchSide.Left) selected.id else tapped.id
        val right = if (selected.side == MatchSide.Right) selected.id else tapped.id
        return MatchOutcome.Connect(MatchResponse(response.pairs + MatchPair(left, right)))
    }

    /** 已经用掉的单元 id（左右两列合在一起，id 全局唯一）。 */
    fun pairedIds(response: MatchResponse): Set<String> =
        response.pairs.flatMapTo(mutableSetOf()) { listOf(it.left, it.right) }

    /** 全部左列单元都配上了才自动提交；右列多出来的干扰项不影响完成判定。只用于 pairs 布局。 */
    fun isComplete(payload: MatchPayload, response: MatchResponse): Boolean {
        if (payload.isPool) return false
        val leftPaired = response.pairs.mapTo(mutableSetOf()) { it.left }
        return payload.left.isNotEmpty() && payload.left.all { it.id in leftPaired }
    }

    /** 从 set 规则的结果里取标准答案对（detail.expected = [["l1","r3"],…]）。 */
    fun expectedPairs(result: ScoreResult?): Set<MatchPair> {
        val expected = ((result as? ScoreResult.Graded)?.detail?.get("expected") as? JsonArray) ?: return emptySet()
        return expected.mapNotNullTo(mutableSetOf()) { it.toMatchPair() }
    }

    /** 检查后：不在标准答案里的对就是错配。没有标准答案（未判分）时不标红。 */
    fun isWrong(pair: MatchPair, expected: Set<MatchPair>): Boolean =
        expected.isNotEmpty() && pair !in expected

    /**
     * 标准答案转文字：pairs 布局每对一行「左 — 右」；
     * pool 布局按问句顺序每行「问句 — 回答」；rows 布局每个计分行一行「行 — 候选」。数据不完整时返回 null。
     */
    fun answerText(payload: MatchPayload, expected: JsonElement): String? = when (payload.layout) {
        MatchLayout.Rows -> MatchRowsLogic.answerText(payload, expected)
        MatchLayout.Pool -> poolAnswerText(payload, expected)
        MatchLayout.Pairs -> pairsAnswerText(payload, expected)
    }

    private fun pairsAnswerText(payload: MatchPayload, expected: JsonElement): String? {
        val raw = expected as? JsonArray ?: return null
        if (raw.isEmpty()) return null
        val left = payload.left.associateBy { it.id }
        val right = payload.right.associateBy { it.id }
        val lines = raw.map { element ->
            val pair = element.toMatchPair() ?: return null
            val leftText = left[pair.left]?.answerLabel() ?: return null
            val rightText = right[pair.right]?.answerLabel() ?: return null
            "$leftText — $rightText"
        }
        return lines.joinToString("\n").takeIf { it.isNotEmpty() }
    }

    private fun poolAnswerText(payload: MatchPayload, expected: JsonElement): String? {
        val raw = expected as? JsonArray ?: return null
        if (raw.isEmpty() || raw.size != payload.left.size) return null
        val options = payload.right.associateBy { it.id }
        val lines = payload.left.mapIndexed { index, question ->
            val answerId = raw[index].firstAcceptedText() ?: return null
            val questionText = question.answerLabel() ?: return null
            val answerText = options[answerId]?.answerLabel() ?: return null
            "$questionText — $answerText"
        }
        return lines.joinToString("\n").takeIf { it.isNotEmpty() }
    }

    /** per_blank 的每个空可以是字符串，也可以是可接受答案数组；标准答案取第一个。 */
    private fun JsonElement.firstAcceptedText(): String? = when (this) {
        is JsonArray -> firstOrNull()?.let { element ->
            (element as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        }
        else -> (this as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }
}

/** 答案显示文字：text 是首选；图片等没有 text 的单元退回 label / imageAlt / alt。 */
internal fun MatchItem.answerLabel(): String? =
    text ?: raw.string("label") ?: raw.string("imageAlt") ?: altText(raw["alt"])

/** alt 可以是纯文本，也可以是 {id, en, zh}；answerText 拿不到讲解语言，取第一个非空值。 */
private fun altText(element: JsonElement?): String? = when (element) {
    is JsonObject -> element.entries.firstNotNullOfOrNull { (_, value) -> altText(value) }
    is JsonPrimitive -> element.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    else -> null
}

/** {"answer":[["l1","r3"]]} 里的一对；结构不对时返回 null，绝不崩溃。 */
internal fun JsonElement.toMatchPair(): MatchPair? {
    val pair = this as? JsonArray ?: return null
    val left = (pair.getOrNull(0) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val right = (pair.getOrNull(1) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    return MatchPair(left, right)
}

internal fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
