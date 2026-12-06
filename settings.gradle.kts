pluginManagement {
    repositories {
        maven {
            name = "Fabric"
            url = uri("https://maven.fabricmc.net/")
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "addon-template"

// One project per supported Minecraft version. Each compiles the shared code in common/ plus its own
// versions/<mc>/src (the Compat class), using that version's gradle.properties.
val minecraftVersions = listOf("1.21.4", "1.21.11")

for (mc in minecraftVersions) {
    include(mc)
    project(":$mc").projectDir = file("versions/$mc")
}
