rootProject.name = "build-logic"

// An included build reads only its own gradle.properties, so the framework version comes from the engine's
val versatiaVersion = java.util.Properties()
    .apply { file("../gradle.properties").reader().use(::load) }
    .getProperty("versatiaVersion")

dependencyResolutionManagement {
    repositories {
        mavenLocal { content { includeGroup("dev.versatia") } }
        mavenCentral()
        gradlePluginPortal()
    }

    // The Kotlin and KSP versions of the Gradle plugins come from the same catalog as everything else
    versionCatalogs {
        create("libs") {
            from("dev.versatia:VersatiaCatalog:$versatiaVersion")
        }
    }
}
