package wdee.builder

import io.kotest.core.spec.style.StringSpec
import io.kotest.data.row
import io.kotest.datatest.withData
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import utils.TestUtils
import java.io.File

class ExtensionBuilderTest :
    StringSpec({

        val tempDir = tempdir()
        val gradleProjectGenerator = GradleProjectGenerator()
        val processBuilder = mockk<ProcessBuilder>(relaxed = true)
        val extensionBuilder =
            ExtensionBuilder(gradleProjectGenerator = gradleProjectGenerator, processBuilder = processBuilder)

        beforeAny {
            TestUtils.mockContextHolder(
                projectRoot = tempDir,
                sourceFilesLocation = "",
                sourceFiles = listOf("com.example.MyExtension.kt"),
            )
        }

        afterAny {
            clearAllMocks()
        }

        fun generateRequiredFiles(
            libsVersionFilePresent: Boolean,
            sourceFilePresent: Boolean,
            gradleWrapperPresent: Boolean,
        ) {
            if (libsVersionFilePresent) {
                val gradleDir = File(tempDir, "gradle")
                gradleDir.mkdirs()
                File(gradleDir, "libs.versions.toml").writeText("s")
            }
            if (sourceFilePresent) {
                val sourceFile = File(tempDir, "MyExtension.kt")
                sourceFile.writeText("")
            }
            if (gradleWrapperPresent) {
                val gradleWrapper = File(tempDir, "gradlew")
                gradleWrapper.writeText("")
                gradleWrapper.setExecutable(true)
                val gradleWrapperBat = File(tempDir, "gradlew.bat")
                gradleWrapperBat.writeText("")
            }
        }

        fun simulateFinalJarCreation(tempDir: File) {
            val libsDir = File(tempDir, ".extensions-builder/build/libs")
            libsDir.mkdirs()
            File(libsDir, "extensions-bundled.jar").createNewFile()
        }

        "build should succeed when gradle build is successful" {
            generateRequiredFiles(libsVersionFilePresent = true, sourceFilePresent = true, gradleWrapperPresent = true)
            val mockProcess = mockk<Process>(relaxed = true)
            every { processBuilder.command(any<List<String>>()) } returns processBuilder
            every { processBuilder.directory(any()) } returns processBuilder
            every { processBuilder.inheritIO() } returns processBuilder
            every { processBuilder.start() } answers {
                simulateFinalJarCreation(tempDir)
                mockProcess
            }
            every { mockProcess.waitFor() } returns 0
            val result = extensionBuilder.build()

            result shouldBe true
        }

        "build should copy helper and default package files, registering only extensions in the Service Loader" {
            TestUtils.mockContextHolder(
                projectRoot = tempDir,
                sourceFilesLocation = "",
                sourceFiles = listOf("com.example.MyExtension.kt", "DefaultPackageExtension.java"),
                helperSourceFiles = listOf("com.example.helpers.MyHelper.kt"),
            )
            generateRequiredFiles(libsVersionFilePresent = true, sourceFilePresent = true, gradleWrapperPresent = true)
            File(tempDir, "DefaultPackageExtension.java").writeText("")
            File(tempDir, "MyHelper.kt").writeText("")

            val buildDir = File(tempDir, ".extensions-builder")
            var serviceLoaderContent = ""
            var copiedFiles = emptyList<String>()
            val mockProcess = mockk<Process>(relaxed = true)
            every { processBuilder.command(any<List<String>>()) } returns processBuilder
            every { processBuilder.directory(any()) } returns processBuilder
            every { processBuilder.inheritIO() } returns processBuilder
            every { processBuilder.start() } answers {
                serviceLoaderContent =
                    buildDir
                        .resolve("src/main/resources/META-INF/services/com.github.tomakehurst.wiremock.extension.Extension")
                        .readText()
                copiedFiles =
                    buildDir
                        .resolve("src/main")
                        .walk()
                        .filter { it.extension in listOf("kt", "java") }
                        .map { it.relativeTo(buildDir).invariantSeparatorsPath }
                        .toList()
                simulateFinalJarCreation(tempDir)
                mockProcess
            }
            every { mockProcess.waitFor() } returns 0

            extensionBuilder.build() shouldBe true

            serviceLoaderContent shouldBe "com.example.MyExtension\nDefaultPackageExtension"
            copiedFiles shouldContainExactlyInAnyOrder
                listOf(
                    "src/main/kotlin/com/example/MyExtension.kt",
                    "src/main/kotlin/com/example/helpers/MyHelper.kt",
                    "src/main/java/DefaultPackageExtension.java",
                )
        }

        "build should fail when gradle build process fails" {
            generateRequiredFiles(libsVersionFilePresent = true, sourceFilePresent = true, gradleWrapperPresent = true)
            val mockProcess = mockk<Process>(relaxed = true)
            every { processBuilder.command(any<List<String>>()) } returns processBuilder
            every { processBuilder.directory(any()) } returns processBuilder
            every { processBuilder.inheritIO() } returns processBuilder
            every { processBuilder.start() } answers {
                simulateFinalJarCreation(tempDir)
                mockProcess
            }
            every { mockProcess.waitFor() } returns 1
            val result = extensionBuilder.build()
            result shouldBe false
        }

        "build should fail when final jar does not get created even if gradle build process succeeds" {
            generateRequiredFiles(libsVersionFilePresent = true, sourceFilePresent = true, gradleWrapperPresent = true)
            val mockProcess = mockk<Process>(relaxed = true)
            every { processBuilder.command(any<List<String>>()) } returns processBuilder
            every { processBuilder.directory(any()) } returns processBuilder
            every { processBuilder.inheritIO() } returns processBuilder
            every { processBuilder.start() } returns mockProcess
            every { mockProcess.waitFor() } returns 0
            val result = extensionBuilder.build()
            result shouldBe false
        }

        withData(
            nameFn = { "build should fail when ${it.b} is missing" },
            row({
                generateRequiredFiles(
                    libsVersionFilePresent = false,
                    sourceFilePresent = true,
                    gradleWrapperPresent = true,
                )
            }, "libs.versions.toml"),
            row({
                generateRequiredFiles(
                    libsVersionFilePresent = true,
                    sourceFilePresent = false,
                    gradleWrapperPresent = true,
                )
            }, "source file"),
            row({
                generateRequiredFiles(
                    libsVersionFilePresent = true,
                    sourceFilePresent = true,
                    gradleWrapperPresent = false,
                )
            }, "gradle wrapper"),
        ) { (generateRequiredFilesPreConfigured, _) ->
            generateRequiredFilesPreConfigured()
            val result = extensionBuilder.build()
            result shouldBe false
        }
    })
