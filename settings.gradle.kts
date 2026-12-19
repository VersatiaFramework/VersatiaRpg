rootProject.name = "VersatiaRpg"

pluginManagement {
    // The convention plugin every plugin of the engine applies; see build-logic/
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        // The Versatia artifacts are consumed from the local Maven repository (`./gradlew publishToMavenLocal` in each checkout)
        mavenLocal { content { includeGroup("dev.versatia") } }
        mavenCentral()
        // Needed to resolve the Paper API that VersatiaAPI exports
        maven("https://repo.papermc.io/repository/maven-public/")
        // Citizens, whose NPCs complete objectives of VersatiaRpg-Quests
        maven("https://maven.citizensnpcs.co/repo") { content { includeGroup("net.citizensnpcs") } }
        // InvUI is published only in its own repository; only the shops module shades it (relocated)
        maven("https://repo.xenondevs.xyz/releases/") { content { includeGroup("xyz.xenondevs.invui") } }
    }

    // Shared versions and the Versatia artifacts; versatiaVersion is set in gradle.properties
    versionCatalogs {
        create("libs") {
            from("dev.versatia:VersatiaCatalog:${providers.gradleProperty("versatiaVersion").get()}")
        }
    }
}

// One subproject per plugin; the plugin is named after the directory: characters is VersatiaRpg-Characters
include("characters", "combat", "stats", "items", "skills", "stealth", "economy", "quests", "shops")
