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
    api(libs.inkauthoring)
    api(libs.inkauthoringcompose)
    api(libs.inkbrush)
    api(libs.inkbrushcompose)
    api(libs.inkgeometry)
    api(libs.inkgeometrycompose)
    api(libs.inknativeloader)
    api(libs.inkrendering)
    api(libs.inkstorage)
    api(libs.inkstrokes)
}
dependencies { implementation(project(":core:data")) }
