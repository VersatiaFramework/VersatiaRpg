package dev.versatia.rpg.combat.config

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

    // The paces of regeneration in combat mode, as multiples of vanilla's
    @Value("regeneration.health", mapper = Pace::class)
    var healthRegeneration = 0.3

    @Value("regeneration.food", mapper = Pace::class)
    var foodRegeneration = 0.3

    @Value("notify")
    var notify = true

    @Value("dodge.enabled")
    var dodge = true

    @Value("dodge.only-in-combat")
    var dodgeOnlyInCombat = true

    @Value("dodge.in-air")
    var dodgeInAir = false

    @Value("dodge.strength", mapper = NonNegative::class)
    var dodgeStrength = 0.9

    @Value("dodge.scale-with-speed")
    var dodgeScalesWithSpeed = true

    @Value("dodge.lift", mapper = NonNegative::class)
    var dodgeLift = 0.25

    @Value("dodge.cooldown", mapper = NonNegativeDuration::class)
    var dodgeCooldown = 1.seconds

    /** The seconds a full draw of a bow takes; vanilla's is 1. */
    @Value("bow.draw-time", mapper = PositiveDouble::class)
    var bowDrawTime = 1.0

    /** The standard deviation in degrees of an arrow's stray along each axis; 0 for none. */
    @Value("bow.spread", mapper = NonNegative::class)
    var bowSpread = 0.0

    /** What the draw time follows in the custom model data of a held bow, which a resource pack reads. */
    @Value("bow.draw-tag")
    var bowDrawTag = "bow_draw_"

    /** Whether a bow let go before its full draw shoots nothing. */
    @Value("bow.require-full-draw")
    var bowRequireFullDraw = false

    /** Whether the arrows players shoot may be picked up again. */
    @Value("bow.arrow-pickup")
    var bowArrowPickup = true

    @Value("bow.full-draw-mark.enabled")
    var bowMark = false

    /** The font of the resource pack with the glyphs of the mark. */
    @Value("bow.full-draw-mark.font")
    var bowMarkFont = "rpg:bow_mark"

    /** Where a dash of the mark starts, in standard deviations of the player's spread; 3 is as far as an arrow strays. */
    @Value("bow.full-draw-mark.gap-spread", mapper = NonNegative::class)
    var bowMarkGapSpread = 3.0

    /** The pixels of the client's interface a degree of the view takes, which depends on its window, scale and field of view. */
    @Value("bow.full-draw-mark.pixels-per-degree", mapper = PositiveDouble::class)
    var bowMarkPixelsPerDegree = 5.5

    /** The farthest offset the font has a glyph for. */
    @Value("bow.full-draw-mark.max-offset", mapper = PositiveInt::class)
    var bowMarkMaxOffset = 80

    @Value("indicators.enabled")
    var indicators = true

    @Value("indicators.scale", mapper = PositiveDouble::class)
    var indicatorScale = 1.0

    @Value("indicators.decimals", mapper = DecimalPlaces::class)
    var indicatorDecimals = 0

    @Value("indicators.lifetime-ticks", mapper = PositiveInt::class)
    var indicatorLifetimeTicks = 30

    @Value("indicators.rise", mapper = NonNegative::class)
    var indicatorRise = 1.0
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

/** A number that must not be below zero, such as a speed in blocks per tick. */
internal object NonNegative : ValueMapper<Double> {
    override fun map(section: ConfigurationSection, key: String) = section.getDoubleOrThrow(key).also {
        if (it < 0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be at least 0, got $it")
    }
}

/** A number above zero, such as the factor an indicator multiplies the damage by. */
internal object PositiveDouble : ValueMapper<Double> {
    override fun map(section: ConfigurationSection, key: String) = section.getDoubleOrThrow(key).also {
        if (it <= 0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be above 0, got $it")
    }
}

/** A time that may be zero (none) but not below, such as `1s`. */
internal object NonNegativeDuration : ValueMapper<Duration> {
    override fun map(section: ConfigurationSection, key: String) = section.getDurationOrThrow(key).also {
        if (it < Duration.ZERO) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be at least 0s, such as 1s")
    }
}

/** A whole number of 0 or more, up to 4, such as the places after the point an indicator shows. */
internal object DecimalPlaces : ValueMapper<Int> {
    override fun map(section: ConfigurationSection, key: String) = section.getIntOrThrow(key).also {
        if (it !in 0..4) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be from 0 to 4, got $it")
    }
}

/** A whole number above zero. */
internal object PositiveInt : ValueMapper<Int> {
    override fun map(section: ConfigurationSection, key: String) = section.getIntOrThrow(key).also {
        if (it <= 0) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" must be at least 1, got $it")
    }
}
