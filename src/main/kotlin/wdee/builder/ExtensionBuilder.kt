package wdee.builder

import wdee.config.ContextHolder
import wdee.utils.Utils.OsUtils
import wdee.utils.Utils.PrintUtils
import wdee.utils.Utils.ResourceUtils
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.createDirectories

class ExtensionBuilder(
    private val gradleProjectGenerator: GradleProjectGenerator = GradleProjectGenerator(),
    private val processBuilder: ProcessBuilder = ProcessBuilder(),
) {
    /**
     * Builds JAR containing the extension classes, their Service Loader and dependencies according to the provided configuration.
     *
     * @return true if the build was successful, false otherwise
     */
    fun build(): Boolean =
        ContextHolder.projectRoot.resolve(".extensions-builder").let { tempBuildDir ->
            runCatching {
                tempBuildDir.deleteRecursively()
                tempBuildDir.mkdirs()

                gradleProjectGenerator.generate(tempBuildDir)

                copySourceFilesAndGenerateServiceDiscoveryFiles(
                    tempBuildDir.toPath(),
                )
                if (!runGradleBuild(tempBuildDir)) {
                    return@runCatching false
                }
                moveFinalJar(tempBuildDir.toPath())
                PrintUtils.printlnWithIcon(
                    icon = PrintUtils.Icon.GREEN_CHECK,
                    message = "Success! Extension JAR created at: ${ContextHolder.OutputConfig.DIR}/${ContextHolder.OutputConfig.JAR_NAME}",
                )
                true
            }.onFailure {
                PrintUtils.printlnWithIcon(
                    icon = PrintUtils.Icon.ERROR,
                    message = "Error building extensions: ${it.message}",
                )
            }.also {
                tempBuildDir.deleteRecursively()
            }.getOrDefault(false)
        }

    /**
     * Copies source files and generates the Service Loader file for WireMock extensions.
     *
     * @param buildDir The directory where the build will be performed.
     */
    private fun copySourceFilesAndGenerateServiceDiscoveryFiles(buildDir: Path) {
        ContextHolder.SourceFilesConfig.helperSourceFiles.forEach { copySourceFile(it, buildDir) }
        val fileNames = ContextHolder.SourceFilesConfig.sourceFiles.mapNotNull { copySourceFile(it, buildDir) }

        takeIf { fileNames.isNotEmpty() }
            ?.let {
                val servicesDir = buildDir.resolve(ContextHolder.WireMockConfig.META_INF_DIR)
                servicesDir.createDirectories()
                val serviceLoaderFile = servicesDir.resolve(ContextHolder.WireMockConfig.WIREMOCK_SERVICE_LOADER_FILE)
                val serviceLoaderContent = fileNames.joinToString("\n")
                Files.write(serviceLoaderFile, serviceLoaderContent.toByteArray())
                PrintUtils.printlnWithIcon(
                    icon = PrintUtils.Icon.GREEN_CHECK,
                    message = "Created Service Loader for WireMock to discover extensions",
                )
            }
            ?: PrintUtils.printlnWithIcon(
                icon = PrintUtils.Icon.WARNING,
                message = "No extension classes provided, skipping service discovery file generation",
            )
    }

    /**
     * Copies a source file, given as a fully qualified name plus extension (e.g. `com.example.MyClass.kt`, or
     * `MyClass.kt` for the default package), into the build directory under its package path.
     *
     * @return the fully qualified class name if the file was found and copied, null otherwise
     */
    private fun copySourceFile(
        file: String,
        buildDir: Path,
    ): String? {
        val fqn = file.substringBeforeLast('.')
        val packageAsPath = fqn.substringBeforeLast('.', missingDelimiterValue = "").replace('.', '/')
        val fileName = "${fqn.substringAfterLast('.')}.${file.substringAfterLast('.')}"

        val sourcePath = Path.of(ContextHolder.SourceFilesConfig.sourceFilesLocation, fileName)
        val originalFile = ContextHolder.projectRoot.toPath().resolve(sourcePath)

        if (!Files.exists(originalFile)) {
            PrintUtils.printlnWithIcon(
                icon = PrintUtils.Icon.WARNING,
                message = "Source file not found and will be skipped: $sourcePath",
            )
            return null
        }
        val destination =
            buildDir
                .resolve(ResourceUtils.resolveSourceSetPath(originalFile.toFile()))
                .resolve(packageAsPath)
                .resolve(fileName)
        destination.parent.createDirectories()
        Files.copy(originalFile, destination, StandardCopyOption.REPLACE_EXISTING)
        PrintUtils.printlnWithIcon(
            icon = PrintUtils.Icon.GREEN_CHECK,
            message = "Copied source file: $sourcePath",
        )
        return fqn
    }

    /**
     * Runs the Gradle build to compile the extensions and create the JAR file.
     *
     * @param buildDir The directory where the Gradle build will be executed.
     * @return true if the build was successful, false otherwise
     */
    private fun runGradleBuild(buildDir: File): Boolean {
        PrintUtils.printlnWithIcon(
            icon = PrintUtils.Icon.COG,
            message = "Compiling extensions and building JAR...",
        )

        copyGradleWrapper(buildDir)
        val gradleCommand = "gradlew.bat".takeIf { OsUtils.isOsWindows() } ?: "./gradlew"

        return processBuilder
            .command(
                listOf(
                    gradleCommand,
                    "shadowJar",
                    "--no-daemon",
                    "-q",
                ),
            ).directory(buildDir)
            .inheritIO()
            .start()
            .waitFor() == 0
    }

    /**
     * Moves the final JAR file to the specified output directory.
     *
     * @param buildDir The directory where the JAR was built.
     */
    private fun moveFinalJar(buildDir: Path) {
        val sourceJar = buildDir.resolve(ContextHolder.OutputConfig.TEMP_JAR_DIR)
        val targetDir = ContextHolder.projectRoot.toPath().resolve(ContextHolder.OutputConfig.DIR)
        targetDir.createDirectories()
        val targetJar = targetDir.resolve(ContextHolder.OutputConfig.JAR_NAME)
        Files.move(sourceJar, targetJar, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun copyGradleWrapper(buildDir: File) {
        ContextHolder.GradleConfig.WRAPPER_FILES.forEach { path ->
            val targetFile = buildDir.resolve(path)
            ResourceUtils.copyResourceToFile("/$path", targetFile)
            if (path == "gradlew" && !OsUtils.isOsWindows()) {
                targetFile.setExecutable(true)
            }
        }
    }
}
