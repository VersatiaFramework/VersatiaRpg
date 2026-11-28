package dev.versatia.rpg.combat

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.combat.config.CombatSettings
import dev.versatia.rpg.combat.event.CombatEndCause
import kotlin.time.Duration
import org.bukkit.entity.Player

/** The [Combat] of the server. */
@ExposeSingleton
internal class CombatImpl(private val modes: CombatModes, private val settings: CombatSettings) : Combat {
    override fun isInCombat(player: Player) = modes.isInCombat(player)

    override fun remaining(player: Player) = modes.remaining(player)

    override fun enter(player: Player, duration: Duration?) = modes.enter(player, null, duration ?: settings.duration)

    override fun leave(player: Player) = modes.leave(player, CombatEndCause.ENDED)

    override fun healthRegeneration(player: Player) = if (modes.isInCombat(player)) settings.healthRegeneration else 1.0

    override fun foodRegeneration(player: Player) = if (modes.isInCombat(player)) settings.foodRegeneration else 1.0
}
