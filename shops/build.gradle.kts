plugins {
    id("versatia-rpg-plugin")
}

// The starter brings VersatiaAPI (with the Paper API and Kotlin) and the Database module's API, for compilation
// only: on the server these classes come from VersatiaCore and the module's plugin (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.starter)
    ksp(libs.versatia.ksp)
    // VersatiaEconomy is a required dependency on the server: the wallets shops pay into and take from
    compileOnly(files(rootProject.file("../VersatiaEconomy/build/libs/VersatiaEconomy.jar")))
    // MaRPG-Quests is a soft dependency on the server: its dialogues open shops with the open-shop hook;
    // Citizens comes along for the NPC type the hook event carries
    compileOnly(files(rootProject.file("../MaRPG-Quests/build/libs/MaRPG-Quests.jar")))
    compileOnly(libs.citizens) { isTransitive = false }
    // /shop, written with the CommandAPI Kotlin DSL, which the JAR carries; CommandAPI is a soft dependency
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.junit.platform.launcher)
}
