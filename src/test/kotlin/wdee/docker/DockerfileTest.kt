package wdee.docker

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContain
import java.io.File

class DockerfileTest :
    StringSpec({
        "Dockerfile should build on the same WireMock image the CLI runs" {
            File("Dockerfile").readLines() shouldContain "FROM $WIREMOCK_DOCKER_IMAGE"
        }
    })
