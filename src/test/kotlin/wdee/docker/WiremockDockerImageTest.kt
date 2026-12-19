package wdee.docker

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import java.io.File

class WiremockDockerImageTest :
    StringSpec({
        "Dockerfile should build on the same WireMock image the CLI runs" {
            File("Dockerfile").readLines() shouldContain "FROM $WIREMOCK_DOCKER_IMAGE"
        }

        "WireMock library version in the version catalog should match the tag of the image the CLI runs" {
            val catalogVersion =
                File("gradle/libs.versions.toml")
                    .readLines()
                    .firstNotNullOfOrNull { Regex("""^wiremock\s*=\s*"([^"]+)"""").find(it)?.groupValues?.get(1) }

            catalogVersion shouldBe WIREMOCK_DOCKER_IMAGE.substringAfter(':')
        }
    })
