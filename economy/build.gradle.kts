plugins {
    id("versatia-rpg-plugin")
}

// The starter brings VersatiaAPI (with the Paper API and Kotlin) and the Database module's API, for compilation
// only: on the server these classes come from VersatiaCore and the module's plugin (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.starter)
    ksp(libs.versatia.ksp)
    // VersatiaRpg-Characters is a soft dependency on the server: with it, every character has a wallet of its own
    compileOnly(project(":characters"))
    // VersatiaNpcs is a soft dependency on the server: money in its dialogues
    compileOnly("dev.versatia:VersatiaNpcs:${libs.versions.versatia.get()}")
    // /money and /economy, written with the CommandAPI Kotlin DSL, which the JAR carries; CommandAPI is a soft dependency
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    testImplementation(libs.versatia.database)
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.junit.platform.launcher)
}
