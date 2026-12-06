import net.fabricmc.loom.api.LoomGradleExtensionAPI

plugins {
    alias(libs.plugins.fabric.loom.remap) apply false
}

val archivesBaseName = providers.gradleProperty("archives_base_name").get()
val mavenGroup = providers.gradleProperty("maven_group").get()
val versionSuffix = providers.gradleProperty("version_suffix").getOrElse("")
val modVersion = providers.gradleProperty("mod_version")
    .orElse(providers.gradleProperty("version"))
    .orElse(libs.versions.mod.version)
    .get() + versionSuffix
val loaderVersion = libs.versions.fabric.loader.get()
val commonDir = file("common/src/main")

// Every project under versions/ builds the shared code in common/ against its own Minecraft version.
subprojects {
    apply(plugin = "net.fabricmc.fabric-loom-remap")

    val mc = property("minecraft_version") as String
    val mcDependency = property("minecraft_dependency") as String
    val meteor = property("meteor_version") as String
    val jdk = property("jdk_version") as String

    group = mavenGroup
    version = "$modVersion+$mc"
    extensions.configure<BasePluginExtension> {
        archivesName = archivesBaseName
    }

    repositories {
        maven {
            name = "meteor-maven"
            url = uri("https://maven.meteordev.org/releases")
        }
        maven {
            name = "meteor-maven-snapshots"
            url = uri("https://maven.meteordev.org/snapshots")
        }
    }

    extensions.configure<SourceSetContainer> {
        named("main") {
            java.srcDir(commonDir.resolve("java"))
            resources.srcDir(commonDir.resolve("resources"))
        }
    }

    dependencies {
        // Mojang's official names, the same ones 26.3 ships with, so common/ compiles unchanged on every version.
        "minecraft"("com.mojang:minecraft:$mc")
        "mappings"(project.extensions.getByType<LoomGradleExtensionAPI>().officialMojangMappings())
        "modImplementation"("net.fabricmc:fabric-loader:$loaderVersion")
        "modImplementation"("meteordevelopment:meteor-client:$meteor")
    }

    extensions.configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(jdk.toInt()))
        }
    }

    tasks {
        named<ProcessResources>("processResources") {
            val propertyMap = mapOf(
                "version" to project.version,
                "minecraft_version" to mcDependency,
                "jdk_version" to jdk,
            )

            inputs.properties(propertyMap)
            filesMatching("fabric.mod.json") {
                expand(propertyMap)
            }
        }

        named<Jar>("jar") {
            inputs.property("archivesName", archivesBaseName)
            val licenseName = "LICENSE_$archivesBaseName"

            from(rootProject.file("LICENSE")) {
                rename("LICENSE", licenseName)
            }
        }

        withType<JavaCompile>().configureEach {
            options.release.set(jdk.toInt())
            options.compilerArgs.addAll(
                listOf(
                    "-Xlint:deprecation",
                    "-Xlint:unchecked"
                )
            )
        }
    }
}
