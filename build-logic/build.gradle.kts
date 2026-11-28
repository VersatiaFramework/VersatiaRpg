plugins {
    `kotlin-dsl`
}

// The Gradle plugins the convention plugin applies, and SnakeYAML for its plugin.yml check
dependencies {
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    implementation("com.google.devtools.ksp:symbol-processing-gradle-plugin:${libs.versions.ksp.get()}")
    implementation(libs.snakeyaml)
}
