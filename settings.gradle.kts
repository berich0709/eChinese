pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
        content {
            includeGroupByRegex("androidx.*")
            includeGroupByRegex("com\\.android.*")
            includeGroupByRegex("com\\.google.*")
        }
    }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
        content {
            includeGroupByRegex("androidx.*")
            includeGroupByRegex("com\\.android.*")
            includeGroupByRegex("com\\.google.*")
        }
    }
        mavenCentral()
    }
}
rootProject.name = "echinese"

// 21 个模块：见 docs/模块设计.md 第 2 章。新增模块需要 Claude 先更新模块设计与依赖规则。
include(
    ":core:model", ":core:data", ":core:designsystem", ":core:platform",
    ":engine:step", ":engine:scoring", ":engine:lesson", ":engine:exam",
    ":interactions:objective", ":interactions:cards", ":interactions:speaking",
    ":feature:account", ":feature:learn", ":feature:practice", ":feature:exam",
    ":feature:class", ":feature:commerce", ":feature:profile", ":feature:ai",
    ":shell", ":androidApp",
)
