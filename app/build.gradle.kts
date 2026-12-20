plugins {
    alias(libs.plugins.application)
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
}

val product = providers.gradleProperty("productName").get()
require(product.matches(Regex("[A-Za-z][A-Za-z0-9]*")))
android {
    namespace = "studio.paper.app"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "studio." + product.lowercase()
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.0.1"
        resValue("string", "app_name", product)
    }
    flavorDimensions += "services"
    productFlavors {
        create("local") { dimension = "services" }
        create("lab") {
            dimension = "services"
            applicationIdSuffix = ".lab"
            minSdk = 26
            resValue("string", "app_name", "$product Lab")
        }
    }
    buildFeatures { compose = true; resValues = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation(project(":feature:settings"))
    implementation(project(":core:ui"))
    implementation(project(":core:recognition"))
    implementation(libs.activity)
    implementation(libs.material)
    "labImplementation"(libs.digital)
    "labImplementation"(libs.nano)
    debugImplementation(libs.tooling)
}
