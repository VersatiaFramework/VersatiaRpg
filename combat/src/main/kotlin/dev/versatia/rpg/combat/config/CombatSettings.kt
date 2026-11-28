package dev.versatia.rpg.combat.config

import dev.versatia.config.Value
import dev.versatia.config.ValueMapper
import dev.versatia.di.LocalBean
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getDoubleOrThrow
import dev.versatia.util.config.getDurationOrThrow
import dev.versatia.util.config.pathOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import org.bukkit.configuration.ConfigurationSection

/** `config.yml` of the data folder, read at start and at every reload. See docs/combat.md. */
@LocalBean
internal class CombatSettings {
    @Value("duration", mapper = PositiveDuration::class)
    var duration = 10.seconds

    @Value("triggers.player-hits-player")
    var playerHitsPlayer = true

    @Value("triggers.player-hits-creature")
    var playerHitsCreature = true

    @Value("triggers.creature-hits-player")
    var creatureHitsPlayer = true

    // The paces of regeneration in combat mode; 1.0, the default, is vanilla's own pace
    @Value("regeneration.health", mapper = Pace::class)
    var healthRegeneration = 1.0

    @Value("regeneration.food", mapper = Pace::class)
    var foodRegeneration = 1.0

    @Value("notify")
    var notify = true
}

/** A time that must not be zero, such as `10s`. */
internal object PositiveDuration : ValueMapper<Duration> {
    override fun map(section: ConfigurationSection, key: String) = section.getDurationOrThrow(key).also {
        if (it <= Duration.ZERO) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be longer than zero, such as 10s")
    }
}

/** A pace of regeneration: 1.0 is vanilla's, 0.5 half of it, 0 none; never below zero. */
internal object Pace : ValueMapper<Double> {
    override fun map(section: ConfigurationSection, key: String) = section.getDoubleOrThrow(key).also {
        if (it < 0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be at least 0 (no regeneration), got $it; 1.0 is vanilla's pace")
    }
}
