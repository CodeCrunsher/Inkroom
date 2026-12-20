plugins {
    alias(libs.plugins.library)
    alias(libs.plugins.android)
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
dependencies { api(project(":core:data")); api(project(":core:ink")); api(project(":core:pdf")); api(libs.coroutines) }
