import org.gradle.kotlin.dsl.invoke
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.plugin.serialization)
    alias(libs.plugins.shadow.jar)
    alias(libs.plugins.gradle.ktlint)
    alias(libs.plugins.kover)
    alias(libs.plugins.kotest.gradle.plugin)
}

group = "alfonsoristorato"

repositories {
    mavenCentral()
}

dependencies {
    // Core dependencies
    implementation(libs.kotlin.stdlib)

    // YAML parsing
    implementation(libs.kaml)

    // Testing
    testImplementation(libs.bundles.kotest)
    testImplementation(libs.mockk)
    testImplementation(libs.testcontainers)
}

tasks.build {
    dependsOn(tasks.ktlintFormat, tasks.koverVerify, tasks.shadowJar)
}

tasks.jar {
    enabled = false
}

tasks.register("buildDockerImageForE2ETests", Exec::class) {
    dependsOn(tasks.shadowJar)
    commandLine("docker", "build", "-t", "docker-image-e2e", ".")
}

tasks.test {
    useJUnitPlatform()
}

kotest {
    alwaysRerunTests.set(true)
}

kotlin {
    compilerOptions {
        extraWarnings.set(true)
        allWarningsAsErrors.set(true)
    }
}

tasks.compileTestKotlin {
    // TODO Kotlin 2.5.0 flags vars assigned inside Kotest spec lambdas as never reassigned (KT-90674),
    // remove once fixed
    compilerOptions.freeCompilerArgs.addAll(
        "-Xwarning-level=CAN_BE_VAL:disabled",
        "-Xwarning-level=CAN_BE_VAL_LATEINIT:disabled",
    )
}

java.sourceCompatibility = JavaVersion.VERSION_17
java.targetCompatibility = JavaVersion.VERSION_17
kotlin.compilerOptions.jvmTarget = JvmTarget.JVM_17

tasks.shadowJar {
    enableAutoRelocation = true
    archiveBaseName = "wiremock-docker-easy-extensions"
    archiveClassifier = ""
    archiveVersion = ""
    manifest {
        attributes["Main-Class"] = "wdee.WireMockDockerEasyExtensions"
    }
    mergeServiceFiles()
}

tasks.processResources {
    from(layout.projectDirectory) {
        include("gradlew", "gradlew.bat")
        into("")
    }
    from(layout.projectDirectory.dir("gradle")) {
        into("/gradle")
    }
}

tasks.processTestResources {
    from(layout.projectDirectory.dir("examples")) {
        include(
            "__files/**",
            "extensions/**",
            "mappings/**",
            "wdee-config.yaml",
        )
        into("/e2e-resources")
    }
}

kover {
    reports {
        verify {
            rule {
                minBound(90)
            }
        }
    }
}
