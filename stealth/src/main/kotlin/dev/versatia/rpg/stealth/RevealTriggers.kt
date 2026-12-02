package dev.versatia.rpg.stealth

import dev.versatia.di.LocalBean
import dev.versatia.rpg.stealth.config.StealthSettings
import dev.versatia.rpg.stealth.event.StealthEndCause
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.entity.TNTPrimed
import org.bukkit.entity.Trident
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerToggleSneakEvent

/**
 * What shows a player to everyone for `reveal.duration`, as `reveal` of config.yml says: a hit they deal (a projectile or a
 * primed TNT counting as its source's), a shot with a bow or a crossbow or a thrown trident, a hit they take from a
 * creature or its projectile, standing up from sneaking.
 */
@LocalBean
internal class RevealTriggers(private val concealments: Concealments, private val settings: StealthSettings) : Listener {
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onHit(event: EntityDamageByEntityEvent) {
        val victim = event.entity
        val attacker = sourceOf(event.damager)?.takeIf { it != victim }
        if (settings.revealOnAttack && attacker is Player) reveal(attacker, StealthEndCause.ATTACK)
        if (settings.revealOnHit && victim is Player && attacker != null) reveal(victim, StealthEndCause.HIT)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onShoot(event: EntityShootBowEvent) {
        val shooter = event.entity as? Player ?: return
        if (settings.revealOnShot) reveal(shooter, StealthEndCause.SHOT)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onThrow(event: ProjectileLaunchEvent) {
        val thrower = (event.entity as? Trident)?.shooter as? Player ?: return
        if (settings.revealOnShot) reveal(thrower, StealthEndCause.SHOT)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onSneak(event: PlayerToggleSneakEvent) {
        if (settings.revealOnStandUp && !event.isSneaking) reveal(event.player, StealthEndCause.STAND_UP)
    }

    private fun reveal(player: Player, cause: StealthEndCause) = concealments.reveal(player, cause, settings.revealDuration)

    companion object {
        /** The creature behind a hit: the entity itself, a projectile's shooter, a primed TNT's source. */
        fun sourceOf(damager: Entity): LivingEntity? = when (damager) {
            is LivingEntity -> damager
            is Projectile -> damager.shooter as? LivingEntity
            is TNTPrimed -> damager.source as? LivingEntity
            else -> null
        }
    }
}
