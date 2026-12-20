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
dependencies { implementation(project(":core:data")); implementation(project(":core:ai")) }
