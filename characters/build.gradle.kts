plugins {
    id("versatia-rpg-plugin")
}

// The starter brings VersatiaAPI (with the Paper API and Kotlin) and the Database module's API, for compilation
// only: on the server these classes come from VersatiaCore and the module's plugin (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.starter)
    ksp(libs.versatia.ksp)
    // The CommandAPI plugin is a soft dependency on the server; only its Kotlin DSL ships in the plugin JAR
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)
    // VersatiaRpg-Combat is a soft dependency on the server: in combat mode no character can be changed
    compileOnly(project(":combat"))
    // VersatiaNpcs is a soft dependency on the server: it offers the looks of skins.yml as NPC skins, and its dialogues
    // remember per character
    compileOnly("dev.versatia:VersatiaNpcs:${libs.versions.versatia.get()}")

    testImplementation(kotlin("test"))
    // The starter's exports reach compilation only; the tests run the API classes themselves
    testImplementation(libs.versatia.api)
    testImplementation(libs.versatia.database)
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.junit.platform.launcher)
    // The migrations run against a real SQLite file in the tests
    testRuntimeOnly(libs.sqlite.jdbc)
}
