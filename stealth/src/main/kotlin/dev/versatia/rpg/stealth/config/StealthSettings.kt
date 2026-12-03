package dev.versatia.rpg.stealth.config

import dev.versatia.Phase
import dev.versatia.config.Value
import dev.versatia.config.ValueMapper
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.stealth.RangeBases
import dev.versatia.rpg.stealth.TransmitRange
import dev.versatia.rpg.stealth.effect.SightParticle
import dev.versatia.rpg.stealth.effect.SightParticlesMapper
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getDoubleOrThrow
import dev.versatia.util.config.getDurationOrThrow
import dev.versatia.util.config.getIntOrThrow
import dev.versatia.util.config.pathOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import org.bukkit.configuration.ConfigurationSection

/** `config.yml` of the data folder, read at start and at every reload. See docs/stealth.md. */
@LocalBean
internal class StealthSettings {
    @Value("check-interval", mapper = PositiveDuration::class)
    var checkInterval = 250.milliseconds

    @Value("light.hide-at-most", mapper = LightLevel::class)
    var hideAtMost = 6

    @Value("light.show-at-least", mapper = ShowLevel::class)
    var showAtLeast = 8

    @Value("range.transmit-base", mapper = WaypointRange::class)
    var transmitBase = RangeBases.VANILLA

    @Value("range.receive-base", mapper = WaypointRange::class)
    var receiveBase = RangeBases.VANILLA

    @Value("range.crouch-modifier", mapper = CrouchModifier::class)
    var crouchModifier = TransmitRange.VANILLA_CROUCH

    @Value("hide-from-creatures")
    var hideFromCreatures = true

    @Value("min-change-interval")
    var minChangeInterval = 1.seconds

    @Value("reveal.duration")
    var revealDuration = 3.seconds

    @Value("reveal.on-attack")
    var revealOnAttack = true

    @Value("reveal.on-shot")
    var revealOnShot = true

    @Value("reveal.on-hit")
    var revealOnHit = true

    @Value("reveal.on-stand-up")
    var revealOnStandUp = true

    @Value("particles.enabled")
    var particlesEnabled = true

    @Value("particles.vanish", mapper = SightParticlesMapper::class)
    var vanishParticles = emptyList<SightParticle>()

    @Value("particles.appear", mapper = SightParticlesMapper::class)
    var appearParticles = emptyList<SightParticle>()

    /** Equal or crossed thresholds leave no band where nothing changes, most likely a typo: it fails the start or the reload. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkLight() = check(showAtLeast > hideAtMost) {
        "Value at \"light.show-at-least\" must be greater than \"light.hide-at-most\" ($hideAtMost), got $showAtLeast; such as 6 and 8"
    }
}

/** A time that must not be zero, such as `250ms`. */
internal object PositiveDuration : ValueMapper<Duration> {
    override fun map(section: ConfigurationSection, key: String) = section.getDurationOrThrow(key).also {
        if (it <= Duration.ZERO) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be longer than zero, such as 250ms")
    }
}

/** The amount of the crouch modifier, multiplying the total: -1 (no range) to 0 (the whole range). */
internal object CrouchModifier : ValueMapper<Double> {
    override fun map(section: ConfigurationSection, key: String) = section.getDoubleOrThrow(key).also {
        if (it !in -1.0..0.0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be from -1 (no range, vanilla's) to 0 (the whole range), got $it")
    }
}

/** A waypoint range in blocks, 0 to the attribute's maximum, vanilla's base for a player. */
internal object WaypointRange : ValueMapper<Double> {
    override fun map(section: ConfigurationSection, key: String) = section.getDoubleOrThrow(key).also {
        if (it !in 0.0..RangeBases.VANILLA) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be a range in blocks from 0 to 60000000 (vanilla's), got $it")
    }
}

/** The light level that ends stealth, 0 to 15, or 16: no light does. */
internal object ShowLevel : ValueMapper<Int> {
    override fun map(section: ConfigurationSection, key: String) = section.getIntOrThrow(key).also {
        if (it !in 0..16) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be a light level from 0 to 15, or 16 for no light to end stealth, got $it")
    }
}

/** A light level, 0 to 15. */
internal object LightLevel : ValueMapper<Int> {
    override fun map(section: ConfigurationSection, key: String) = section.getIntOrThrow(key).also {
        if (it !in 0..15) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be a light level from 0 to 15, got $it")
    }
}
