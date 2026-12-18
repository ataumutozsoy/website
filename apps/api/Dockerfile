# syntax=docker/dockerfile:1
# Build stage: Gradle wrapper + Java 25. Dependency layers first, sources last (layer cache).
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle ./gradle
RUN ./gradlew --no-daemon -q dependencies > /dev/null
COPY src ./src
RUN ./gradlew --no-daemon -q bootJar -x test

# Runtime stage: JRE only, non-root.
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --no-create-home app
WORKDIR /app
COPY --from=build /src/build/libs/*.jar /app/api.jar
USER app
# 8080: application · 8081: management (health) — neither is published by the stack (AC-11).
EXPOSE 8080 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/api.jar"]
