import java.util.zip.ZipFile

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

dependencies {
    implementation(libs.bundles.contract)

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

tasks.register("verifyContractJars") {
    val published = providers.gradleProperty("usePublishedContract")
    onlyIf("checking a distribution built with published contracts") { published.orNull == "true" }
    val contractJars = libs.bundles.contract.get().map {
        "${it.name}-jvm-${it.version}.jar"
    }
    val archive = tasks.distZip.flatMap { it.archiveFile }
    inputs.file(archive)
    inputs.property("contractJars", contractJars)
    doLast {
        val zip = archive.get().asFile
        ZipFile(zip).use { distribution ->
            for (jar in contractJars) {
                val entry = distribution.getEntry("${zip.nameWithoutExtension}/lib/$jar")
                check(entry != null && entry.size > 0) { "Missing or empty Contract JAR: $jar" }
            }
        }
    }
}
