plugins {
    // Downloads JDK 25 when it is not installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "destination-ips-operator"

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

// contracts/ is a plain folder of contract files (XSDs, samples, docs); the code is in service/.
include("service")
