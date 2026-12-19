package dev.versatia.rpg.shops.config

import dev.versatia.config.Value
import dev.versatia.di.LocalBean

/** shops.yml of the data folder, read at start and at every reload: the raw shops, resolved against the archetypes on opening. */
@LocalBean
internal class ShopSettings {
    @Value("shops", file = FILE, mapper = ShopDefinitions::class)
    var shops = emptyMap<String, ShopRaw>()

    companion object {
        const val FILE = "shops.yml"
    }
}
