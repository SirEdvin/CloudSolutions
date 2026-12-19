plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.20.1"

stonecutter parameters {
    replacements.string(current.parsed >= "1.21") {
        replace("FabricGeneratorSink(pack)", "FabricGeneratorSink(pack, fabricDataGenerator.registries)")
        replace("tag.convention.v1.", "tag.convention.v2.")
    }
}
