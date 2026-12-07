package dev.versatia.rpg.monsters.live

import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent
import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.rpg.monsters.definition.DropEntry
import dev.versatia.rpg.monsters.event.MonsterKillEvent
import dev.versatia.rpg.monsters.link.EconomyLink
import dev.versatia.rpg.monsters.link.ItemsLink
import dev.versatia.rpg.monsters.link.NoEconomy
import dev.versatia.rpg.monsters.link.NoItems
import dev.versatia.rpg.monsters.pack.PackSlots
import dev.versatia.text.arg
import java.util.logging.Logger
import kotlin.random.Random
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDeathEvent
import org.bukkit.event.entity.EntityPortalEvent
import org.bukkit.inventory.ItemStack

/**
 * What becomes of monsters: a kill by a player gives them the experience, the money and the drops of the monster's
 * file, in place of the model's own; a monster leaving its world, by death or with its chunk, is forgotten and leaves
 * its pack; none goes through a portal.
 */
@LocalBean
internal class MonsterDeaths(
    private val live: LiveMonsters,
    private val nameplates: Nameplates,
    private val packs: PackSlots,
    private val settings: MonsterSettings,
    private val messages: Messages,
    private val logger: Logger,
    private val economy: EconomyLink = NoEconomy,
    private val items: ItemsLink = NoItems,
) : Listener {
    private val failedDrops = HashSet<String>()

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onDeath(event: EntityDeathEvent) {
        val monster = live[event.entity] ?: return
        monster.died = true
        nameplates.remove(monster)
        event.drops.clear()
        event.droppedExp = 0
        val killer = event.entity.killer ?: return
        val rewards = monster.type.rewardsAt(monster.level)
        val drops = monster.type.drops.roll(Random.Default)?.let(::itemOf)?.let { mutableListOf(it) } ?: mutableListOf()
        val kill = MonsterKillEvent(monster.entity, monster.type.id, monster.level, killer, rewards.exp.roll(), rewards.money.random().toLong(), drops)
        kill.callEvent()
        if (kill.exp > 0) Experience.give(killer, kill.exp)
        val money = if (kill.money > 0 && economy.deposit(killer, kill.money)) kill.money else 0
        event.drops += kill.drops
        if (settings.notifyRewards) notify(killer, kill.exp, money)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onRemove(event: EntityRemoveFromWorldEvent) {
        val monster = live.remove(event.entity) ?: return
        nameplates.remove(monster)
        monster.pack?.let { packs.left(it, monster) }
    }

    @EventHandler(ignoreCancelled = true)
    fun onPortal(event: EntityPortalEvent) {
        if (live[event.entity] != null) event.isCancelled = true
    }

    private fun itemOf(entry: DropEntry): ItemStack? {
        val amount = entry.amount.random()
        if (entry.item.startsWith(MINECRAFT)) return Material.matchMaterial(entry.item)?.let { ItemStack(it, amount) }
        return try {
            items.create(entry.item, amount)
        } catch (e: IllegalArgumentException) {
            // Once for each item: a kill of every monster of its type would say it again
            if (failedDrops.add(entry.item)) logger.warning("A monster could not drop ${entry.item}: ${e.message}; it is not said again")
            null
        }
    }

    private fun notify(player: Player, exp: Double, money: Long) {
        val key = when {
            exp > 0 && money > 0 -> "reward.exp-money"
            exp > 0 -> "reward.exp"
            money > 0 -> "reward.money"
            else -> return
        }
        val message = messages[key]
        if (message.raw.isNotEmpty()) player.sendActionBar(message.get(arg("exp", Experience.show(exp)), arg("money", economy.money(money))))
    }

    private companion object {
        const val MINECRAFT = "minecraft:"
    }
}
