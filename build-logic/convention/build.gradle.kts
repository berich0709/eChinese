plugins { `kotlin-dsl` }

kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.gradle.kotlin)
    implementation(libs.gradle.compose.compiler)
    implementation(libs.gradle.serialization)
    implementation(libs.gradle.agp)
    implementation(libs.gradle.cmp)
    implementation(libs.gradle.sqldelight)
    implementation(libs.gradle.roborazzi)
}
