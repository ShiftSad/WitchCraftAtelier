plugins {
    id("java-library")
    alias(libs.plugins.shadow)
    alias(libs.plugins.run.paper)
}

repositories {
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:${libs.versions.paper.api.get()}")
    implementation(project(":common"))
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

val packResourcePack by tasks.registering(Zip::class) {
    archiveFileName = "witchcraft-resourcepack.zip"
    destinationDirectory = layout.buildDirectory.dir("generated/resourcepack")
    from(layout.projectDirectory.dir("resourcepack"))
    isReproducibleFileOrder = true
    isPreserveFileTimestamps = false
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    jar {
        enabled = false
    }

    shadowJar {
        archiveBaseName = "WitchCraft"
        archiveClassifier = ""
    }

    runServer {
        minecraftVersion(libs.versions.minecraft.get())
        jvmArgs(
            "-Xms2G", "-Xmx2G",
            "-Dcom.mojang.eula.agree=true",
        )
        downloadPlugins {
            // Lets older/newer clients join the 1.21.4 dev server.
            hangar("ViaVersion", "5.9.1")
        }
    }

    processResources {
        from(packResourcePack)
        val props = mapOf("version" to version)
        filesMatching("paper-plugin.yml") {
            expand(props)
        }
    }
}
