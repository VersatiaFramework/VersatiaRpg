package dev.versatia.rpg.skills.config

import dev.versatia.config.SectionMapper
import dev.versatia.config.Value
import dev.versatia.config.ValueMapper
import dev.versatia.di.LocalBean
import dev.versatia.rpg.skills.registry.Icon
import dev.versatia.rpg.skills.registry.Icons
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getIntOrThrow
import dev.versatia.util.config.pathOf
import org.bukkit.Material
import org.bukkit.configuration.ConfigurationSection

/** `config.yml` of the data folder, read at start and at every reload. See docs/skills.md. */
@LocalBean
internal class SkillSettings {
    @Value("bar-size", mapper = BarSize::class)
    var barSize = 6

    @Value("out-of-combat")
    var outOfCombat = OutOfCombat.ALWAYS

    /** Whether a player may use a skill under water, while their air bar shows. */
    @Value("use-underwater")
    var useUnderwater = false

    /** Whether a player may use a skill in the air, standing on nothing, neither swimming, climbing nor riding. */
    @Value("use-in-air")
    var useInAir = false

    @Value("cooldown-icon", mapper = IconMapper::class)
    var cooldownIcon = Icon(Material.GRAY_DYE, null)
}

/** How a player out of combat mode uses a skill. */
internal enum class OutOfCombat {
    /** Picking its slot, as in combat mode. */
    ALWAYS,

    /** Holding Shift while picking its slot; without Shift the action bar says so. */
    SNEAK,
}

/** The number of places of the bar: 1 to 8 slots of the hotbar, so that one is always left for items. */
internal object BarSize : ValueMapper<Int> {
    override fun map(section: ConfigurationSection, key: String) = section.getIntOrThrow(key).also {
        if (it !in 1..8) throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" is \"$it\"; the bar takes 1 to 8 slots of the hotbar, so that one is left for items")
    }
}

/** An icon written as `material` and an optional `model`. */
internal object IconMapper : SectionMapper<Icon>() {
    override fun map(section: ConfigurationSection) = Icons.read(section)
}
