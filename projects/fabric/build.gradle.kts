import net.darkhax.curseforgegradle.TaskPublishCurseForge
import site.siredvin.peripheralium.gradle.mavenDependencies

@Suppress("DSL_SCOPE_VIOLATION")
plugins {
    id("site.siredvin.fabric")
    id("site.siredvin.publishing")
    id("site.siredvin.mod-publishing")
}

val modVersion: String by extra
val minecraftVersion: String by extra
val modBaseName: String by extra
val is121 = sc.current.parsed >= "1.21"
val commonProject = project(":core:$minecraftVersion")

baseShaking {
    projectPart.set("fabric")
    integrationRepositories.set(true)
    shake()
}

fabricShaking {
    commonProjectName.set("core:$minecraftVersion")
    accessWidener.set(rootProject.file("projects/core/src/main/resources/cloudsolutions.accesswidener"))
    extraRawVersionMappings.set(
        mapOf(
            "computercraft" to if (is121) libs121.versions.cc.tweaked.get() else libs.versions.cc.tweaked.get(),
            "forgeconfigapiport" to if (is121) libs121.versions.forgeconfigapirt.get() else libs.versions.forgeconfigapirt.get(),
            "tweakium" to if (is121) libs121.versions.tweakium.asProvider().get() else libs.versions.tweakium.asProvider().get(),
            "broccolium" to if (is121) libs121.versions.broccolium.asProvider().get() else libs.versions.broccolium.asProvider().get(),
        ),
    )
    stablePlayer.set(true)
    shake()
}

val testMod = sourceSets.create("testMod") {
    compileClasspath += sourceSets.main.get().compileClasspath
    compileClasspath += sourceSets.main.get().output
    compileClasspath += commonProject.sourceSets["testMod"].output
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
    runtimeClasspath += sourceSets.main.get().output
    runtimeClasspath += commonProject.sourceSets["testMod"].output
}

net.fabricmc.loom.configuration.RemapConfigurations.setupForSourceSet(project, testMod)

// Loom remaps multiple feature variants of one component into overlapping outputs.
// 1.21 needs the structure testmod; defer its one-shot scan until CloudSolutions registers.
val features = if (is121) listOf("", "test-mod", "cct-test-mod") else listOf("", "cct-test-mod")
val testiariumArtifacts = features.map { feature ->
    configurations.detachedConfiguration(
        *listOf("core", "fabric").map { part ->
            dependencies.create("site.siredvin:testiarium-$part-$minecraftVersion:${libs.versions.testiarium.get()}") {
                if (feature.isNotEmpty()) capabilities { requireCapability("site.siredvin:testiarium-$part-$feature") }
            }
        }.toTypedArray(),
    ).apply { isTransitive = false }
}

loom {
    mods {
        register("cloudsolutions-testmod") {
            sourceSet(testMod)
            sourceSet(commonProject.sourceSets["testMod"])
        }
    }
    runs {
        named("data") {
            // Datagen emits both shared assets and version-specific data. Review before copying.
            jvmArguments.set(jvmArguments.get().filterNot { it.startsWith("-Dfabric-api.datagen.output-dir=") })
            systemProperties.put("fabric-api.datagen.output-dir", layout.buildDirectory.dir("datagen").get().asFile.absolutePath)
        }
        create("cloudSolutionsGameTest") {
            server()
            source(testMod)
            property("fabric-api.gametest", "true")
            property("fabric.debug.loadLate", if (is121) "testiarium_cct_testmod,testiarium_testmod" else "testiarium_cct_testmod")
            property("testiarium.tags", "cloudsolutions")
            property("testiarium.structures", commonProject.layout.buildDirectory.dir("resources/testMod/gameteststructures").get().asFile.absolutePath)
            property("testiarium.fixture-source", rootProject.file("projects/core/src/testMod/resources/gameteststructures").absolutePath)
            property("testiarium.cct-fixtures", commonProject.layout.buildDirectory.dir("resources/testMod/computer").get().asFile.absolutePath)
            property("testiarium.gametest-report", layout.buildDirectory.file("test-results/cloudsolutions-gametest.xml").get().asFile.absolutePath)
            vmArg("-ea")
            runDir("run/cloudsolutions-gametest")
        }
    }
}

repositories {
    // location of the maven that hosts JEI files since January 2023
    maven {
        name = "Jared's maven"
        url = uri("https://maven.blamejared.com/")
        content {
            includeGroup("mezz.jei")
        }
    }
    maven {
        name = "ModMenu maven"
        url = uri("https://maven.terraformersmc.com/releases")
        content {
            includeGroup("com.terraformersmc")
        }
    }
    maven {
        url = uri("https://www.jitpack.io")
        content {
            includeGroup("com.github.artbits")
        }
    }
}

dependencies {
    implementation(if (is121) libs121.bundles.kotlin else libs.bundles.kotlin)
    implementation(libs.bundles.db)
    include(libs.bundles.db)
    implementation(libs.bundles.metrics)
    include(libs.bundles.metrics)

    modImplementation(if (is121) libs121.bundles.fabric.core else libs.bundles.fabric.core)
    modImplementation(if (is121) libs121.bundles.fabric.cc else libs.bundles.fabric.cc) {
        exclude("net.fabricmc.fabric-api")
        exclude("net.fabricmc", "fabric-loader")
    }
    modImplementation(if (is121) libs121.bundles.fabric.include else libs.bundles.fabric.include) {
        if (is121) {
            isTransitive = false
        } else {
            exclude("net.fabricmc.fabric-api")
            exclude("net.fabricmc", "fabric-loader")
        }
    }
    include(if (is121) libs121.bundles.fabric.include else libs.bundles.fabric.include)

    modRuntimeOnly(if (is121) libs121.bundles.externalMods.fabric.runtime else libs.bundles.externalMods.fabric.runtime) {
        exclude("net.fabricmc.fabric-api")
        exclude("net.fabricmc", "fabric-loader")
    }

    add("modTestModImplementation", if (is121) libs121.bundles.kotlin else libs.bundles.kotlin)
    add("modTestModImplementation", if (is121) libs121.bundles.fabric.core else libs.bundles.fabric.core)
    add("modTestModImplementation", if (is121) libs121.bundles.fabric.cc else libs.bundles.fabric.cc)
    testiariumArtifacts.forEach { add("modTestModImplementation", files(it)) }
}

modPublishing {
    output.set(tasks.remapJar)
    requiredDependencies.set(
        listOf(
            "cc-tweaked",
            "fabric-language-kotlin",
        ),
    )
    requiredDependenciesCurseforge.add("forge-config-api-port")
    requiredDependenciesModrinth.add("forge-config-api-port")
    shake()
}

modrinth { loaders.set(listOf("fabric")) }

publishingShaking {
    shake()
    project.publishing {
        publications {
            named<MavenPublication>("maven") {
                mavenDependencies {
                    exclude(project.dependencies.create("site.siredvin:"))
                }
            }
        }
    }
}

tasks.named<TaskPublishCurseForge>("publishCurseForge") {
    uploadArtifacts.forEach { it.addEnvironment("Client", "Server") }
}
