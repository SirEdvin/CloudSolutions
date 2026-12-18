plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.20.1"

stonecutter parameters {
    replacements.string(current.parsed >= "1.21") {
        replace("ResourceLocation(CloudSolutionsCore.MOD_ID,", "ResourceLocation.fromNamespaceAndPath(CloudSolutionsCore.MOD_ID,")
        replace("net.minecraftforge.common.", "net.neoforged.neoforge.common.")
        replace("ForgeConfigSpec", "ModConfigSpec")
        replace("dan200.computercraft.api.turtle.TurtleUpgradeSerialiser", "dan200.computercraft.api.upgrades.UpgradeType")
        replace("TurtleUpgradeSerialiser<*>", "UpgradeType<*>")
    }
}
