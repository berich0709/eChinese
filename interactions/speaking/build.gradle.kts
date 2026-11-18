plugins { id("echinese.compose"); id("echinese.serialization") }

kotlin { sourceSets { commonMain.dependencies { implementation(project(":engine:step")) } } }
