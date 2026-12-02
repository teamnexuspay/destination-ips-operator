# syntax=docker/dockerfile:1
# Container image for the destination-ips-operator service. Build from the repository root:
#   docker build -t destination-ips-operator .
# Tests are not run here (they need Docker for Testcontainers); run ./gradlew build in CI first.

# ---- build: Gradle + JDK 25, produces service/build/libs/application.jar ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle/ gradle/
# Downloads the Gradle distribution once; cached until the wrapper or catalog changes.
RUN ./gradlew --no-daemon --version
COPY contracts/ contracts/
COPY service/ service/
RUN --mount=type=cache,target=/root/.gradle/caches \
    ./gradlew --no-daemon :service:bootJar -x test
# Split the jar into layers (dependencies change less often than the application).
RUN java -Djarmode=tools -jar service/build/libs/application.jar extract --layers --destination /extracted

# ---- runtime: JRE 25 only, non-root ----
FROM eclipse-temurin:25-jre
WORKDIR /application
RUN groupadd --system app && useradd --system --gid app --no-create-home app
COPY --from=build /extracted/dependencies/ ./
COPY --from=build /extracted/spring-boot-loader/ ./
COPY --from=build /extracted/snapshot-dependencies/ ./
COPY --from=build /extracted/application/ ./
USER app
# Use most of the container's memory for the heap.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "application.jar"]
