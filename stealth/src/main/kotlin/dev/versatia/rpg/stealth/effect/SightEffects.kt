package dev.versatia.rpg.stealth.effect

import dev.versatia.di.LocalBean
import dev.versatia.rpg.stealth.config.StealthSettings
import org.bukkit.entity.Player

/** The particles of `particles` in config.yml, which only the viewer who lost or regained sight of a player sees. */
@LocalBean
internal class SightEffects(private val settings: StealthSettings) {
    fun vanished(player: Player, viewer: Player) = show(settings.vanishParticles, player, viewer)

    fun appeared(player: Player, viewer: Player) = show(settings.appearParticles, player, viewer)

    private fun show(particles: List<SightParticle>, player: Player, viewer: Player) {
        if (!settings.particlesEnabled || particles.isEmpty()) return
        val feet = player.location
        for (particle in particles) particle.show(viewer, feet)
    }
}
