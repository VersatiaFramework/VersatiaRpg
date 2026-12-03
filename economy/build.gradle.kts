plugins {
    id("versatia-rpg-plugin")
}

// The starter brings VersatiaAPI (with the Paper API and Kotlin) and the Database module's API, for compilation
// only: on the server these classes come from VersatiaCore and the module's plugin (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.starter)
    compileOnly(libs.versatia.database)
    ksp(libs.versatia.ksp)
    // VersatiaRpg-Characters is a required dependency on the server: every wallet belongs to a character
    compileOnly(project(":characters"))
    // The CommandAPI plugin is a soft dependency on the server; only its Kotlin DSL ships in the plugin JAR
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    testImplementation(libs.versatia.database)
    testImplementation(project(":characters"))
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.junit.platform.launcher)
}
