// Root build: no code here. The Spring Boot app is in service/; the Nexus contract files are in contracts/.
plugins {
    alias(libs.plugins.spring.boot) apply false
}

allprojects {
    group = "com.nexuspay"
    version = "0.1.0-SNAPSHOT"
}
