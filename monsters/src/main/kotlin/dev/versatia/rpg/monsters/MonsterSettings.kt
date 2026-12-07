package dev.versatia.rpg.monsters

import dev.versatia.config.Value
import dev.versatia.config.ValueMapper
import dev.versatia.di.LocalBean
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getDoubleOrThrow
import dev.versatia.util.config.getDurationOrThrow
import dev.versatia.util.config.getIntOrThrow
import dev.versatia.util.config.pathOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import org.bukkit.configuration.ConfigurationSection

/** `config.yml` of the data folder, read at start and at every reload. See docs/monsters.md. */
@LocalBean
internal class MonsterSettings {
    /** How near, in blocks, an aggressive monster notices a player, unless its file sets `aggro-range`. */
    @Value("monsters.aggro-range", mapper = PositiveDouble::class)
    var aggroRange = 12.0

    /** How many times its aggro range away a monster loses the player it chases. */
    @Value("monsters.forget-range-multiplier", mapper = PositiveDouble::class)
    var forgetRangeMultiplier = 2.0

    /** How many blocks of free vertical space, from its feet up, a monster needs to appear: none appears in a hole it could not stand up in. */
    @Value("monsters.min-headroom", mapper = PositiveInt::class)
    var minHeadroom = 2

    /** How near, in blocks, a monster must be to hit, besides half its width. */
    @Value("monsters.attack-reach", mapper = PositiveDouble::class)
    var attackReach = 2.0

    /** The ticks between two blows of a monster, unless its file sets `attack-cooldown-ticks`. */
    @Value("monsters.attack-cooldown-ticks", mapper = PositiveInt::class)
    var attackCooldownTicks = 20

    /** How often, in ticks, an aggressive monster without a target looks for one. */
    @Value("monsters.retarget-ticks", mapper = PositiveInt::class)
    var retargetTicks = 10

    /** The segments of the health bar above a monster. */
    @Value("nameplate.bar-length", mapper = PositiveInt::class)
    var barLength = 20

    /** The text of a segment of health left, and of one lost. */
    @Value("nameplate.full")
    var barFull = "|"

    @Value("nameplate.lost")
    var barLost = ":"

    /** How far, in blocks, above the point where its model carries a rider the text of a monster floats. */
    @Value("nameplate.offset")
    var nameplateOffset = 0.5

    /** Whether the killer reads what a kill gave them on the action bar. */
    @Value("rewards.notify")
    var notifyRewards = true

    /** How often the packs are checked: those to bring back, and those that strayed from their region. */
    @Value("packs.check-interval", mapper = PositiveDuration::class)
    var checkInterval: Duration = 1.seconds

    /** How many packs a region holds whose `monster-packs` value of VersatiaRegions is not set. */
    @Value("packs.default-region-packs", mapper = NonNegativeInt::class)
    var defaultRegionPacks = 1

    /** How long a pack all of whose monsters died takes to come back, unless its file sets `respawn-seconds`. */
    @Value("packs.respawn-seconds", mapper = NonNegativeInt::class)
    var respawnSeconds = 90

    /** How long a pack whose region is gone, whose monsters vanished unkilled, or none of which could appear, waits before it tries again. */
    @Value("packs.retry-seconds", mapper = PositiveInt::class)
    var retrySeconds = 10

    /** How many random columns of its region a pack tries at most to find a place. */
    @Value("packs.spawn-tries", mapper = PositiveInt::class)
    var spawnTries = 32

    /** How far, in blocks, the monsters of a pack appear from its middle. */
    @Value("packs.spread", mapper = NonNegativeInt::class)
    var spread = 4

    /** How far, in blocks, a monster of a pack that chases someone out of its region goes before it leaves a point of the way back. */
    @Value("packs.breadcrumb-distance", mapper = PositiveDouble::class)
    var breadcrumbDistance = 30.0

    /** The number of the point of its way back, the first being where it left its region, that a chasing monster of a pack gives up the chase at rather than leave. */
    @Value("packs.give-up-breadcrumb", mapper = PositiveInt::class)
    var giveUpBreadcrumb = 3

    /** How long, in seconds, a monster of a pack walking back may take to reach the point of its trail it goes to, counted afresh at each one, before it is teleported back into its region. */
    @Value("packs.crumb-seconds", mapper = PositiveInt::class)
    var crumbSeconds = 60

    /** The part of its maximum health a monster regains at every regeneration, unless its file sets `regeneration`. */
    @Value("regeneration.fraction", mapper = Fraction::class)
    var regenerationFraction = 0.05

    /** How often monsters regain health. */
    @Value("regeneration.interval", mapper = PositiveDuration::class)
    var regenerationInterval: Duration = 10.seconds

    /** Whether the damage a player deals, and the health a monster regains, show above it. */
    @Value("popups.enabled")
    var popups = true

    /** How long, in ticks, a popup floats above a monster. */
    @Value("popups.lifetime-ticks", mapper = PositiveInt::class)
    var popupLifetimeTicks = 30

    /** How far, in blocks, a popup rises while it floats. */
    @Value("popups.rise", mapper = NonNegativeDouble::class)
    var popupRise = 1.0
}

/** A number from 0 to 1. */
internal object Fraction : ValueMapper<Double> {
    override fun map(section: ConfigurationSection, key: String) = section.getDoubleOrThrow(key).also {
        if (it < 0.0 || it > 1.0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be from 0 to 1, got $it")
    }
}

internal object NonNegativeDouble : ValueMapper<Double> {
    override fun map(section: ConfigurationSection, key: String) = section.getDoubleOrThrow(key).also {
        if (it < 0.0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be at least 0, got $it")
    }
}

internal object PositiveDuration : ValueMapper<Duration> {
    override fun map(section: ConfigurationSection, key: String) = section.getDurationOrThrow(key).also {
        if (it <= Duration.ZERO) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be longer than zero, such as 1s")
    }
}

internal object PositiveInt : ValueMapper<Int> {
    override fun map(section: ConfigurationSection, key: String) = section.getIntOrThrow(key).also {
        if (it < 1) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be at least 1, got $it")
    }
}

internal object NonNegativeInt : ValueMapper<Int> {
    override fun map(section: ConfigurationSection, key: String) = section.getIntOrThrow(key).also {
        if (it < 0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be at least 0, got $it")
    }
}

internal object PositiveDouble : ValueMapper<Double> {
    override fun map(section: ConfigurationSection, key: String) = section.getDoubleOrThrow(key).also {
        if (it <= 0.0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be above 0, got $it")
    }
}
