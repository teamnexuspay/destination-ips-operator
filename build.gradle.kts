// Root build: no code here. The application is in service/, the contract library in contracts/java.
plugins {
    alias(libs.plugins.spring.boot) apply false
}

allprojects {
    group = "com.nexuspay"
    version = "0.1.0-SNAPSHOT"
}
