plugins {
    id("versatia-rpg-plugin")
}

// VersatiaAPI brings the Paper API and Kotlin, for compilation only: on the server these classes come from
// VersatiaCore (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.api)
    // VersatiaModule-ItemViews is a soft dependency on the server: the lore rendered for each player
    compileOnly(libs.versatia.itemviews)
    ksp(libs.versatia.ksp)
    // The CommandAPI plugin is a soft dependency on the server; only its Kotlin DSL ships in the plugin JAR
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)
    // VersatiaRpg-Stats and VersatiaRpg-Characters are soft dependencies on the server: the stats items give and
    // require, and the classes they require
    compileOnly(project(":stats"))
    compileOnly(project(":characters"))
    // VersatiaNpcs and VersatiaTrade are soft dependencies on the server: items in dialogues, and items kept out of trades
    compileOnly("dev.versatia:VersatiaTrade:${libs.versions.versatia.get()}")
    compileOnly("dev.versatia:VersatiaNpcs:${libs.versions.versatia.get()}")

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    testImplementation(libs.versatia.itemviews)
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.junit.platform.launcher)
}
