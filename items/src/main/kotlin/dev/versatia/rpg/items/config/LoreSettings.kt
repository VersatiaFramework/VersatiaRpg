package dev.versatia.rpg.items.config

import dev.versatia.config.Value
import dev.versatia.config.ValueMapper
import dev.versatia.di.LocalBean
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getStringListOrThrow
import dev.versatia.util.config.pathOf
import org.bukkit.NamespacedKey
import org.bukkit.configuration.ConfigurationSection

/** `lore` of config.yml, read at start and at every reload: how the lore of every item is laid out. See docs/items.md. */
@LocalBean
internal class LoreSettings {
    @Value("lore.order", mapper = LoreOrder::class)
    var order = LoreOrder.DEFAULT

    /** The stats items give that their lore leaves out. */
    @Value("lore.hidden-stats", mapper = StatIds::class)
    var hiddenStats = emptySet<NamespacedKey>()

    /** What shows that a player misses a requirement of an item, with VersatiaModule-ItemViews on the server. */
    @Value("lore.unusable")
    var unusable = Unusable.REQUIREMENTS
}

/** `lore.unusable`: what of an item turns into its variant for a player who misses one of its requirements. */
internal enum class Unusable {
    /** The whole item, its name and every line, in the style `unusableItem`. */
    ITEM,

    /** Only the requirements the player misses, in the style `unmetRequirement`. */
    REQUIREMENTS,
}

/** One entry of `lore.order`: a part of the lore, or a space between parts. */
internal sealed interface LoreEntry {
    data class Part(val id: String) : LoreEntry

    /** An empty line, only between a part with lines above it and one below it. */
    data object Space : LoreEntry

    /** An empty line wherever it stands. */
    data object ForceSpace : LoreEntry
}

/** `lore.order`: the parts of the lore, of Items and of other plugins, each once, with `space` and `force-space` between them. */
internal object LoreOrder : ValueMapper<List<LoreEntry>> {
    const val DESCRIPTION = "description"
    const val STATS = "stats"
    const val REQUIREMENTS = "requirements"
    const val SPACE = "space"
    const val FORCE_SPACE = "force-space"

    /** The names of Items itself, which no other plugin may give a part. */
    val OWN = setOf(DESCRIPTION, STATS, REQUIREMENTS, SPACE, FORCE_SPACE)

    val DEFAULT = listOf(LoreEntry.Part(DESCRIPTION), LoreEntry.Space, LoreEntry.Part(STATS), LoreEntry.Space, LoreEntry.Part(REQUIREMENTS))

    override fun map(section: ConfigurationSection, key: String): List<LoreEntry> {
        val names = section.getStringListOrThrow(key)
        val path = section.pathOf(key)
        names.firstOrNull { !CatalogMapper.ID.matches(it) }?.let {
            throw ConfigurationValueException("Value at \"$path\" holds \"$it\"; a part is 1 to 64 lower-case letters, digits, _ or -, such as stats")
        }
        names.filter { it != SPACE && it != FORCE_SPACE }.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.let {
            throw ConfigurationValueException("Value at \"$path\" names the part ${it.key} twice; a part shows once")
        }
        return names.map {
            when (it) {
                SPACE -> LoreEntry.Space
                FORCE_SPACE -> LoreEntry.ForceSpace
                else -> LoreEntry.Part(it)
            }
        }
    }
}

/** A list of stat ids, `namespace:name`. */
internal object StatIds : ValueMapper<Set<NamespacedKey>> {
    override fun map(section: ConfigurationSection, key: String) = section.getStringListOrThrow(key).map { id ->
        NamespacedKey.fromString(id)
            ?: throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" holds $id, which is not a stat id; a stat id is namespace:name, such as minecraft:attack_speed")
    }.toSet()
}
