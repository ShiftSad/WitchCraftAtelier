plugins {
    id("java")
    alias(libs.plugins.shadow)
}

repositories {
    mavenCentral()
    maven("https://central.sonatype.com/repository/maven-snapshots/")
}

dependencies {
    implementation(project(":common"))
    implementation(libs.minestom)
    implementation(libs.joml)
}

java {
    // Mirrors the AirBrush Minestom module: 2026.x requires Java 25 (JetBrains).
    toolchain.languageVersion = JavaLanguageVersion.of(25)
    toolchain.vendor = JvmVendorSpec.JETBRAINS
}

val mainClassName = "br.com.vrosa.witchcraft.minestom.WitchCraftServer"

val java25 = javaToolchains.launcherFor {
    languageVersion = JavaLanguageVersion.of(25)
    vendor = JvmVendorSpec.JETBRAINS
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    shadowJar {
        archiveClassifier = ""
        mergeServiceFiles()
        manifest {
            attributes["Main-Class"] = mainClassName
        }
    }

    register<JavaExec>("run") {
        group = "application"
        mainClass = mainClassName
        classpath = sourceSets["main"].runtimeClasspath
        javaLauncher = java25
        workingDir = layout.projectDirectory.dir("run").asFile
        doFirst { workingDir.mkdirs() }
    }
}
