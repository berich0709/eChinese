plugins { id("echinese.compose") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:model"))
            implementation(project(":core:platform"))
            implementation(project(":core:data"))
            implementation(project(":core:designsystem"))
            implementation(project(":engine:lesson"))
        }
    }
}
