package dev.versatia.rpg.characters.state

import dev.versatia.rpg.characters.config.ResolvedStart
import dev.versatia.rpg.characters.store.Stash
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/** What vanilla's respawn gives a player who died, as their [org.bukkit.event.entity.PlayerDeathEvent] left it. */
internal data class Death(val level: Int, val totalExperience: Int, val keepLevel: Boolean)

/** Puts the vanilla state of a player into a [Stash] and back, the state every character has its own. Server thread only. */
internal object PlayerStates {
    /** The experience level a new character starts at. */
    const val START_LEVEL = 1

    /**
     * The state of [player] now. One who lies dead after [death] gets what vanilla's respawn would give them, so that a
     * rejoin never drops their loot twice: what their inventories still hold, full health and food, no effects, the
     * experience the death left, at their respawn point.
     */
    fun capture(player: Player, death: Death? = null): Stash {
        if (!player.isDead) return Stash(
            location = Locations.encode(player.location),
            respawn = player.respawnLocation?.let(Locations::encode),
            inventory = itemsToBytes(player.inventory.contents),
            enderChest = itemsToBytes(player.enderChest.contents),
            health = player.health,
            food = player.foodLevel,
            saturation = player.saturation,
            exhaustion = player.exhaustion,
            experienceLevel = player.level,
            experienceProgress = player.exp,
            totalExperience = player.totalExperience,
            effects = Effects.encode(player.activePotionEffects),
        )
        val respawn = player.respawnLocation
        val keepLevel = death?.keepLevel == true
        return Stash(
            location = Locations.encode(respawn ?: Bukkit.getWorlds().first().spawnLocation),
            respawn = respawn?.let(Locations::encode),
            inventory = itemsToBytes(player.inventory.contents),
            enderChest = itemsToBytes(player.enderChest.contents),
            health = maxHealth(player),
            food = 20,
            saturation = 5f,
            exhaustion = 0f,
            experienceLevel = if (keepLevel) player.level else death?.level ?: 0,
            experienceProgress = if (keepLevel) player.exp else 0f,
            totalExperience = if (keepLevel) player.totalExperience else death?.totalExperience ?: 0,
            effects = Effects.encode(emptyList()),
        )
    }

    /** Gives [player] the state of [stash]; a world that no longer exists sends them to [fallback] instead. */
    fun apply(player: Player, stash: Stash, fallback: Location) {
        player.teleport(Locations.decode(stash.location) ?: fallback)
        player.setRespawnLocation(stash.respawn?.let(Locations::decode), true)
        player.inventory.contents = ItemStack.deserializeItemsFromBytes(stash.inventory)
        player.enderChest.contents = ItemStack.deserializeItemsFromBytes(stash.enderChest)
        player.health = stash.health.takeIf { it > 0 }?.coerceAtMost(maxHealth(player)) ?: maxHealth(player)
        player.foodLevel = stash.food
        player.saturation = stash.saturation
        player.exhaustion = stash.exhaustion
        player.level = stash.experienceLevel
        player.exp = stash.experienceProgress
        player.totalExperience = stash.totalExperience
        player.clearActivePotionEffects()
        player.addPotionEffects(Effects.decode(stash.effects))
        player.fireTicks = 0
        player.fallDistance = 0f
    }

    /**
     * The state of a character played for the first time: at the place of [start], with its items and effects, an empty
     * ender chest, full health and food, at [START_LEVEL].
     */
    fun reset(player: Player, start: ResolvedStart) {
        player.teleport(start.location)
        player.setRespawnLocation(null, true)
        player.inventory.clear()
        start.inventory.forEach { (slot, item) -> player.inventory.setItem(slot, item.clone()) }
        player.enderChest.clear()
        player.health = maxHealth(player)
        player.foodLevel = 20
        player.saturation = 5f
        player.exhaustion = 0f
        player.level = START_LEVEL
        player.exp = 0f
        player.totalExperience = 0
        player.clearActivePotionEffects()
        player.addPotionEffects(start.effects)
        player.fireTicks = 0
        player.fallDistance = 0f
    }

    /**
     * The health of a character again, once the listeners of its selection may have raised the maximum (a class's
     * bonus): full for a new one, else that of [stash] as far as the maximum allows.
     */
    fun settleHealth(player: Player, stash: Stash?) {
        val health = (stash?.health ?: maxHealth(player)).coerceAtMost(maxHealth(player))
        if (player.health < health) player.health = health
    }

    private fun maxHealth(player: Player) = player.getAttribute(Attribute.MAX_HEALTH)?.value ?: 20.0

    private fun itemsToBytes(items: Array<ItemStack?>) = ItemStack.serializeItemsAsBytes(items.map { it ?: ItemStack.empty() })
}
