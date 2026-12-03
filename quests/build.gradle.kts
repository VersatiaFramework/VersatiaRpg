plugins {
    id("versatia-rpg-plugin")
}

// The starter brings VersatiaAPI (with the Paper API and Kotlin) and the Database module's API, for compilation
// only: on the server these classes come from VersatiaCore and the module's plugin (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.starter)
    ksp(libs.versatia.ksp)
    // VersatiaRpg-Characters is a soft dependency on the server: with it, every character runs quests of its own
    compileOnly(project(":characters"))
    // Soft dependencies on the server: item conditions name VersatiaRpg-Items' items, region conditions read
    // VersatiaRegions, and Citizens' NPCs complete objectives
    compileOnly(project(":items"))
    compileOnly("dev.versatia:VersatiaRegions:${libs.versions.versatia.get()}")
    compileOnly(libs.citizens) { isTransitive = false }
    // VersatiaNpcs is a soft dependency on the server: the dialogue action and condition quest
    compileOnly("dev.versatia:VersatiaNpcs:${libs.versions.versatia.get()}")
    // /quests, written with the CommandAPI Kotlin DSL, which the JAR carries; CommandAPI is a soft dependency
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    testImplementation(libs.versatia.database)
    // SnakeYAML, which reads the quest files, comes with the Paper API, left to the test runtime classpath
    testImplementation(libs.paper.api)
    testRuntimeOnly(libs.junit.platform.launcher)
}
