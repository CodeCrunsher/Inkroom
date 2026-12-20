pluginManagement {
    repositories {
        google { content { includeGroupByRegex("com[.]android.*"); includeGroupByRegex("androidx.*"); includeGroupByRegex("com[.]google[.]testing.*") } }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com[.]android.*")
                includeGroupByRegex("com[.]google[.](android|mlkit|firebase|testing).*")
            }
        }
        mavenCentral()
    }
}
rootProject.name = providers.gradleProperty("productName").get()
include(":app", ":core:ink", ":core:pdf", ":core:data", ":core:recognition", ":core:ai", ":core:ui",
    ":feature:library", ":feature:editor", ":feature:signing", ":feature:audio", ":feature:search", ":feature:settings")
