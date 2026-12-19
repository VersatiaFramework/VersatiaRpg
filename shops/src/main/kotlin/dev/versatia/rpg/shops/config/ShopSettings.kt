package dev.versatia.rpg.shops.config

import dev.versatia.config.Value
import dev.versatia.di.LocalBean

/** shops.yml of the data folder, read at start and at every reload: the shops under their own ids. */
@LocalBean
internal class ShopSettings {
    @Value("shops", file = FILE, mapper = ShopDefinitions::class)
    var shops = emptyMap<String, Shop>()

    companion object {
        const val FILE = "shops.yml"
    }
}
