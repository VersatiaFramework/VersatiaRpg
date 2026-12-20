package dev.versatia.rpg.stats

import dev.versatia.di.ExposeSingleton
import dev.versatia.rpg.stats.config.StatSettings
import dev.versatia.rpg.stats.sheet.PartBuilder
import dev.versatia.rpg.stats.sheet.StatSheets
import net.kyori.adventure.text.Component
import org.bukkit.entity.LivingEntity

/** The [Stats] of the server. */
@ExposeSingleton
internal class StatsImpl(private val sheets: StatSheets, private val settings: StatSettings, private val names: StatNames) : Stats {
    override fun contains(stat: Stat) = sheets.knows(stat)

    override fun maxOf(stat: Stat) = settings.definitions[stat]?.max ?: Double.POSITIVE_INFINITY

    override fun contribute(entity: LivingEntity, source: String, part: Contribution.() -> Unit) =
        sheets.contribute(entity, source, PartBuilder(sheets::knows) { settings.definitions.keys }.apply(part).amounts)

    override fun remove(entity: LivingEntity, source: String) = sheets.contribute(entity, source, emptyMap())

    override fun get(entity: LivingEntity) = sheetOf(entity, emptySet())

    override fun nameOf(stat: Stat): Component {
        require(sheets.knows(stat)) { "$stat is neither a vanilla attribute nor a stat of stats.yml (stats.yml: ${settings.definitions.keys.joinToString().ifEmpty { "none" }})" }
        return names.of(stat)
    }

    private fun sheetOf(entity: LivingEntity, without: Set<String>): Sheet = object : Sheet {
        override fun get(stat: Stat) = sheets.value(entity, stat, without)

        override fun without(source: String) = sheetOf(entity, without + source)
    }
}
