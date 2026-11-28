plugins {
    id("versatia-rpg-plugin")
}

// VersatiaAPI brings the Paper API and Kotlin, for compilation only: on the server these classes come from
// VersatiaCore (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.api)
    ksp(libs.versatia.ksp)

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.junit.platform.launcher)
}
