// NexusPay shared data contract: Java 25 library over the 17 Nexus XSDs.
// Build on its own (./gradlew build) or from a service with includeBuild("contracts/java").
plugins {
    // Downloads JDK 25 automatically when it is not installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
rootProject.name = "nexuspay-contracts"
