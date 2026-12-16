package com.echinese.engine.scoring.rules

import com.echinese.engine.scoring.api.ScoringRule
import com.echinese.engine.scoring.rules.pending.RemoteRule
import com.echinese.engine.scoring.rules.pending.TeacherRule
import com.echinese.engine.scoring.rules.stroke.StrokeRule

/**
 * 内置判分规则清单。新增规则：新建一个 object，再在这里加一项（只允许新增行）。
 */
fun builtInRules(): List<ScoringRule> = listOf(
    ExactRule,
    OrderRule,
    SetRule,
    PerBlankRule,
    NumericRule,
    StrokeRule,
    RemoteRule,
    TeacherRule,
    PerRowRule,
    ClozeRule,
)
