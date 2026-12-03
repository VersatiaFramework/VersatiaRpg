plugins {
    id("versatia-rpg-plugin")
}

// The starter brings VersatiaAPI (with the Paper API and Kotlin) and the Database module's API, for compilation
// only: on the server these classes come from VersatiaCore and the module's plugin (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.starter)
    ksp(libs.versatia.ksp)
    // VersatiaRpg-Combat and VersatiaRpg-Characters are soft dependencies on the server: combat mode starts skill mode
    // and an offensive skill counts as a hit; the skills belong to the character played
    compileOnly(project(":combat"))
    compileOnly(project(":characters"))
    // VersatiaRegions is a soft dependency on the server: a region may forbid skills (regions.yml key skills)
    compileOnly("dev.versatia:VersatiaRegions:${libs.versions.versatia.get()}")

    testImplementation(kotlin("test"))
    // The starter's exports reach compilation only; the tests run the API classes themselves
    testImplementation(libs.versatia.api)
    testImplementation(libs.versatia.database)
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    testRuntimeOnly(libs.junit.platform.launcher)
}
