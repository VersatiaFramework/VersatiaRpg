import java.util.Properties
import java.util.concurrent.Callable
import org.gradle.kotlin.dsl.support.serviceOf
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.yaml.snakeyaml.Yaml

// Applied by every plugin of the engine: Kotlin and KSP for Java 25, plugin.yml versioned and checked, a plugin JAR
// carrying the CommandAPI Kotlin DSL, the published artifact and the copy to a test server. See README.md (Building).
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("com.google.devtools.ksp")
    `maven-publish`
}

group = "dev.versatia"
version = "0.0.1"

// The directory names the plugin: characters is VersatiaRpg-Characters, in plugin.yml, the artifact and the JAR
val pluginName = "VersatiaRpg-" + project.name.replaceFirstChar(Char::uppercaseChar)

base {
    archivesName = pluginName
}

// Paper 26.3 requires Java 25
java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
    withSourcesJar()
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
    }
}

tasks.test {
    useJUnitPlatform()
}

// Expands ${version} in plugin.yml
tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}

// Paper skips a plugin whose plugin.yml does not parse; fail the build instead
val checkPluginYml = tasks.register("checkPluginYml") {
    group = "verification"
    description = "Checks that plugin.yml parses, carries the plugin's name and its main class, depends on VersatiaCore, and that there is no paper-plugin.yml."
    val pluginYml = layout.buildDirectory.file("resources/main/plugin.yml")
    val paperPluginYml = layout.projectDirectory.file("src/main/resources/paper-plugin.yml")
    val expectedName = pluginName
    dependsOn(tasks.processResources)
    inputs.files(pluginYml, paperPluginYml)
    doLast {
        val paperFile = paperPluginYml.asFile
        if (paperFile.exists())
            throw GradleException("Versatia plugins use plugin.yml; remove paper-plugin.yml ($paperFile). Paper prefers it to plugin.yml and loads the JAR as a Paper plugin, whose isolated class loader does not share VersatiaCore's Kotlin and VersatiaAPI classes the way depend: does. See https://versatia.dev/docs/getting-started/installation#pluginyml")
        val file = pluginYml.get().asFile
        if (!file.exists()) throw GradleException("$file is missing; add src/main/resources/plugin.yml")
        val root = file.reader().use { Yaml().load<Any?>(it) } as? Map<*, *>
            ?: throw GradleException("$file is not a YAML mapping")
        val missing = listOf("name", "version", "main").filter { root[it] == null }
        if (missing.isNotEmpty()) throw GradleException("$file lacks $missing")
        if (root["name"] != expectedName) throw GradleException("$file names the plugin ${root["name"]}; the directory makes it $expectedName")
        if ("VersatiaCore" !in (root["depend"] as? List<*>).orEmpty())
            throw GradleException("$file must list VersatiaCore under depend:")
    }
}

tasks.check {
    dependsOn(checkPluginYml)
}

// The JAR a server installs: this plugin's classes and the CommandAPI Kotlin DSL, which the CommandAPI plugin
// does not ship. The plain JAR, with this plugin's classes only, is the published artifact.
val archives = serviceOf<ArchiveOperations>()
val commandDsl = configurations.runtimeClasspath.map { classpath ->
    classpath.filter { it.name.startsWith("commandapi-kotlin-") }.map { archives.zipTree(it).matching { exclude("META-INF/**") } }
}

val pluginJar = tasks.register<Jar>("pluginJar") {
    group = "build"
    description = "Builds the JAR to install on a server: this plugin's classes and the CommandAPI Kotlin DSL."
    archiveClassifier = "plugin"
    // The plugin's own classes go in unless the module sets pluginJarFromShadowOnly: then the shadow JAR supplies them.
    // Unrelocated own classes would win EXCLUDE over the relocated ones and refer to xyz.xenondevs.invui (NoClassDefFoundError).
    from(Callable<Any> {
        if (project.findProperty("pluginJarFromShadowOnly") == true) project.files() else sourceSets.main.get().output
    })
    from(commandDsl)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.assemble {
    dependsOn(pluginJar)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = pluginName
            from(components["java"])
        }
    }
}

// Machine-specific settings, one file for the whole repository; see local.properties.example
val localProperties = providers
    .fileContents(layout.settingsDirectory.file("local.properties"))
    .asText
    .map { text -> Properties().apply { load(text.reader()) } }

val pluginsDir: Provider<String> = providers.gradleProperty("pluginsDir")
    .orElse(localProperties.map { it.getProperty("pluginsDir") })

val deployPlugin = tasks.register<Copy>("deployPlugin") {
    group = "versatia"
    description = "Copies the plugin JAR to the server plugins/ directory (pluginsDir from local.properties)."
    // Local copies: the lambdas must not capture script fields (configuration cache)
    val targetDir = pluginsDir
    val jarName = "$pluginName.jar"
    onlyIf("pluginsDir is not set - see local.properties.example") { targetDir.isPresent }
    doNotTrackState("copies into the server's plugins/ directory, whose files a running server keeps open")
    from(pluginJar)
    // Without the version, a newer build replaces the deployed JAR instead of sitting next to it
    rename { jarName }
    into(targetDir.orElse(layout.buildDirectory.dir("deploy").map { it.asFile.path }))
}

tasks.build {
    finalizedBy(deployPlugin)
}
