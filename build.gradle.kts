import com.diffplug.gradle.spotless.SpotlessExtension

plugins {
    java
    id("fabric-loom") version "1.18.4" apply false
    id("site.siredvin.root") version "0.9.4"
    id("site.siredvin.release") version "0.9.4"
    id("com.dorongold.task-tree") version "4.0.0"
    id("site.siredvin.linting") version "0.9.4"
}

val minecraftVersions = providers.gradleProperty("maintainedMinecraftVersions").get().split(',')
tasks.register("gameTest") {
    group = "verification"
    description = "Runs all CloudSolutions GameTests on Fabric, Forge and NeoForge."
    dependsOn(minecraftVersions.flatMap { listOf(":forge:$it:runGameTestServer", ":fabric:$it:runCloudSolutionsGameTest") })
}

tasks.named("build") {
    dependsOn(minecraftVersions.flatMap { v -> listOf("core", "fabric", "forge").map { ":$it:$v:build" } })
}

subprojectShaking {
    withKotlin.set(true)
    kotlinVersion.set("2.0.0")
}
val config = subprojectShaking
val setupSubproject = subprojectShaking::setupSubproject
val projectGroup: String by project
subprojects {
    if (projectDir.parentFile.name == "versions") {
        val minecraftVersion = name
        extra["minecraftVersion"] = minecraftVersion
        config.javaVersion.set(if (name == "1.20.1") JavaVersion.VERSION_17 else JavaVersion.VERSION_21)
        if (name == "1.21.1") extra["modVersion"] = project.property("modVersion121")
        config.kotlinVersion.set(if (name == "1.20.1") "2.0.20" else "2.0.0")
        setupSubproject(this)
        if (path.startsWith(":core:")) pluginManager.apply("net.fabricmc.fabric-loom-companion")
        // Every leaf has the same name; Gradle module identities must still be unique.
        group = "$projectGroup.${path.split(':')[1]}"
        extensions.configure<SpotlessExtension> {
            java { target(emptyList<String>()) }
            kotlin { target(emptyList<String>()) }
            kotlinGradle { target(emptyList<String>()) }
        }
        tasks.withType<Jar>().configureEach {
            exclude("**/.cache/**")
            dependsOn("stonecutterGenerate")
        }
        tasks.withType<ProcessResources>().configureEach { dependsOn("stonecutterGenerate") }
        tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
            compilerOptions.allWarningsAsErrors.set(false)
        }
        if (path.startsWith(":fabric:") || path.startsWith(":forge:")) {
            // Stonecutter and the loader both add generated roots on the active node.
            val resources = extensions.getByType<SourceSetContainer>().named("main").get().resources
            gradle.projectsEvaluated {
                resources.setSrcDirs(
                    resources.srcDirs.filterNot { it.parentFile.name == "generated" } +
                        listOf(file("src/generated/resources"), project.parent!!.file("src/generated/resources")),
                )
            }
            evaluationDependsOn(":core:$minecraftVersion")
            afterEvaluate {
                tasks.named("processResources") { dependsOn(":core:$minecraftVersion:stonecutterGenerate") }
                tasks.withType<Jar>().configureEach { dependsOn(":core:$minecraftVersion:stonecutterGenerate") }
                tasks.named<Jar>("sourcesJar") {
                    from(project(":core:$minecraftVersion").extensions.getByType<SourceSetContainer>().named("main").map { it.allSource })
                    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
                }
                if (path.startsWith(":forge:")) {
                    val native = extensions.getByType<net.neoforged.moddevgradle.dsl.ModDevExtension>()
                    native.runs.configureEach {
                        if (name != "gameTestServer") loadedMods.set(setOf(native.mods.named("cloudsolutions").get()))
                    }
                }
                val report = layout.buildDirectory.file("test-results/cloudsolutions-gametest.xml")
                tasks.named(if (path.startsWith(":fabric:")) "runCloudSolutionsGameTest" else "runGameTestServer") {
                    doFirst { report.get().asFile.delete() }
                    doLast { check(report.get().asFile.isFile) { "GameTest process exited without a fresh report: ${report.get().asFile}" } }
                }
            }
        }
        pluginManager.withPlugin("maven-publish") {
            extensions.configure<PublishingExtension> {
                publications.withType<MavenPublication>().configureEach { groupId = projectGroup }
            }
        }
    }
}

githubShaking {
    projectRepo.set("CloudSolutions")
    modBranch.set("multiversion")
    useFabric.set(false)
    useForge.set(false)
    shake()
}

extensions.configure<com.github.breadmoirai.githubreleaseplugin.GithubReleaseExtension> {
    val modVersion = providers.gradleProperty("modVersion").zip(providers.gradleProperty("modVersion121")) { legacy, modern ->
        require(legacy == modern) { "Set both lines to the same new version before a combined release" }
        legacy
    }
    tagName.set(modVersion.map { "v$it" })
    releaseName.set(modVersion.map { "Cloud Solutions $it (1.20.1 / 1.21.1)" })
    overwrite.set(false)
    allowUploadToExisting.set(false)
    gradle.projectsEvaluated {
        for (version in minecraftVersions) {
            releaseAssets.from(project(":fabric:$version").tasks.named("remapJar"))
            releaseAssets.from(project(":forge:$version").tasks.named(if (version == "1.20.1") "reobfJar" else "jar"))
        }
    }
}

repositories { mavenCentral() }

spotless {
    java {
        target(
            fileTree("projects") {
                include("**/src/**/*.java")
                exclude("**/build/**", "**/src/generated/**")
            },
        )
    }
    kotlin {
        target(
            fileTree("projects") {
                include("**/src/**/*.kt")
                exclude("**/build/**", "**/src/generated/**")
            },
        )
    }
    kotlinGradle { target("*.gradle.kts", "gradle/*.gradle.kts", "projects/core/*.gradle.kts", "projects/fabric/*.gradle.kts", "projects/forge/*.gradle.kts") }
}
