plugins { id("echinese.compose"); id("echinese.serialization") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":engine:step"))
            api(project(":engine:scoring"))
            implementation(project(":core:data"))
            implementation(project(":core:designsystem"))
        }
    }
}
