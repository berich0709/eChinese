// 根项目约定：注册 checkModuleRules（规则见 ModuleRules.kt）。
val collectedEdges = mutableListOf<String>()
val collectedSdkHits = mutableListOf<String>()

subprojects {
    val p = this
    configurations.configureEach {
        val conf = this
        val n = conf.name
        if (!(n.endsWith("Implementation", ignoreCase = true) || n.endsWith("Api", ignoreCase = true))) return@configureEach
        conf.dependencies.configureEach {
            val d = this
            if (d is ProjectDependency) {
                collectedEdges += "${p.path}|${d.path}|$n"
            } else if (ModuleRules.layerOf(p.path) != "androidApp" && ModuleRules.sdkGroups.any { g -> d.group?.startsWith(g) == true }) {
                collectedSdkHits += "${p.path} → ${d.group}:${d.name}（$n）"
            }
        }
    }
}

tasks.register<CheckModuleRulesTask>("checkModuleRules") {
    group = "verification"
    description = "检查模块依赖规则 R1–R7"
    edges.set(provider { collectedEdges.toList() })
    sdkHits.set(provider { collectedSdkHits.toList() })
}
