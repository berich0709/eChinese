plugins { id("echinese.compose") }

kotlin { sourceSets { commonMain.dependencies { implementation(project(":core:model")) } } }
