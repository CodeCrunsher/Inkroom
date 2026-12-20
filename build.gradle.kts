plugins {
    alias(libs.plugins.application) apply false
    alias(libs.plugins.library) apply false
    alias(libs.plugins.android) apply false
    alias(libs.plugins.compose) apply false
}

val ktlint by configurations.creating {
    attributes.attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED))
}
dependencies { ktlint(libs.ktlint) }
listOf("ktlintCheck", "ktlintFormat").forEach { taskName ->
    tasks.register<JavaExec>(taskName) {
        classpath = ktlint
        mainClass.set("com.pinterest.ktlint.Main")
        if (taskName == "ktlintFormat") args("-F")
        args("**/src/**/*.kt")
    }
}
