package dev.versatia.rpg.stealth

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.stealth.config.StealthSettings
import dev.versatia.rpg.stealth.event.StealthEndCause
import kotlin.time.Duration
import org.bukkit.entity.Player

/** The [Stealth] of the server. */
@ExposeSingleton
internal class StealthImpl(private val concealments: Concealments, private val settings: StealthSettings) : Stealth {
    override fun isInStealth(player: Player) = concealments.isInStealth(player)

    override fun isHidden(player: Player, viewer: Player) = concealments.isHidden(player, viewer)

    override fun reveal(player: Player, duration: Duration?) = concealments.reveal(player, StealthEndCause.REVEALED, duration ?: settings.revealDuration)
}
