plugins { id("echinese.kmp") }

kotlin { sourceSets { commonMain.dependencies { implementation(project(":core:model")) } } }
