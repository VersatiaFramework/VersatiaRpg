package dev.versatia.rpg.items.config

import dev.versatia.config.SectionMapper
import dev.versatia.config.Value
import dev.versatia.config.ValueMapper
import dev.versatia.di.LocalBean
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getConfigurationSectionOrThrow
import dev.versatia.util.config.getIntOrThrow
import dev.versatia.util.config.getStringListOrThrow
import dev.versatia.util.config.getStringOrThrow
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

    /** The tooltip style an item shows to a player who misses a requirement, while [unusable] is FRAME; empty for none. */
    @Value("lore.unusable-tooltip", mapper = TooltipStyleId::class)
    var unusableTooltip = ""

    /** What stands between the whole part of a number of the lore and its decimals. */
    @Value("lore.decimal-separator")
    var decimalSeparator = "."

    /** Per stat, how many decimals its numbers show, always; a stat left out shows up to two. */
    @Value("lore.decimals", mapper = StatDecimals::class)
    var decimals: Map<NamespacedKey, Int> = emptyMap()
}

/** `lore.unusable`: what of an item turns into its variant for a player who misses one of its requirements. */
internal enum class Unusable {
    /** The whole item, its name and every line, in the style `unusableItem`. */
    ITEM,

    /** Only the requirements the player misses, in the style `unmetRequirement`. */
    REQUIREMENTS,

    /**
     * The requirements the player misses, as REQUIREMENTS, and around the rest, which stays as it is, the tooltip style
     * `lore.unusable-tooltip`, with `lore.unusable-name-suffix` of the messages after the name.
     */
    FRAME,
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
    const val UNUSABLE = "unusable"
    const val SPACE = "space"
    const val FORCE_SPACE = "force-space"

    /** The names of Items itself, which no other plugin may give a part. */
    val OWN = setOf(DESCRIPTION, STATS, REQUIREMENTS, UNUSABLE, SPACE, FORCE_SPACE)

    val DEFAULT = listOf(LoreEntry.Part(DESCRIPTION), LoreEntry.Space, LoreEntry.Part(STATS), LoreEntry.Space, LoreEntry.Part(REQUIREMENTS), LoreEntry.Space, LoreEntry.Part("shop"))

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

/** The id of a tooltip style of the resource pack, `namespace:path`, or empty for none. */
internal object TooltipStyleId : ValueMapper<String> {
    override fun map(section: ConfigurationSection, key: String) = section.getStringOrThrow(key).also {
        if (it.isNotEmpty() && NamespacedKey.fromString(it) == null) {
            throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" is \"$it\", which is not a tooltip style; write its id, namespace:path, such as rpg:unusable, or '' for none")
        }
    }
}

/** `lore.decimals`: per namespace and stat, how many decimals its numbers show. */
internal object StatDecimals : SectionMapper<Map<NamespacedKey, Int>>() {
    /** The most decimals a number shows. */
    private const val MOST = 4

    override fun map(section: ConfigurationSection) = section.getKeys(false).flatMap { namespace ->
        val stats = section.getConfigurationSectionOrThrow(namespace)
        stats.getKeys(false).map { name ->
            val stat = NamespacedKey.fromString("$namespace:$name")
                ?: throw ConfigurationValueException("Value at \"${stats.pathOf(name)}\" names no stat; write the stat minecraft:attack_speed as attack_speed under minecraft")
            val decimals = stats.getIntOrThrow(name)
            if (decimals !in 0..MOST) throw ConfigurationValueException("Value at \"${stats.pathOf(name)}\" is \"$decimals\"; a number shows 0 to $MOST decimals")
            stat to decimals
        }
    }.toMap()
}
