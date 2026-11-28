package dev.versatia.rpg.skills.bar

import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.onlinePlayers
import dev.versatia.rpg.skills.config.SkillSettings
import dev.versatia.rpg.skills.registry.SkillRegistry
import dev.versatia.rpg.skills.store.SkillSets
import java.time.Instant
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/**
 * The skill bar of each player: the first `bar-size` slots of the hotbar, the icon of a skill on each place that has
 * one, every other slot the player's own. The database is the truth and the icons only show it: they are made anew
 * whenever a player's skills or cooldowns change, and taken away before anything saves the inventory, so that none
 * keeps them. Server thread only.
 */
@LocalBean
internal class SkillBar(
    private val settings: SkillSettings,
    private val registry: SkillRegistry,
    private val sets: SkillSets,
    private val icons: SkillIcons,
) {
    /** The number of places, which are hotbar slots 0 to `size - 1`, as Bukkit counts them; players count from 1. */
    val size get() = settings.barSize

    /**
     * Makes the hotbar of [player] show their skills now. An item in a slot that a skill takes goes into the inventory,
     * what does not fit to the ground, and a hand on an icon moves to the first slot without one. [full] also takes
     * away icons outside the bar, after a change of `bar-size`; [rebuild] makes every icon anew, after a look changed.
     */
    fun refresh(player: Player, full: Boolean = false, rebuild: Boolean = false) {
        val set = sets.of(player) ?: return clear(player)
        val inventory = player.inventory
        val now = Instant.now()
        for (place in 0 until size) {
            val current = inventory.getItem(place)?.takeUnless { it.isEmpty }
            val shown = icons.skillOf(current)
            val known = set.at(place)
            val skill = known?.let { registry[it.id] }
            if (known == null || skill == null) {
                if (shown != null) inventory.setItem(place, null)
                continue
            }
            val left = known.left(now)
            if (current != null && shown == skill.id && !rebuild) {
                icons.update(player, current, skill, left)?.let { inventory.setItem(place, it) }
                continue
            }
            val evicted = current?.takeIf { shown == null }?.clone()
            inventory.setItem(place, icons.icon(player, skill, left))
            evicted?.let { item -> inventory.addItem(item).values.forEach { player.world.dropItemNaturally(player.location, it) } }
        }
        if (full) for (slot in size until inventory.size) if (icons.skillOf(inventory.getItem(slot)) != null) inventory.setItem(slot, null)
        if (icons.skillOf(inventory.getItem(inventory.heldItemSlot)) != null)
            (0 until HOTBAR).firstOrNull { icons.skillOf(inventory.getItem(it)) == null }?.let { inventory.heldItemSlot = it }
    }

    /** [refresh] for every player online. */
    fun refreshAll(full: Boolean = false, rebuild: Boolean = false) = VersatiaEngine.onlinePlayers.forEach { refresh(it, full, rebuild) }

    /** Brings the cooldowns of every player who has skills up to date; see `CooldownTask`. */
    fun tick() = VersatiaEngine.onlinePlayers.filter { sets.of(it) != null }.forEach { refresh(it) }

    /** Takes every icon away from [player], wherever it is. */
    fun clear(player: Player) {
        val inventory = player.inventory
        for (slot in 0 until inventory.size) if (icons.skillOf(inventory.getItem(slot)) != null) inventory.setItem(slot, null)
        if (icons.skillOf(player.itemOnCursor) != null) player.setItemOnCursor(null)
    }

    /** Takes every icon out of [items], such as the drops of a death. */
    fun strip(items: MutableList<ItemStack>) = items.removeAll { icons.skillOf(it) != null }

    private companion object {
        const val HOTBAR = 9
    }
}
