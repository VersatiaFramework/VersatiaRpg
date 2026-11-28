plugins {
    id("versatia-rpg-plugin")
}

// VersatiaAPI brings the Paper API and Kotlin, for compilation only: on the server these classes come from
// VersatiaCore (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.api)
    ksp(libs.versatia.ksp)
    // The CommandAPI plugin is a soft dependency on the server; only its Kotlin DSL ships in the plugin JAR
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.junit.platform.launcher)
}
