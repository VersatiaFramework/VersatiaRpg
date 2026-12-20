import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.jvm.tasks.Jar

plugins {
    id("versatia-rpg-plugin")
    alias(libs.plugins.shadow)
}

// The starter brings VersatiaAPI (with the Paper API and Kotlin) and the Database module's API, for compilation
// only: on the server these classes come from VersatiaCore and the module's plugin (see plugin.yml)
dependencies {
    compileOnly(libs.versatia.starter)
    ksp(libs.versatia.ksp)
    implementation(libs.invui)
    // VersatiaEconomy is a required dependency on the server: the wallets shops pay into and take from
    compileOnly(files(rootProject.file("../VersatiaEconomy/build/libs/VersatiaEconomy.jar")))
    // VersatiaRpg-Characters is a required dependency on the server: purchases are kept per character
    compileOnly(project(":characters"))
    // MaRPG-Quests is a soft dependency on the server: its dialogues open shops with the open-shop hook;
    // Citizens comes along for the NPC type the hook event carries
    compileOnly(files(rootProject.file("../MaRPG-Quests/build/libs/MaRPG-Quests.jar")))
    compileOnly(libs.citizens) { isTransitive = false }
    // VersatiaRpg-Items is a soft dependency on the server: entries may sell its items, made and matched by their type
    // and parameters; without it, shops with such entries do not open
    compileOnly(project(":items"))
    // /shop, written with the CommandAPI Kotlin DSL, which the JAR carries; CommandAPI is a soft dependency
    compileOnly(libs.commandapi.paper.core)
    implementation(libs.commandapi.kotlin.paper)

    testImplementation(kotlin("test"))
    testImplementation(libs.versatia.api)
    // MockBukkit leaves the Paper API to the test runtime classpath
    testImplementation(libs.paper.api)
    testImplementation(libs.mockbukkit)
    // The migrations run against a real SQLite file in the tests
    testRuntimeOnly(libs.sqlite.jdbc)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// The plugin JAR: this plugin's classes plus InvUI, relocated so that every plugin keeps its own copy.
// InvUI is compiled against Mojang-mapped server internals, so Paper must not remap the JAR.
tasks.named<ShadowJar>("shadowJar") {
    archiveClassifier = ""
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
    dependencies {
        include(dependency("xyz.xenondevs.invui:invui"))
        include(dependency("dev.jorel:commandapi-kotlin-.*"))
    }
    relocate("xyz.xenondevs.invui", "dev.versatia.rpg.shops.libs.invui")
    manifest {
        attributes("paperweight-mappings-namespace" to "mojang")
    }
}

// The plain JAR holds this plugin's classes only, like the published artifact; the shadow JAR is the installable one.
tasks.named<Jar>("jar") {
    archiveClassifier = "plain"
}

// The installable JAR carries InvUI: the shadow output joins pluginJar (own classes and the CommandAPI DSL
// deduplicated), with the Mojang-mappings marker InvUI needs, so Paper does not remap its server references.
// Own classes come only from the shadow JAR: unrelocated copies of them would win EXCLUDE over the relocated InvUI
// and refer to xyz.xenondevs.invui, which the server does not have.
extra["pluginJarFromShadowOnly"] = true

tasks.named<Jar>("pluginJar") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes("paperweight-mappings-namespace" to "mojang")
    }
    from(project.zipTree(tasks.named<ShadowJar>("shadowJar").flatMap { it.archiveFile }.map { it.asFile }))
}
