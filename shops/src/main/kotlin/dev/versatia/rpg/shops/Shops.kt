package dev.versatia.rpg.shops

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.shops.config.Shop
import org.bukkit.entity.Player

/**
 * The shops of shops.yml for other plugins: [ids] names every shop, [open] shows one's window to [player].
 * A dialogue of MaRPG-Quests opens a shop with its `open-shop` hook; a player with /shop with its command.
 * Server thread only.
 */
@ExposeSingleton
class Shops internal constructor(
    private val service: ShopService,
    private val dialogs: ShopDialogs,
) {
    /** Every shop id of shops.yml, sorted. */
    fun ids(): Set<String> = service.ids()

    /** The shop [id], or null when no shop has it. */
    fun shop(id: String): Shop? = service.shop(id)

    /**
     * Shows the shop [shopId] to [player]: false, after telling them why, when they may not trade now or no
     * shop has the id.
     */
    fun open(player: Player, shopId: String): Boolean {
        val shop = service.shopFor(player, shopId) ?: return false
        dialogs.open(player, shop)
        return true
    }
}
