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
        versionCode = 3
        versionName = "0.5.1-dev"
        resValue("string", "app_name", product)
        resValue("string", "app_package", "studio." + product.lowercase())
    }
    flavorDimensions += "services"
    productFlavors {
        create("local") { dimension = "services" }
        create("lab") {
            dimension = "services"
            applicationIdSuffix = ".lab"
            resValue("string", "app_package", "studio." + product.lowercase() + ".lab")
            minSdk = 26
            resValue("string", "app_name", "$product Lab")
        }
    }
    packaging.jniLibs.useLegacyPackaging = true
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
    implementation(project(":core:data"))
    implementation(project(":core:pdf"))
    implementation(project(":core:ai"))
    implementation(project(":core:ink"))
    implementation(project(":feature:editor"))
    implementation(project(":feature:audio"))
    implementation(project(":feature:library"))
    implementation(project(":feature:signing"))
    implementation(project(":feature:search"))
    implementation(libs.adaptive)
    implementation(libs.coroutines)
    "labImplementation"(libs.ocr)
    "labImplementation"(libs.scanner)
    "labImplementation"(libs.translate)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    implementation(libs.material)
    "labImplementation"(libs.digital)
    "labImplementation"(libs.nano)
    debugImplementation(libs.tooling)
}

tasks.register("runtimeInventory") {
    val target = layout.buildDirectory.file("runtime.tsv")
    doLast {
        val rows = listOf("local", "lab").flatMap { flavor ->
            configurations.getByName(flavor + "DebugRuntimeClasspath")
                .incoming.resolutionResult.allComponents.mapNotNull { dependency ->
                    val coordinate = dependency.id as? org.gradle.api.artifacts.component.ModuleComponentIdentifier
                    coordinate?.let { listOf(flavor, it.group, it.module, it.version).joinToString("\t") }
                }
        }
        target.get().asFile.apply {
            parentFile.mkdirs()
            writeText(rows.sorted().joinToString("\n"))
        }
    }
}
android.testOptions.unitTests.isIncludeAndroidResources = true

tasks.withType<Test>().configureEach {
    maxHeapSize = "2100m"
    System.getenv("ROBO_SDK")?.let {
        systemProperty("robolectric.dependency.dir", it)
        systemProperty("robolectric.offline", "true")
    }
}
val sqliteHost by configurations.creating
dependencies {
    sqliteHost(libs.sqliteHost) { isTransitive = false }
}
val hostOS = System.getProperty("os.name").lowercase()
val hostArch = if (System.getProperty("os.arch") in listOf("arm64","aarch64")) "arm64" else "x64"
val hostDir = when {
    "windows" in hostOS -> "windows"
    "mac" in hostOS -> "osx"
    else -> "linux"
} + "_" + hostArch
val testNativeDir = layout.buildDirectory.dir("test-native")
val extractTestSqlite by tasks.registering(Sync::class) {
    from({ zipTree(sqliteHost.singleFile) })
    include("natives/$hostDir/*")
    into(testNativeDir)
}
tasks.withType<Test>().configureEach {
    dependsOn(extractTestSqlite)
    systemProperty("java.library.path", testNativeDir.get().dir("natives/$hostDir").asFile.absolutePath)
}
