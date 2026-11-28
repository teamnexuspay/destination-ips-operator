plugins {
    // Downloads JDK 25 when it is not installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "destination-ips-operator"

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

// contracts: the nexuspay-contracts library (Nexus XSDs + Java); service: the Spring Boot app.
include("contracts", "service")
