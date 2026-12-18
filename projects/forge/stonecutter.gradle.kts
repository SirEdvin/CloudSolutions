plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.20.1"

stonecutter parameters {
    replacements.string(current.parsed >= "1.21") {
        replace("net.minecraftforge.common.Tags", "net.neoforged.neoforge.common.Tags")
    }
}
