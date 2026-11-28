plugins {
    // Downloads JDK 25 when it is not installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "destination-ips-operator"

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

// Shared Nexus data contract (Java 25 library over the 17 Nexus XSDs).
includeBuild("contracts/java")

include("service")
