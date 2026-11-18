plugins { id("echinese.serialization") }

kotlin { sourceSets { commonMain.dependencies { implementation(project(":core:model")); implementation(project(":core:platform")) } } }
