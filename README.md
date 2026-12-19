# SirEdvin's Cloud solutions

[![Download UnlimitedPeripheralWorks on CurseForge](https://img.shields.io/static/v1?label=Download&message=Curseforge&color=E04E14&logoColor=E04E14&logo=CurseForge)][CurseForge]
[![DownloadUnlimitedPeripheralWorks on Modrinth](https://img.shields.io/static/v1?label=Download&color=00AF5C&logoColor=00AF5C&logo=Modrinth&message=Modrinth)][Modrinth]

Tired of too bare metal world of CC:T? What your own database to be reliable no matter what? What some block draw charts for you? Then get ready for SirEdvin's Cloud solutions, mod that designed to provide you with all this crap.

Visit [documentation](https://docs.siredvin.site/CloudSolutions/) to know more. 

[curseforge]: https://legacy.curseforge.com/minecraft/mc-mods/siredvins-cloud-solutions "Download Cloud Solutions from CurseForge"
[modrinth]:https://modrinth.com/mod/cloud-solutions "Download Cloud Solutions from Modrinth"

## Building and testing

Run the wrapper with JDK 25 and make JDKs 17 and 21 available as toolchains. Stonecutter 0.10.1 manages `core`, `fabric` and `forge`; the latter uses Forge for 1.20.1 and NeoForge for 1.21.1. Both TypeScript projects run once, outside the Minecraft matrix.

```sh
./gradlew --no-daemon projects tasks --all
./gradlew --no-daemon clean build
./gradlew --no-daemon gameTest
```

`gameTest` compiles the Lua fixtures and runs the KV Storage and Crafka Broker suites on all four targets. `test` alone does not run Minecraft. Use disposable worlds: each loader node keeps its GameTest state in `projects/<loader>/versions/<mc>/run/cloudsolutions-gametest`. Move old test worlds aside before rerunning. XML and HTML reports are under the node’s `build/test-results/`.

For one target use `:fabric:1.21.1:runCloudSolutionsGameTest` or `:forge:1.20.1:runGameTestServer`, substituting either supported version. The same prefixes select `runClient`, `runServer` and `runData`.

Edit shared files under `projects/<module>/src`; keep incompatible APIs and version-specific data under `projects/<module>/versions/<mc>/src`. `runData` writes to the node’s `build/datagen` for review: copy common `assets/` into the loader’s shared `src/generated/resources/` and `data/` into the matching node’s `src/generated/resources/`. Never edit `build/generated/stonecutter`. Switch all controllers together and build separately. Reset to the canonical 1.20.1 sources before committing:

```sh
./gradlew --no-daemon 'Set active project to 1.21.1'
./gradlew --no-daemon build
./gradlew --no-daemon 'Reset active project'
./gradlew --no-daemon build gameTest
```

Production JARs are in each loader node’s `build/libs/`: Fabric `remapJar`, Forge `reobfJar`, NeoForge `jar`. Do not distribute development or sources JARs. The checked-in `modVersion` (1.20.1) and `modVersion121` (1.21.1) retain the historical versions; set both to the same **new** version before a combined release.