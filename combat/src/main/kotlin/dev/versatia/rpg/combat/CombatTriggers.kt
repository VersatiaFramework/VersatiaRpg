package dev.versatia.rpg.combat

import dev.versatia.di.LocalBean
import dev.versatia.rpg.combat.config.CombatSettings
import kotlin.math.roundToInt
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.entity.TNTPrimed
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityRegainHealthEvent
import org.bukkit.event.entity.FoodLevelChangeEvent

/**
 * What vanilla does that combat mode reacts to: a hit starts it or resets its timer, as `triggers` of config.yml says, a
 * projectile or a primed TNT counting as its source's hit; in it, health from a full food bar and food from eating come
 * back at the pace of `regeneration`.
 */
@LocalBean
internal class CombatTriggers(private val modes: CombatModes, private val settings: CombatSettings) : Listener {
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onHit(event: EntityDamageByEntityEvent) {
        val victim = event.entity as? LivingEntity ?: return
        val attacker = sourceOf(event.damager)?.takeIf { it != victim } ?: return
        when {
            attacker is Player && victim is Player -> if (settings.playerHitsPlayer) {
                modes.enter(attacker, victim)
                modes.enter(victim, attacker)
            }
            attacker is Player -> if (settings.playerHitsCreature) modes.enter(attacker, victim)
            victim is Player -> if (settings.creatureHitsPlayer) modes.enter(victim, attacker)
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onRegainHealth(event: EntityRegainHealthEvent) {
        val player = event.entity as? Player ?: return
        if (event.regainReason in NATURAL && modes.isInCombat(player)) event.amount *= settings.healthRegeneration
    }

    @EventHandler(ignoreCancelled = true)
    fun onFood(event: FoodLevelChangeEvent) {
        val player = event.entity as? Player ?: return
        val gain = event.foodLevel - player.foodLevel
        if (gain > 0 && modes.isInCombat(player)) event.foodLevel = player.foodLevel + paced(gain, settings.foodRegeneration)
    }

    companion object {
        private val NATURAL = setOf(EntityRegainHealthEvent.RegainReason.SATIATED, EntityRegainHealthEvent.RegainReason.REGEN)

        /** The creature behind a hit: the entity itself, a projectile's shooter, a primed TNT's source. */
        fun sourceOf(damager: Entity): LivingEntity? = when (damager) {
            is LivingEntity -> damager
            is Projectile -> damager.shooter as? LivingEntity
            is TNTPrimed -> damager.source as? LivingEntity
            else -> null
        }

        /** A food gain at [pace], whole points rounded. */
        fun paced(gain: Int, pace: Double) = (gain * pace).roundToInt()
    }
}
