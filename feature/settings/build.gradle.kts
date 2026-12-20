plugins {
    alias(libs.plugins.library)
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
}
android {
    namespace = "studio.paper" + project.path.replace(':', '.')
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig { minSdk = libs.versions.minSdk.get().toInt() }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
android.buildFeatures.compose = true
dependencies {
    implementation(project(":core:ui"))
    implementation(project(":core:ink"))
    implementation(project(":core:recognition"))
    implementation(libs.adaptive)
    implementation(libs.coroutines)
    implementation(libs.activity)
    testImplementation(libs.junit)
}
