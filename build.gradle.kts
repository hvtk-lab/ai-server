plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    application
}

group = "io.github.hvtklab.heroai.server"
version = providers.gradleProperty("version").orNull
    ?.takeIf { it != "unspecified" }
    ?: "0.1.0-SNAPSHOT"

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("io.github.hvtklab.heroai.server.HeroAiApplicationKt")
    applicationDefaultJvmArgs = listOf("-Xmx128m")
}

val contractVersion: String by project

dependencies {
    implementation("io.github.hvtklab.heroai.contract:common:$contractVersion")
    implementation("io.github.hvtklab.heroai.contract:bridge:$contractVersion")
    implementation("io.github.hvtklab.heroai.contract:dashboard:$contractVersion")

    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    implementation(libs.room3.runtime)
    ksp(libs.room3.compiler)
    implementation(libs.sqlite.bundled)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.slf4j.simple)

    testImplementation(kotlin("test-junit5"))
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.test {
    useJUnitPlatform()
}
