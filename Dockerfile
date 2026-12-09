FROM --platform=$BUILDPLATFORM eclipse-temurin:21.0.13.1_2-jdk-jammy AS wiremock-docker-easy-extensions_builder
WORKDIR /builder

# Build files first: the Gradle distribution and dependencies stay in a cached layer until these change
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
RUN ./gradlew dependencies --no-daemon -q > /dev/null

COPY . .
RUN ./gradlew shadowJar --no-daemon

FROM wiremock/wiremock:3.13.2
# The base image only ships a JRE: a JDK matching its Java version is needed to compile the extensions
COPY --from=eclipse-temurin:17-jdk /opt/java/openjdk /opt/jdk
COPY --from=wiremock-docker-easy-extensions_builder /builder/build/libs/wiremock-docker-easy-extensions.jar .
COPY --from=wiremock-docker-easy-extensions_builder /builder/entrypoint.sh /entrypoint.sh
COPY --from=wiremock-docker-easy-extensions_builder /root/.gradle /root/.gradle

ENTRYPOINT ["/entrypoint.sh"]
