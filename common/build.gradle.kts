plugins {
    id("java-library")
}

dependencies {
    // AirBrush drawing core. Resolved from the ./AirBrush composite build
    // (falls back to the mavenLocal artifact br.com.vrosa:common:1.0.0).
    api("br.com.vrosa:common:1.0.0")

    compileOnly(libs.adventure.api)
    compileOnly(libs.joml)
    compileOnly(libs.annotations)
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}
