import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.tasks.Sync
import site.siredvin.peripheralium.gradle.mavenDependencies

@Suppress("DSL_SCOPE_VIOLATION")
plugins {
    id("site.siredvin.publishing")
    id("site.siredvin.mod-publishing")
    id("site.siredvin.neoforge")
}

baseShaking {
    projectPart.set("forge")
    shake()
}

neoforgeShaking {
    commonProjectName.set("core:1.21.1")
    useAT.set(true)
    extraRawVersionMappings.set(
        mapOf(
            "computercraft" to libs121.versions.cc.tweaked.get(),
            "tweakium" to libs121.versions.tweakium.asProvider().get(),
            "broccolium" to libs121.versions.broccolium.asProvider().get(),
        ),
    )
    shake()
}

val embeddedGameLibraries by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}
val embeddedGameLibrariesDirectory = layout.buildDirectory.dir("generated/embeddedGameLibraries")
val unpackEmbeddedGameLibraries = tasks.register<Sync>("unpackEmbeddedGameLibraries") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(provider { embeddedGameLibraries.map(::zipTree) })
    into(embeddedGameLibrariesDirectory)
    exclude("META-INF/MANIFEST.MF")
    exclude("META-INF/*.RSA", "META-INF/*.SF", "META-INF/*.DSA")
}

sourceSets.main {
    output.dir(mapOf("builtBy" to unpackEmbeddedGameLibraries), embeddedGameLibrariesDirectory)
}

val testMod = sourceSets.create("testMod") {
    compileClasspath += sourceSets.main.get().compileClasspath
    compileClasspath += sourceSets.main.get().output
    compileClasspath += project(":core:1.21.1").sourceSets["testMod"].output
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
    runtimeClasspath += sourceSets.main.get().output
    runtimeClasspath += project(":core:1.21.1").sourceSets["testMod"].output
}

repositories {
    maven {
        name = "Kotlin for Forge"
        url = uri("https://thedarkcolour.github.io/KotlinForForge/")
        content {
            includeGroup("thedarkcolour")
        }
    }
    // location of the maven that hosts JEI files since January 2023
    maven {
        name = "Jared's maven"
        url = uri("https://maven.blamejared.com/")
        content {
            includeGroup("mezz.jei")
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
    implementation(libs121.bundles.kotlin)
    implementation(libs121.bundles.forge.raw)

    compileOnly(libs121.bundles.db)
    libs121.bundles.db.get().forEach {
        val runtimeDependency = project.dependencies.create(it) as ExternalModuleDependency
        runtimeDependency.isTransitive = false
        add(embeddedGameLibraries.name, runtimeDependency)
    }
    compileOnly(libs121.bundles.metrics)
    libs121.bundles.metrics.get().forEach {
        val runtimeDependency = project.dependencies.create(it) as ExternalModuleDependency
        runtimeDependency.isTransitive = false
        add(embeddedGameLibraries.name, runtimeDependency)
    }
    implementation(libs121.bundles.forge.cc)
    implementation(libs121.bundles.forge.include) {
        isTransitive = false
    }

    jarJar(libs121.bundles.forge.jjar) {
        isTransitive = false
    }

    runtimeOnly(libs121.bundles.externalMods.forge.runtime)

    for (feature in listOf("", "test-mod", "cct-test-mod")) {
        add(testMod.implementationConfigurationName, libs121.testiarium.forge.get().toString()) {
            isTransitive = false
            if (feature.isNotEmpty()) capabilities { requireCapability("site.siredvin:testiarium-forge-$feature") }
        }
    }
}

neoForge {
    runs.named("data") {
        programArguments.set(
            listOf(
                "--mod", "cloudsolutions", "--all", "--output", layout.buildDirectory.dir("datagen").get().asFile.absolutePath,
                "--existing", rootProject.file("projects/core/src/main/resources").absolutePath,
                "--existing", file("src/main/resources").absolutePath,
            ),
        )
    }
    parchment {
        minecraftVersion = libs121.versions.parchmentMc.get()
        mappingsVersion = libs121.versions.parchment.get()
    }
    val cloudsolutions = mods.named("cloudsolutions")
    val cloudsolutionsTestMod by mods.registering {
        sourceSet(testMod)
        sourceSet(project(":core:1.21.1").sourceSets["testMod"])
    }
    runs {
        register("gameTestServer") {
            type = "gameTestServer"
            sourceSet.set(testMod)
            gameDirectory = file("run/cloudsolutions-gametest")
            systemProperty("neoforge.enabledGameTestNamespaces", "cloudsolutions_testmod")
            systemProperty("testiarium.tags", "cloudsolutions")
            systemProperty("testiarium.structures", project.project(":core:1.21.1").layout.buildDirectory.dir("resources/testMod/gameteststructures").get().asFile.absolutePath)
            systemProperty("testiarium.fixture-source", rootProject.file("projects/core/src/testMod/resources/gameteststructures").absolutePath)
            systemProperty("testiarium.cct-fixtures", project.project(":core:1.21.1").layout.buildDirectory.dir("resources/testMod/computer").get().asFile.absolutePath)
            systemProperty("testiarium.gametest-report", layout.buildDirectory.file("test-results/cloudsolutions-gametest.xml").get().asFile.absolutePath)
            jvmArgument("-ea")
            programArgument("--nogui")
            loadedMods.add(cloudsolutions.get())
            loadedMods.add(cloudsolutionsTestMod.get())
        }
    }
}

modPublishing {
    output.set(tasks.jar)
    requiredDependencies.set(
        listOf(
            "cc-tweaked",
            "kotlin-for-forge",
        ),
    )
    shake()
}

modrinth { loaders.set(listOf("neoforge")) }

publishingShaking {
    shake()
    project.publishing {
        publications {
            named<MavenPublication>("maven") {
                mavenDependencies {
                    exclude(dependencies.create("site.siredvin:"))
                    exclude(libs121.jei.forge.get())
                }
            }
        }
    }
}
