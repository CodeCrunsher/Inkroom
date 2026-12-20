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
    implementation(libs.ui)
    implementation(libs.material)
    implementation(project(":core:recognition"))
    implementation(libs.inkauthoring)
    implementation(libs.inkauthoringcompose)
    implementation(libs.inkbrush)
    implementation(libs.inkbrushcompose)
    implementation(libs.inkgeometry)
    implementation(libs.inkgeometrycompose)
    implementation(libs.inknativeloader)
    implementation(libs.inkrendering)
    implementation(libs.inkstorage)
    implementation(libs.inkstrokes)
}
