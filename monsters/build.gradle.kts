plugins {
    id("versatia-rpg-plugin")
}

// VersatiaAPI brings the Paper API and Kotlin, for compilation only: on the server these classes come from
// VersatiaCore (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.api)
    ksp(libs.versatia.ksp)
    // Soft dependencies on the server: money from VersatiaRpg-Economy, drops of VersatiaRpg-Items' types and the
    // regions of VersatiaRegions, where packs live
    compileOnly(project(":combat"))
    compileOnly(project(":economy"))
    compileOnly(project(":items"))
    compileOnly("dev.versatia:VersatiaRegions:${libs.versions.versatia.get()}")
    // /monsters, written with the CommandAPI Kotlin DSL, which the JAR carries; CommandAPI is a soft dependency
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    // SnakeYAML, which reads the monster files, and Adventure come with the Paper API, left to the test runtime classpath
    testImplementation(libs.paper.api)
    testRuntimeOnly(libs.junit.platform.launcher)
}
