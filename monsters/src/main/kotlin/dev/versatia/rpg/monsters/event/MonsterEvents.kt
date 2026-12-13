package dev.versatia.rpg.monsters.event

import org.bukkit.Location
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Mob
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import org.bukkit.inventory.ItemStack

/**
 * Before a monster of [type], the id of its file, at [level] appears at [location], with its pack [pack] (the id of the
 * pack's file) or alone, null, such as by `/monsters spawn`. Cancelled, it does not appear; a pack missing a member
 * appears without it. All events: docs/events.md.
 */
class MonsterSpawnEvent(val type: String, val level: Int, val location: Location, val pack: String?) : Event(), Cancellable {
    private var cancelled = false

    override fun isCancelled() = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
    }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * When [killer] killed [monster], of [type] at [level], before they get [exp] experience points (a part of one too) and [money] and before
 * [drops] fall where it died: what a listener sets of them is what the kill gives, such as a server's glue lowering
 * the rewards of a monster far below the killer's level. A kill without a killer gives nothing and fires no event.
 */
class MonsterKillEvent(
    val monster: Mob,
    val type: String,
    val level: Int,
    val killer: Player,
    exp: Double,
    money: Long,
    val drops: MutableList<ItemStack>,
) : Event() {
    var exp = exp
        set(value) {
            require(value >= 0 && value.isFinite()) { "Experience must not be negative or infinite, got $value" }
            field = value
        }

    var money = money
        set(value) {
            require(value >= 0) { "Money must not be negative, got $value" }
            field = value
        }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * After the last monster of a pack of [pack], the id of its file, living in [region], died: it appears again, somewhere
 * else in the region, in [respawnSeconds], which a listener may change. A pack whose monsters vanished unkilled, with
 * their chunks, comes back without this event.
 */
class PackWipedEvent(val pack: String, val region: String, respawnSeconds: Int) : Event() {
    var respawnSeconds = respawnSeconds
        set(value) {
            require(value >= 0) { "A pack's respawn must not be negative, got $value seconds" }
            field = value
        }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Before [monster], of [type], uses its special attack [attack], the id of its file, against [target]. Cancelled, the
 * monster does not use it, and tries it again only once its cooldown is over.
 */
class MonsterAttackEvent(val monster: Mob, val type: String, val attack: String, val target: LivingEntity) : Event(), Cancellable {
    private var cancelled = false

    override fun isCancelled() = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
    }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Before [monster], of [type], uses its trait [trait], the id of its file: while it fights [target], or as [target]
 * hurts it. Cancelled, the monster does not use it, and tries it again only once its cooldown is over.
 */
class MonsterTraitEvent(val monster: Mob, val type: String, val trait: String, val target: LivingEntity) : Event(), Cancellable {
    private var cancelled = false

    override fun isCancelled() = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
    }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
