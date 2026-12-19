package dev.versatia.rpg.shops

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.shops.config.Shop
import org.bukkit.entity.Player

/**
 * The shops of shops.yml and archetypes/ for other plugins: [ids] names every shop, [shop] peeks at one's
 * resolved offer, [open] shows one's window to [player]. A dialogue of MaRPG-Quests opens a shop with its
 * `open-shop` hook; a player with /shop with its command. Server thread only.
 */
@ExposeSingleton
class Shops internal constructor(
    private val service: ShopService,
    private val windows: ShopWindows,
) {
    /** Every shop id of shops.yml, sorted. */
    fun ids(): Set<String> = service.ids()

    /** The resolved shop [id], or null when no shop has it or it does not resolve. */
    fun shop(id: String): Shop? = service.peek(id)

    /**
     * Shows the shop [shopId] to [player]: false, after telling them why, when they may not trade now, no
     * shop has the id, or it does not resolve.
     */
    fun open(player: Player, shopId: String): Boolean {
        val shop = service.shopFor(player, shopId) ?: return false
        windows.open(shop, player)
        return true
    }
}
