import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    java
    jacoco
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spotless)
}

group = "com.ataumutozsoy"
version = "0.1.0"

java {
    // Never the system JDK (docs/conventions.md, Known traps): the toolchain pins Java 25.
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
}

repositories { mavenCentral() }

dependencies {
    implementation(platform(SpringBootPlugin.BOM_COORDINATES))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    // Admin sign-in (spec 0007): Spring Security, sessions stored in PostgreSQL, Bean Validation,
    // and Bouncy Castle for Argon2id (licence approved by the owner, 2026-12-21).
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-session-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation(libs.bcprov)
    runtimeOnly("org.postgresql:postgresql")

    testImplementation(platform(SpringBootPlugin.BOM_COORDINATES))
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation(libs.archunit.junit5)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

springBoot {
    buildInfo() // the API version shown on the home page comes from here (spec 0001, Req. 1)
}

// Two speeds, split by a selector (docs/testing.md rule 4): *Test → test (fast), *IT → integrationTest (full).
tasks.test {
    useJUnitPlatform()
    filter { includeTestsMatching("*Test") }
}

val integrationTest by tasks.registering(Test::class) {
    description = "Integration tests (*IT) against a real PostgreSQL (Testcontainers)."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform()
    filter { includeTestsMatching("*IT") }
    shouldRunAfter(tasks.test)
    // AuthIT prints the AC-4 timing medians on stderr for Build evidence (spec 0007, R-03).
    testLogging { quiet { events("failed", "standard_error") } }
}

tasks.withType<Test>().configureEach {
    maxParallelForks = 1
    systemProperty("user.timezone", "UTC")
    systemProperty("user.language", "en")
    systemProperty("user.country", "US")
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        // scripts/check runs Gradle with -q: show failed tests at that level too, or CI names none.
        quiet {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}

tasks.jacocoTestReport {
    executionData(fileTree(layout.buildDirectory).include("jacoco/*.exec"))
    dependsOn(tasks.test, integrationTest)
}

// Coverage: ≥ 80 % lines on ..domain.. and ..application.. (docs/testing.md).
tasks.jacocoTestCoverageVerification {
    executionData(fileTree(layout.buildDirectory).include("jacoco/*.exec"))
    dependsOn(tasks.test, integrationTest)
    violationRules {
        rule {
            element = "CLASS"
            includes = listOf("com.ataumutozsoy.website.*.domain.*", "com.ataumutozsoy.website.*.application.*")
            limit {
                counter = "LINE"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

spotless {
    java {
        googleJavaFormat(libs.versions.google.java.format.get())
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}
