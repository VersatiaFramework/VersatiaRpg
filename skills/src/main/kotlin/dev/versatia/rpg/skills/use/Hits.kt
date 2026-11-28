package dev.versatia.rpg.skills.use

import dev.versatia.VersatiaEngine
import dev.versatia.checkPrimaryThread
import dev.versatia.di.LocalBean
import dev.versatia.rpg.skills.SkillUse
import java.util.UUID
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent

/**
 * The hits of skills that land. A hit hurts as the player, which fires the damage event at once; seen at MONITOR and
 * not cancelled, it got past vanilla and every plugin, so it landed. Server thread only.
 */
@LocalBean
internal class Hits : Listener {
    /** The attacker and victim of every hit that landed during the [landed] under way, null while none is. */
    private var watching: MutableSet<Pair<UUID, UUID>>? = null

    /** Hurts [target] by [amount] as [player]; true when the hit landed, false when vanilla or a plugin stopped it. */
    fun hit(player: Player, target: LivingEntity, amount: Double): Boolean {
        VersatiaEngine.checkPrimaryThread("SkillUse.hit")
        return landed(player, target) { target.damage(amount, player) }
    }

    /** Whether a hit of [attacker] on [victim] landed while [action] ran; a hit of another pair, a thorn's say, does not count. */
    fun landed(attacker: Entity, victim: Entity, action: () -> Unit): Boolean {
        val outer = watching
        val landed = HashSet<Pair<UUID, UUID>>()
        watching = landed
        try {
            action()
        } finally {
            watching = outer
        }
        return attacker.uniqueId to victim.uniqueId in landed
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) = saw(event.damager, event.entity)

    /** A hit of [attacker] on [victim] got past every plugin. */
    fun saw(attacker: Entity, victim: Entity) {
        watching?.add(attacker.uniqueId to victim.uniqueId)
    }
}

/** A use of a skill as VersatiaRpg-Skills makes it, its hits seen by [hits]. */
internal class SkillUseImpl(override val player: Player, override val id: String, override val level: Int, private val hits: Hits) : SkillUse {
    override fun hit(target: LivingEntity, amount: Double) = hits.hit(player, target, amount)
}
