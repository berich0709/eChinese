plugins { id("echinese.compose"); id("echinese.serialization") }

kotlin { sourceSets { commonMain.dependencies { api(project(":core:model")); api(project(":core:designsystem")); api(project(":core:platform")) } } }
