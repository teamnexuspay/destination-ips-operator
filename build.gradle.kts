// Root build: no code here. Modules: contracts/ (nexuspay-contracts library) and service/ (Spring Boot app).
plugins {
    alias(libs.plugins.spring.boot) apply false
}

allprojects {
    group = "com.nexuspay"
    version = "0.1.0-SNAPSHOT"
}
